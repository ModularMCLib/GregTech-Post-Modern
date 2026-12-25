package com.modularmc.gtpm.common.network.packets;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSyncBlockEntity;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public record SPacketMachineSyncToClient(ResourceKey<Level> dimension, ObjectArrayList<Update> updates,
                                         ObjectArrayList<PacketMenuSync> menus,
                                         ObjectArrayList<PacketRPCPacket> coverFields)
        implements CustomPacketPayload {

    public static final Type<SPacketMachineSyncToClient> TYPE = new Type<>(GTPM.id("machine_sync_to_client"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SPacketMachineSyncToClient> CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), SPacketMachineSyncToClient::dimension,
            ByteBufCodecs.collection(ObjectArrayList::new, Update.CODEC), SPacketMachineSyncToClient::updates,
            ByteBufCodecs.collection(ObjectArrayList::new, PacketMenuSync.CODEC), SPacketMachineSyncToClient::menus,
            ByteBufCodecs.collection(ObjectArrayList::new, PacketRPCPacket.CODEC),
            SPacketMachineSyncToClient::coverFields,
            SPacketMachineSyncToClient::new);

    public record Update(BlockPos pos, SyncFieldData data, boolean fullSync) {

        private static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Update::pos,
                ByteBufCodecs.BYTE_ARRAY.map(SyncFieldData::fromBytes, SyncFieldData::toBytes), Update::data,
                ByteBufCodecs.BOOL, Update::fullSync, Update::new);

        private void apply(Player player) {
            var level = player.level();
            var world = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
            if (world instanceof ManagedSyncBlockEntity managed) {
                managed.getSyncDataHolder().applyClientNetworkUpdate(level.registryAccess(), data, fullSync);
            }
            if (player.containerMenu instanceof ModularUIContainerMenu menu &&
                    menu.uiHolder instanceof MachineUIHolder holder && holder.getPos().equals(pos)) {
                MetaMachine machine = holder.getMachine();
                if (machine != world) {
                    machine.getSyncDataHolder().applyClientNetworkUpdate(level.registryAccess(), data, fullSync);
                }
            }
        }
    }

    public void execute(IPayloadContext context) {
        var player = context.player();
        if (player.level().dimension() != dimension) return;
        for (Update update : updates) update.apply(player);
        for (PacketMenuSync menu : menus) menu.execute(context);
        for (PacketRPCPacket cover : coverFields) cover.execute(context);
    }

    @Override
    public Type<SPacketMachineSyncToClient> type() {
        return TYPE;
    }
}
