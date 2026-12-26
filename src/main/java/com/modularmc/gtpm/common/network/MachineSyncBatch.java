package com.modularmc.gtpm.common.network;

import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSyncBlockEntity;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.network.packets.PacketMenuSync;
import com.modularmc.gtpm.common.network.packets.PacketRPCPacket;
import com.modularmc.gtpm.common.network.packets.SPacketMachineSyncToClient;
import com.modularmc.gtpm.common.network.packets.SPacketMachineSyncToClient.Update;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

/** Owned by the server tick. Only detached updates reach the connection's event loop. */
public final class MachineSyncBatch {

    private static final ThreadLocal<Reference2ObjectOpenHashMap<ServerPlayer, MachineSyncBatch>> PENDING = ThreadLocal
            .withInitial(Reference2ObjectOpenHashMap::new);
    private static final int BYTE_BUDGET = 1 << 20;
    private static final int FULL_LIMIT = 128;

    private final ServerLevel level;
    private final ObjectArrayList<Pending> machines = new ObjectArrayList<>();
    private final ObjectArrayList<PacketMenuSync> menus = new ObjectArrayList<>();
    private final ObjectArrayList<PacketRPCPacket> coverFields = new ObjectArrayList<>();

    private record Pending(ManagedSyncBlockEntity source, SyncFieldData data, boolean full) {}

    private MachineSyncBatch(ServerLevel level) {
        this.level = level;
    }

    private static MachineSyncBatch forPlayer(ServerPlayer player) {
        var batches = PENDING.get();
        var batch = batches.get(player);
        if (batch == null || batch.level != player.serverLevel()) {
            batch = new MachineSyncBatch(player.serverLevel());
            batches.put(player, batch);
        }
        return batch;
    }

    public static void enqueue(ServerPlayer player, ManagedSyncBlockEntity source, SyncFieldData data, boolean full) {
        forPlayer(player).machines.add(new Pending(source, data, full));
    }

    /** An opening menu carries newer full data immediately, ahead of this tick's queued world updates. */
    public static void openMenu(ServerPlayer player, ManagedSyncBlockEntity source) {
        var batch = PENDING.get().get(player);
        if (batch != null) batch.machines.removeIf(update -> update.source == source);
    }

    public static void enqueue(ServerPlayer player, PacketMenuSync menu) {
        forPlayer(player).menus.add(menu);
    }

    public static void enqueueCoverFields(ServerPlayer player, PacketRPCPacket fields) {
        forPlayer(player).coverFields.add(fields);
    }

    public static void unwatch(ServerPlayer player, ServerLevel level, ChunkPos chunk) {
        MachineObservers.clear();
        var batch = PENDING.get().get(player);
        if (batch != null && batch.level == level) {
            var menu = MachineObservers.openMachine(player.containerMenu);
            batch.machines.removeIf(
                    update -> update.source != menu && ChunkPos.asLong(update.source.getBlockPos()) == chunk.toLong());
        }
    }

    public static void closeMenu(ServerPlayer player, AbstractContainerMenu container) {
        var source = MachineObservers.openMachine(container);
        if (source == null) return;
        var batch = PENDING.get().get(player);
        if (batch == null || batch.machines.isEmpty()) return;
        var tracking = batch.level.getChunkSource().chunkMap.getPlayers(new ChunkPos(source.getBlockPos()), false);
        if (!tracking.contains(player)) batch.machines.removeIf(update -> update.source == source);
    }

    public static void flush() {
        MachineObservers.clear();
        var batches = PENDING.get();
        if (batches.isEmpty()) return;
        PENDING.remove();
        batches.forEach((player, batch) -> {
            if (batch.level == player.serverLevel() && !player.isRemoved()) batch.send(player);
        });
    }

    private void send(ServerPlayer player) {
        var updates = new ObjectArrayList<Update>(Math.min(machines.size(), 1024));
        int bytes = 0;
        int full = 0;
        for (var pending : machines) {
            var source = pending.source;
            if (source.isRemoved() || source.getLevel() != level) continue;
            if (source instanceof CentralMonitorMachine monitor &&
                    (!MachineInteractions.allowed(player, monitor, MachineAction.VIEW) ||
                            !MachineInteractions.canViewTargets(player, monitor)))
                continue;
            // Full updates are lazy. Bound their count without forcing serialization on the game thread.
            int size = pending.data.encodedSize() + 14;
            if (!updates.isEmpty() && (bytes + size > BYTE_BUDGET || full >= FULL_LIMIT)) {
                PacketDistributor.sendToPlayer(player, new SPacketMachineSyncToClient(level.dimension(), updates,
                        new ObjectArrayList<>(), new ObjectArrayList<>()));
                updates = new ObjectArrayList<>();
                bytes = 0;
                full = 0;
            }
            if (pending.full) full++;
            bytes += size;
            updates.add(new Update(source.getBlockPos(), pending.data, pending.full));
        }
        menus.removeIf(menu -> menu.containerId() != player.containerMenu.containerId);
        if (!updates.isEmpty() || !menus.isEmpty() || !coverFields.isEmpty()) {
            PacketDistributor.sendToPlayer(player,
                    new SPacketMachineSyncToClient(level.dimension(), updates, menus, coverFields));
        }
    }

    public static void clear() {
        MachineObservers.clear();
        PENDING.remove();
    }
}
