package com.modularmc.gtpm.integration.ae2.machine.feature;

import com.modularmc.gtpm.api.machine.feature.IMachineFeature;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.core.Direction;

import appeng.api.networking.IGridNodeListener;
import appeng.api.util.AECableType;
import appeng.me.helpers.IGridConnectedBlockEntity;

/**
 * A machine that can connect to ME network.
 */
public interface IGridConnectedMachine extends IMachineFeature, IGridConnectedBlockEntity {

    int ME_UPDATE_INTERVAL = GTPMConfigHolder.INSTANCE.compat.ae2.updateIntervals;

    /**
     * @return return {@code true} if current machine connected to a valid ME network, {@code false} otherwise.
     */
    boolean isOnline();

    /** Runs on the server only while the powered node has pending work. */
    void autoIO();

    void setOnline(boolean online);

    /**
     * @return {@code true} if current machine should interact with ME network, {@code false} otherwise.
     */
    default boolean shouldSyncME() {
        return self().getOffsetTimer() % ME_UPDATE_INTERVAL == 0;
    }

    default AECableType getCableConnectionType(Direction dir) {
        return AECableType.SMART;
    }

    /**
     * Update me network connection status.
     *
     * @return the updated status.
     */
    default boolean updateMEStatus() {
        var proxy = getMainNode();
        setOnline(proxy.isOnline() && proxy.isPowered());
        return isOnline();
    }

    @Override
    default void saveChanges() {}

    @Override
    default void onMainNodeStateChanged(IGridNodeListener.State reason) {
        this.updateMEStatus();
    }
}
