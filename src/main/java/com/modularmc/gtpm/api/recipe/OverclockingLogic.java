package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.feature.IOverclockMachine;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.recipe.modifier.ParallelLogic;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

/**
 * A machine's cost and speed per overclock. Both factors are positive whole numbers.
 * Share one immutable setting per machine family. Sub-tick copies never consume ordinary parallel slots.
 */
@TransVariants(keyPrefix = "gtpm.overclock",
               value = {
                       @Variant(id = "lossy",
                                source = "Lossy overclocking · power ×%s, speed ×%s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "有损超频 · 每档功耗 ×%s，速度 ×%s")),
                       @Variant(id = "perfect",
                                source = "Perfect overclocking · power ×%s, speed ×%s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "无损超频 · 每档功耗 ×%s，速度 ×%s")),
                       @Variant(id = "high_loss",
                                source = "High-loss overclocking · power ×%s, speed ×%s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "超损超频 · 每档功耗 ×%s，速度 ×%s")),
                       @Variant(id = "custom",
                                source = "Custom overclocking · power ×%s, speed ×%s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "特殊超频 · 每档功耗 ×%s，速度 ×%s")),
                       @Variant(id = "subtick",
                                source = "At 1 tick, each extra step multiplies parallels by %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "亚刻并行 · 达到 1 Tick 后每档额外并行 ×%s")),
                       @Variant(id = "minimum",
                                source = "Overclocking stops at 1 tick",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "加工时间达到 1 Tick 后停止超频"))
               })
@NullMarked
public record OverclockingLogic(int power, int speed, boolean subtick) {

    public static final OverclockingLogic LOSSY = new OverclockingLogic(4, 2, false);
    public static final OverclockingLogic PERFECT = new OverclockingLogic(4, 4, false);
    public static final OverclockingLogic HIGH_LOSS = new OverclockingLogic(8, 2, false);
    public static final OverclockingLogic LOSSY_SUBTICK = LOSSY.withSubtick();
    public static final OverclockingLogic PERFECT_SUBTICK = PERFECT.withSubtick();

    /**
     * Build once with the machine definition. Power, speed and sub-tick throughput always come from
     * the same settings as the recipe calculation, including custom modes and fusion.
     */
    public TipSpec tips() {
        String key = power == speed ? "perfect" :
                power == LOSSY.power && speed == LOSSY.speed ? "lossy" :
                        power == HIGH_LOSS.power && speed == HIGH_LOSS.speed ? "high_loss" : "custom";
        var tips = TipSpec.builder().line(TipSlot.MODIFIERS, TipRole.STAT,
                Component.translatable("gtpm.overclock." + key, power, speed));
        if (subtick) {
            tips.line(TipSlot.MODIFIERS, TipRole.SUPPORTED, Component.translatable("gtpm.overclock.subtick", speed));
        } else {
            tips.line(TipSlot.MODIFIERS, TipRole.DETAIL, Component.translatable("gtpm.overclock.minimum"));
        }
        return tips.build();
    }

    public OverclockingLogic withSubtick() {
        return new OverclockingLogic(power, speed, true);
    }

    /** Plan against the already parallelized recipe and this thread's remaining power budget. */
    public ModifierFunction getModifier(IOverclockMachine machine, GTRecipe recipe, long voltage, int perfectSteps) {
        if (recipe.tier > machine.getTier()) {
            return ModifierFunction.cancel(Component.translatable("gtpm.recipe_modifier.insufficient_voltage"));
        }
        long eut = RecipeHelper.getRealEUt(recipe);
        int steps = GTUtil.getOCTierByVoltage(voltage) - Math.max(GTValues.LV, recipe.tier);
        if (steps <= 0 || eut == 0) return ModifierFunction.IDENTITY;

        var result = calculate(eut, recipe.duration, steps, voltage, perfectSteps, Long.MAX_VALUE);
        if (result.parallels > 1) {
            long available = ParallelLogic.getParallelAmount(machine.self(), recipe, result.parallels);
            // Fall back to a whole step, including its power cost. Normal OCs never probe inventory.
            if (available < result.parallels) {
                result = calculate(eut, recipe.duration, steps, voltage, perfectSteps, available);
            }
        }
        return result.modifier();
    }

    /** Pure calculation for execution and recipe previews. The first perfect steps come from coil heat. */
    public Result calculate(long eut, int duration, int steps, long voltage, int perfectSteps, long maxParallels) {
        long powerFactor = 1;
        long parallels = 1;
        int speedFactor = 1;
        int level = 0;
        long previousPowerLimit = voltage / eut / power;
        while (level < steps && powerFactor <= previousPowerLimit) {
            int factor = level < perfectSteps ? PERFECT.speed : speed;
            if (parallels == 1 && duration / speedFactor >= factor) {
                speedFactor *= factor;
            } else {
                if (!subtick || parallels > maxParallels / factor) break;
                parallels *= factor;
            }
            powerFactor *= power;
            level++;
        }
        return new Result(powerFactor, speedFactor, level, parallels);
    }

    public record Result(long powerFactor, int speedFactor, int level, long parallels) {

        private ModifierFunction modifier() {
            if (level == 0) return ModifierFunction.IDENTITY;
            return ModifierFunction.builder()
                    .modifyAllContents(ContentModifier.multiplier(parallels))
                    .eutMultiplier(powerFactor)
                    .durationMultiplier(1.0 / speedFactor)
                    .addOCs(level)
                    .subtickParallels(parallels)
                    .build();
        }
    }
}
