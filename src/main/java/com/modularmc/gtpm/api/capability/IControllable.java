package com.modularmc.gtpm.api.capability;

import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

/** Controls whether a machine is allowed to work. */
@TransPrefix(valuePrefix = "behaviour.soft_hammer")
@VariantEnUS(id = "enabled", value = "Working Enabled")
@VariantZhCN(id = "enabled", value = "已恢复工作")
@VariantEnUS(id = "disabled", value = "Working Disabled")
@VariantZhCN(id = "disabled", value = "已暂停工作")
@VariantEnUS(id = "disabled_cycle", value = "Working Disabled after current cycle")
@VariantZhCN(id = "disabled_cycle", value = "本运行周期后暂停工作")
public interface IControllable {

    /**
     * @return true if the controllable is allowed to work
     */
    boolean isWorkingEnabled();

    /**
     * Set if the controllable can work or not
     *
     * @param isWorkingAllowed true if the workable can work, otherwise false
     */
    @RPCMethod
    void setWorkingEnabled(boolean isWorkingAllowed);

    default void setSuspendAfterFinish(boolean suspendAfterFinish) {}

    default boolean isSuspendAfterFinish() {
        return false;
    }
}
