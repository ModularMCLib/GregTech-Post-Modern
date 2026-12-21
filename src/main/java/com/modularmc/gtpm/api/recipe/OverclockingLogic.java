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

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

/**
 * A machine's cost and speed per overclock. Both factors are positive whole numbers.
 * Share one immutable setting per machine family. Sub-tick copies never consume ordinary parallel slots.
 */
@TransVariants(keyPrefix = "gtpm.overclock",
               value = {
                       @Variant(id = "lossy",
                                source = "Lossy overclocking",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "有损超频")),
                       @Variant(id = "perfect",
                                source = "Perfect overclocking",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无损超频")),
                       @Variant(id = "high_loss",
                                source = "High-loss overclocking",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "超损超频")),
                       @Variant(id = "custom",
                                source = "Custom overclocking",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "特殊超频")),
                       @Variant(id = "step",
                                source = "%s · §apower %s§7, §bspeed %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "%s · 每档§a功耗 %s§7，§b速度 %s")),
                       @Variant(id = "subtick",
                                source = "§dSub-tick parallels§7 · at §f1 tick§7, each extra step gives %s throughput",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§d亚刻并行§7 · 达到 §f1 Tick§7 后每档额外并行 %s")),
                       @Variant(id = "minimum",
                                source = "Overclocking stops at §f1 tick",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "加工时间达到 §f1 Tick§r 后停止超频"))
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
        var tips = TipSpec.builder().line(TipSlot.MODIFIERS, TipRole.STAT,
                Component.translatable("gtpm.overclock.step", modeName(), TipSpec.value("×" + power),
                        TipSpec.value("×" + speed)).withStyle(ChatFormatting.GRAY));
        if (subtick) {
            tips.line(TipSlot.MODIFIERS, TipRole.SUPPORTED,
                    Component.translatable("gtpm.overclock.subtick", TipSpec.value("×" + speed)));
        } else {
            tips.line(TipSlot.MODIFIERS, TipRole.DETAIL, Component.translatable("gtpm.overclock.minimum"));
        }
        return tips.build();
    }

    private Component modeName() {
        if (power == speed) return Component.translatable("gtpm.overclock.perfect").withStyle(ChatFormatting.GREEN);
        if (power == LOSSY.power && speed == LOSSY.speed)
            return Component.translatable("gtpm.overclock.lossy").withStyle(ChatFormatting.GOLD);
        if (power == HIGH_LOSS.power && speed == HIGH_LOSS.speed)
            return Component.translatable("gtpm.overclock.high_loss").withStyle(ChatFormatting.RED);
        return Component.translatable("gtpm.overclock.custom").withStyle(ChatFormatting.AQUA);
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
