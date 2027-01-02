package com.modularmc.gtpm.api.sync_system.managed;

import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.common.network.MachineSyncBatch;
import com.modularmc.gtpm.common.network.packets.PacketMenuSync;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Exposes a menu's annotated state to the GT field-sync and RPC transports. Implementations own their state for one
 * opening and call synchronization after their server tick. Client packets only target the currently open menu id.
 */
@NullMarked
public interface SyncMenu {

    /** Returns this opening's root, or null when the menu has no managed state. */
    @Nullable
    ISyncManaged getSyncManaged();

    /** Saves item fields and sends detected changes to the menu owner on the server game thread. */
    default void syncToPlayer(ServerPlayer player, int containerId) {
        if (player.containerMenu != this || player.containerMenu.containerId != containerId ||
                !MachineInteractions.canUseMenu(player, MachineAction.VIEW))
            return;
        var managed = getSyncManaged();
        if (managed == null) return;
        if (managed instanceof ItemSyncHolder item) item.saveToStack();
        var storage = managed.getSyncDataHolder();
        boolean fullSync = storage.isFullSyncPending();
        var changes = storage.pollClientChanges(player.registryAccess());
        if (!changes.isEmpty()) {
            MachineSyncBatch.enqueue(player, new PacketMenuSync(containerId, fullSync, changes));
        }
    }

    /** Sends changes to writable annotated fields from the client tick of this menu opening. */
    default void syncToServer(Player player, int containerId) {
        var managed = getSyncManaged();
        if (managed == null) return;
        var changes = managed.getSyncDataHolder().collectServerNetworkChanges(player.registryAccess());
        if (!changes.isEmpty()) {
            ClientPacketDistributor.sendToServer(new PacketMenuSync(containerId, false, changes));
        }
    }
}
