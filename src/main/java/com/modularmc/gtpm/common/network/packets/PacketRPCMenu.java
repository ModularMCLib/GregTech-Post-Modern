package com.modularmc.gtpm.common.network.packets;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.managed.SyncMenu;
import com.modularmc.gtpm.api.sync_system.rpc.ManagedRPC;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Routes annotated RPC methods through the managed root of one menu opening. */
public record PacketRPCMenu(int containerId, ManagedRPC data) implements CustomPacketPayload {

    public static final Type<PacketRPCMenu> TYPE = new Type<>(GTPM.id("rpc_menu"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PacketRPCMenu> CODEC = StreamCodec.ofMember(
            PacketRPCMenu::encode, buffer -> new PacketRPCMenu(buffer.readVarInt(), new ManagedRPC(buffer)));

    private void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        data.write(buffer);
    }

    public void execute(IPayloadContext context) {
        var player = context.player();
        var menu = player.containerMenu;
        if (menu.containerId != containerId || !(menu instanceof SyncMenu synced) || !menu.stillValid(player)) return;
        if (player instanceof ServerPlayer sender && !MachineInteractions.canInvokeMenu(sender, data.getName())) return;
        var managed = synced.getSyncManaged();
        if (managed != null) {
            managed.handleRPCPacket(player instanceof ServerPlayer serverPlayer ?
                    RPCSender.ofRemote(serverPlayer) : RPCSender.ofServer(), data);
        }
    }

    @Override
    public Type<PacketRPCMenu> type() {
        return TYPE;
    }
}
