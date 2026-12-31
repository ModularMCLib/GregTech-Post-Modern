package com.modularmc.gtpm.api.machine.feature;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

/**
 * Electric machines own their overclock cost and speed. Recipe search reads the available voltage
 * on the level thread for each job, after other active jobs have reserved their power.
 */
@TransPrefix(valuePrefix = "gtpm.gui.overclock")
@VariantEnUS(id = "title", value = "Overclock Tier")
@VariantZhCN(id = "title", value = "超频电压级")
@VariantEnUS(id = "range", value = "Available Tiers [%s, %s]")
@VariantZhCN(id = "range", value = "可用电压级 [%s，%s]")
@VariantEnUS(id = "description.0", value = "Overclock Button")
@VariantZhCN(id = "description.0", value = "超频按钮")
@VariantEnUS(id = "description.1", value = "§7Recipes can overclock up to the set tier")
@VariantZhCN(id = "description.1", value = "§7配方可以超频到设定的电压等级")
@VariantEnUS(id = "disabled.0", value = "Overclocking Disabled.")
@VariantZhCN(id = "disabled.0", value = "超频已禁用")
@VariantEnUS(id = "disabled.1", value = "Click to Enable")
@VariantZhCN(id = "disabled.1", value = "单击启用")
@VariantEnUS(id = "enabled.0", value = "Overclocking Enabled.")
@VariantZhCN(id = "enabled.0", value = "超频已启用")
@VariantEnUS(id = "enabled.1", value = "Click to Disable")
@VariantZhCN(id = "enabled.1", value = "单击禁用")
@VariantEnUS(id = "off", value = "X")
@VariantZhCN(id = "off", value = "X")
public interface IOverclockMachine extends ITieredMachine {

    void setOverclockTier(int tier);

    long getOverclockVoltage();

    /** Shared, immutable settings for this machine family. Ordinary machines stop at one tick. */
    default OverclockingLogic getOverclock() {
        return OverclockingLogic.LOSSY;
    }

    /**
     * Prices an already parallelized recipe on the level thread. The input is borrowed.
     * Return a modifier or a cancellation. Machines with a heat requirement may reserve heat here.
     */
    default ModifierFunction overclockRecipe(GTRecipe recipe) {
        return getOverclock().getModifier(this, recipe, getOverclockVoltage(), 0);
    }
}
