package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.feature.IOverclockMachine;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.recipe.modifier.ParallelLogic;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

/**
 * A machine's cost and speed per overclock. Both factors are positive whole numbers.
 * Share one immutable setting per machine family. Sub-tick copies never consume ordinary parallel slots.
 */
@NullMarked
public record OverclockingLogic(int power, int speed, boolean subtick) {

    public static final OverclockingLogic LOSSY = new OverclockingLogic(4, 2, false);
    public static final OverclockingLogic PERFECT = new OverclockingLogic(4, 4, false);
    public static final OverclockingLogic HIGH_LOSS = new OverclockingLogic(8, 2, false);
    public static final OverclockingLogic LOSSY_SUBTICK = LOSSY.withSubtick();
    public static final OverclockingLogic PERFECT_SUBTICK = PERFECT.withSubtick();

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
