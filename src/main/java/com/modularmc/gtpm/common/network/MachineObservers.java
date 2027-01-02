package com.modularmc.gtpm.common.network;

import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSyncBlockEntity;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Server-thread cache scoped to one level and one tick. Never loads a chunk to find its viewers. */
public final class MachineObservers {

    private static final ThreadLocal<MachineObservers> CURRENT = ThreadLocal.withInitial(MachineObservers::new);

    private final Long2ObjectOpenHashMap<List<ServerPlayer>> tracking = new Long2ObjectOpenHashMap<>();
    private final Reference2ObjectOpenHashMap<ManagedSyncBlockEntity, ObjectArrayList<ServerPlayer>> menus = new Reference2ObjectOpenHashMap<>();
    private @Nullable ServerLevel level;

    private MachineObservers() {}

    static @Nullable ManagedSyncBlockEntity openMachine(AbstractContainerMenu container) {
        if (container instanceof ModularUIContainerMenu menu &&
                menu.uiHolder instanceof MachineUIHolder holder)
            return holder.getMachine();
        return null;
    }

    public static List<ServerPlayer> viewers(ServerLevel level, ManagedSyncBlockEntity source) {
        if (level.players().isEmpty()) return List.of();
        var cache = CURRENT.get();
        if (cache.level != level) {
            cache.reset();
            cache.level = level;
            for (var player : level.players()) {
                var machine = openMachine(player.containerMenu);
                if (machine != null)
                    cache.menus.computeIfAbsent(machine, ignored -> new ObjectArrayList<>(1)).add(player);
            }
        }
        long pos = ChunkPos.pack(source.getBlockPos());
        var viewers = cache.tracking.get(pos);
        if (viewers == null) {
            viewers = level.getChunkSource().chunkMap.getPlayers(ChunkPos.unpack(pos), false);
            cache.tracking.put(pos, viewers);
        }
        var menu = cache.menus.get(source);
        if (menu == null) return viewers;
        if (viewers.isEmpty()) return menu;
        var combined = new ObjectArrayList<>(viewers);
        for (var player : menu) {
            if (!viewers.contains(player)) combined.add(player);
        }
        return combined;
    }

    public static void clear() {
        CURRENT.get().reset();
    }

    private void reset() {
        tracking.clear();
        menus.clear();
        level = null;
    }
}
