package com.modularmc.gtpm.api.machine.feature;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

/**
 * Electric machines own their overclock cost and speed. Recipe search reads the available voltage
 * on the level thread for each job, after other active jobs have reserved their power.
 */
@TransVariants(keyPrefix = "gtpm.gui.overclock",
               value = {
                       @Variant(id = "title",
                                source = "Overclock Tier",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "超频电压级")),
                       @Variant(id = "range",
                                source = "Available Tiers [%s, %s]",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "可用电压级 [%s，%s]")),
                       @Variant(id = "description.0",
                                source = "Overclock Button",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "超频按钮")),
                       @Variant(id = "description.1",
                                source = "§7Recipes can overclock up to the set tier",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7配方可以超频到设定的电压等级")),
                       @Variant(id = "disabled.0",
                                source = "Overclocking Disabled.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "超频已禁用")),
                       @Variant(id = "disabled.1",
                                source = "Click to Enable",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "单击启用")),
                       @Variant(id = "enabled.0",
                                source = "Overclocking Enabled.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "超频已启用")),
                       @Variant(id = "enabled.1",
                                source = "Click to Disable",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "单击禁用")),
                       @Variant(id = "off",
                                source = "X",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "X")),
               })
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
