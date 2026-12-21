package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.data.medicalcondition.MedicalCondition;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IOverclockMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.recipe.modifier.ParallelLogic;
import com.modularmc.gtpm.api.recipe.modifier.RecipeModifier;
import com.modularmc.gtpm.api.recipe.modifier.RecipeModifierList;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.common.capability.EnvironmentalHazardSavedData;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import org.jetbrains.annotations.NotNull;

import java.util.function.BiFunction;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@TransVariants(keyPrefix = "gtpm.recipe_modifier",
               value = {
                       @Variant(id = "coil_temperature_too_low",
                                source = "Coil Temperature Too Low",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "线圈温度不足")),
                       @Variant(id = "insufficient_voltage",
                                source = "Voltage Tier Too Low",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "电压等级不足")),
               })
public class GTRecipeModifiers {

    private static final RecipeModifier OVERCLOCK = (machine, recipe) -> machine instanceof IOverclockMachine electric ?
            electric.overclockRecipe(recipe) : ModifierFunction.IDENTITY;

    public static final BiFunction<MedicalCondition, Integer, RecipeModifier> ENVIRONMENT_REQUIREMENT = Util
            .memoize((condition, maxAllowedStrength) -> (machine, recipe) -> {
                if (!GTPMConfigHolder.INSTANCE.gameplay.environmentalHazards) return ModifierFunction.IDENTITY;
                if (!(machine.getLevel() instanceof ServerLevel serverLevel)) return ModifierFunction.NULL;

                EnvironmentalHazardSavedData data = EnvironmentalHazardSavedData.getOrCreate(serverLevel);
                BlockPos machinePos = machine.getBlockPos();
                var zone = data.getZoneByContainedPosAndCondition(machinePos, condition);
                if (zone == null) return ModifierFunction.IDENTITY;

                float strength = zone.strength();
                if (strength > maxAllowedStrength) return ModifierFunction.NULL;

                int multiplier = (1 + (int) (strength * 5 / maxAllowedStrength));
                if (multiplier > 5) return ModifierFunction.NULL;

                return ModifierFunction.builder()
                        .durationMultiplier(multiplier)
                        .build();
            });

    public static final RecipeModifier DEFAULT_ENVIRONMENT_REQUIREMENT = ENVIRONMENT_REQUIREMENT
            .apply(GTMedicalConditions.CARBON_MONOXIDE_POISONING, 1000);

    public static final RecipeModifier PARALLEL = GTRecipeModifiers::parallel;
    public static final RecipeModifier BATCH_MODE = new RecipeModifier.Described(GTRecipeModifiers::batchMode,
            REGISTRATE.tips("recipe_modifier.batch_mode", (tips, text) -> tips.line(
                    TipRole.SUPPORTED, text.line(line -> line
                            .source("Supports batch processing")
                            .translation(MinecraftLocale.ZH_CN, "支持批处理")))));

    public static final RecipeModifier PROCESSING = new RecipeModifierList(PARALLEL, OVERCLOCK);
    public static final RecipeModifier BATCH_PROCESSING = new RecipeModifierList(PARALLEL, OVERCLOCK, BATCH_MODE);
    public static final RecipeModifier CLEAN_BATCH_PROCESSING = new RecipeModifierList(
            DEFAULT_ENVIRONMENT_REQUIREMENT, PARALLEL, OVERCLOCK, BATCH_MODE);

    private static ModifierFunction parallel(MetaMachine machine, GTRecipe recipe) {
        var host = (IRecipeLogicMachine) machine;
        long parallels = ParallelLogic.getParallelAmount(machine, recipe, host.getConfiguredParallelLimit());
        return parallels == 0 ? ModifierFunction.NULL : host.parallelModifier(recipe, parallels);
    }

    public static @NotNull ModifierFunction batchMode(@NotNull MetaMachine machine, @NotNull GTRecipe recipe) {
        if (machine instanceof MultiblockControllerMachine controller && controller.isFormed() &&
                controller.isBatchEnabled()) {
            if (recipe.duration < GTPMConfigHolder.INSTANCE.machines.batchDuration) {
                long parallel = GTPMConfigHolder.INSTANCE.machines.batchDuration / recipe.duration;
                parallel = ParallelLogic.getParallelAmountWithoutEU(machine, recipe, parallel);

                if (parallel == 0) return ModifierFunction.NULL;
                if (parallel == 1) return ModifierFunction.IDENTITY;

                return ModifierFunction.builder()
                        .inputModifier(ContentModifier.multiplier(parallel))
                        .outputModifier(ContentModifier.multiplier(parallel))
                        .durationMultiplier(parallel)
                        .batchParallels(parallel)
                        .build();
            }
        }
        return ModifierFunction.IDENTITY;
    }

    public static final RecipeModifier CRACKING = new RecipeModifier.Described((machine, recipe) -> {
        double multiplier = ((CoilWorkableElectricMultiblockMachine) machine).getCoilType().crackingPower();
        return multiplier == 1 ? ModifierFunction.IDENTITY :
                ModifierFunction.builder().eutMultiplier(multiplier).build();
    }, ICoilType.CRACKING.tips());

    public static final RecipeModifier PYROLYSIS = new RecipeModifier.Described((machine, recipe) -> {
        var coil = ((CoilWorkableElectricMultiblockMachine) machine).getCoilType();
        return ModifierFunction.builder().durationMultiplier(100.0 / ICoilType.PYROLYSIS.value(coil)).build();
    }, ICoilType.PYROLYSIS.tips());
}
