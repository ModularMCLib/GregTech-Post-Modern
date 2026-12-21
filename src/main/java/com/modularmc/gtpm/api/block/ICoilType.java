package com.modularmc.gtpm.api.block;

import com.modularmc.gtpm.api.GTCEuAPI;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.machine.feature.IOverclockMachine;
import com.modularmc.gtpm.api.multiblock.TierEffect;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.registrate.localization.MinecraftLocale;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.Lazy;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

/** Coil statistics shared by formed structures and item tooltips. Rules use read-only tier data. */
public interface ICoilType {

    /** All coil implementations supply the same immutable inputs to these shared processing rules. */
    int SMELTING_PER_LEVEL = 32;
    int HEAT_STEP = 900;
    int HEAT_PER_TIER = 100;
    int HEAT_DISCOUNT_PERCENT = 95;
    int CRACKING_DISCOUNT = 10;
    int PYROLYSIS_BASE = 75;
    int PYROLYSIS_STEP = 50;

    TierEffect<ICoilType> SMELTING = new TierEffect<>(coil -> (long) SMELTING_PER_LEVEL * coil.getLevel(),
            REGISTRATE.tips("coil.smelting", (tips, text) -> tips.line(TipRole.BONUS, text.line(lang -> lang
                    .source("Built-in parallels = %s × heating coil level")
                    .translation(MinecraftLocale.ZH_CN, "自带并行上限 = %s × 线圈等级"), TipSpec.count(SMELTING_PER_LEVEL))
                    .withStyle(ChatFormatting.LIGHT_PURPLE))));

    TierEffect<ICoilType> PYROLYSIS = new TierEffect<>(
            coil -> coil.getTier() == 0 ? PYROLYSIS_BASE : (long) PYROLYSIS_STEP * (coil.getTier() + 1),
            REGISTRATE.tips("coil.pyrolysis", (tips, text) -> tips.line(TipRole.BONUS, text.line(lang -> lang
                    .source("%s runs at %s speed, %s at %s, then +%s points per tier.")
                    .translation(MinecraftLocale.ZH_CN, "%s速度为 %s，%s为 %s，之后每级增加 %s 个百分点。"),
                    cupronickel(), TipSpec.value(PYROLYSIS_BASE + "%"),
                    Component.translatable("material.gtpm.kanthal").withStyle(ChatFormatting.AQUA),
                    TipSpec.value(2 * PYROLYSIS_STEP + "%"), TipSpec.count(PYROLYSIS_STEP))
                    .withStyle(ChatFormatting.GRAY))));

    TierEffect<ICoilType> CRACKING = new TierEffect<>(coil -> Math.round(100 * coil.crackingPower()),
            REGISTRATE.tips("coil.cracking", (tips, text) -> tips.line(TipRole.BONUS, text.line(lang -> lang
                    .source("Each coil tier above %s reduces power by %s of base power.")
                    .translation(MinecraftLocale.ZH_CN, "从%s线圈起，每升一级降低基础功耗的 %s。"),
                    cupronickel(), TipSpec.value(CRACKING_DISCOUNT + "%")).withStyle(ChatFormatting.GRAY))));

    private static Component cupronickel() {
        return Component.translatable("material.gtpm.cupronickel").withStyle(ChatFormatting.GOLD);
    }

    TipSpec BLAST_FURNACE = REGISTRATE.tips("coil.blast_furnace", (tips, text) -> {
        var step = TipSpec.value(HEAT_STEP + " K");
        tips
                .line(TipRole.BONUS, text.line(lang -> lang
                        .source("Each voltage tier above %s adds %s.")
                        .translation(MinecraftLocale.ZH_CN, "电压每高于 %s 一级，热容增加 %s。"),
                        Component.literal("MV").withStyle(ChatFormatting.AQUA), TipSpec.value(HEAT_PER_TIER + " K"))
                        .withStyle(ChatFormatting.GRAY))
                .line(TipRole.BONUS, text.line(lang -> lang
                        .source("For recipes ≥ %s, each extra %s multiplies power by %s.")
                        .translation(MinecraftLocale.ZH_CN, "配方要求 ≥ %s 时，每超出 %s，功耗乘以 %s。"),
                        step, step, TipSpec.value(HEAT_DISCOUNT_PERCENT + "%"))
                        .withStyle(ChatFormatting.GRAY))
                .line(TipRole.BONUS, text.line(lang -> lang
                        .source("Every %s above the required temperature makes one overclock perfect.")
                        .translation(MinecraftLocale.ZH_CN, "每超过配方要求 %s，获得一次无损超频。"),
                        TipSpec.value(2 * HEAT_STEP + " K")).withStyle(ChatFormatting.GRAY));
    });

    /** Per-tier reduction, applied to the overclocked EU/t before integer rounding. */
    default double crackingPower() {
        return 1.0 - getTier() * (CRACKING_DISCOUNT / 100.0);
    }

    /** Combined EU/t before overclocking for a positive number of smelting operations. */
    default long smeltingPower(long parallels) {
        return Math.max(1, 4 * (parallels / (8L * getEnergyDiscount())));
    }

    /** Effective furnace temperature for the formed voltage tier. */
    default int blastTemperature(int tier) {
        return getCoilTemperature() + HEAT_PER_TIER * Math.max(0, tier - GTValues.MV);
    }

    /** Apply the heat discount before overclocking. This does not mutate the recipe or reserve power. */
    default ModifierFunction blastOverclock(IOverclockMachine furnace, GTRecipe recipe) {
        int temperature = blastTemperature(furnace.getTier());
        int required = RecipeData.getInt(recipe.data, "ebf_temp");
        if (!RecipeData.contains(recipe.data, "ebf_temp") || required > temperature) {
            return ModifierFunction.cancel(Component.translatable("gtpm.recipe_modifier.coil_temperature_too_low"));
        }
        int steps = (temperature - required) / HEAT_STEP;
        var oc = furnace.getOverclock().getModifier(furnace, recipe, furnace.getOverclockVoltage(), steps / 2);
        if (required < HEAT_STEP || steps == 0) return oc;
        double factor = Math.pow(HEAT_DISCOUNT_PERCENT / 100.0, steps);
        return oc.compose(ModifierFunction.builder().eutMultiplier(factor).build());
    }

    /**
     * @return The Unique Name of the Heating Coil
     */
    @NotNull
    String getName();

    /**
     * @return the temperature the Heating Coil provides
     */
    int getCoilTemperature();

    /**
     * This is used for the amount of parallel recipes in the multi smelter
     *
     * @return the level of the Heating Coil
     */
    int getLevel();

    /**
     * This is used for the energy discount in the multi smelter
     *
     * @return the energy discount of the Heating Coil
     */
    int getEnergyDiscount();

    /**
     * This is used for the energy discount in the cracking unit and pyrolyse oven
     *
     * @return the tier of the coil
     */
    int getTier();

    /**
     * @return the {@link Material} of the Heating Coil if it has one, otherwise {@code GTMaterials.NULL}
     */
    Material getMaterial();

    /**
     * @return the {@link ResourceLocation} defining the base texture of the coil
     */
    ResourceLocation getTexture();

    Lazy<ICoilType[]> ALL_COILS_TEMPERATURE_SORTED = Lazy.of(() -> GTCEuAPI.HEATING_COILS.keySet().stream()
            .sorted(Comparator.comparingInt(ICoilType::getCoilTemperature))
            .toArray(ICoilType[]::new));

    @Nullable
    static ICoilType getMinRequiredType(int requiredTemperature) {
        return Arrays.stream(ALL_COILS_TEMPERATURE_SORTED.get())
                .filter(coil -> coil.getCoilTemperature() >= requiredTemperature)
                .findFirst().orElse(null);
    }
}
