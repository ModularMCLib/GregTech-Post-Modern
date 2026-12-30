package com.modularmc.gtpm.common.network.packets;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.managed.SyncMenu;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Synchronizes annotated fields through the matching menu opening in either direction. */
public record PacketMenuSync(int containerId, boolean fullSync, SyncFieldData fields) implements CustomPacketPayload {

    public static final Type<PacketMenuSync> TYPE = new Type<>(GTPM.id("menu_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PacketMenuSync> CODEC = StreamCodec.ofMember(
            PacketMenuSync::encode,
            buffer -> new PacketMenuSync(buffer.readVarInt(), buffer.readBoolean(),
                    SyncFieldData.fromBytes(buffer.readByteArray())));

    private void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeBoolean(fullSync);
        buffer.writeByteArray(fields.toBytes());
    }

    public void execute(IPayloadContext context) {
        var player = context.player();
        var menu = player.containerMenu;
        if (menu.containerId == containerId && menu instanceof SyncMenu synced) {
            var managed = synced.getSyncManaged();
            if (managed == null) return;
            var storage = managed.getSyncDataHolder();
            if (player instanceof ServerPlayer sender) {
                if (!fullSync && menu.stillValid(player) &&
                        MachineInteractions.canUseMenu(sender, MachineAction.CONFIGURE)) {
                    storage.applyServerNetworkUpdate(player.registryAccess(), fields);
                }
            } else {
                storage.applyClientNetworkUpdate(player.registryAccess(), fields, fullSync);
            }
        }
    }

    @Override
    public Type<PacketMenuSync> type() {
        return TYPE;
    }
}
