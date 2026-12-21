package com.modularmc.gtpm.api.block;

import com.modularmc.gtpm.api.GTCEuAPI;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.machine.MachineTooltip;
import com.modularmc.gtpm.api.machine.feature.IOverclockMachine;
import com.modularmc.gtpm.api.multiblock.TierEffect;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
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
            REGISTRATE.tips("coil.smelting", (tips, text) -> {
                var formula = text.line(lang -> lang.source("%s × heating coil level")
                        .translation(MinecraftLocale.ZH_CN, "%s × 线圈等级"), SMELTING_PER_LEVEL);
                tips.line(TipRole.STAT, MachineTooltip.maxParallel(formula.withStyle(ChatFormatting.WHITE)))
                        .include(MachineTooltip.BUILT_IN_PARALLEL);
            }));

    TierEffect<ICoilType> PYROLYSIS = new TierEffect<>(
            coil -> coil.getTier() == 0 ? PYROLYSIS_BASE : (long) PYROLYSIS_STEP * (coil.getTier() + 1),
            REGISTRATE.tips("coil.pyrolysis", (tips, text) -> tips.line(TipRole.FEATURE, text.line(lang -> lang
                    .source("§aCupronickel§7 coils run %s%% slower. Each tier above §aKanthal§7 adds %s%% speed.")
                    .translation(MinecraftLocale.ZH_CN, "§a白铜§7线圈会使效率降低%s%%，§a坎塔尔合金§7后的每个线圈等级增加%s%%的速度。"),
                    TipSpec.count(100 - PYROLYSIS_BASE), TipSpec.count(PYROLYSIS_STEP)))));

    TierEffect<ICoilType> CRACKING = new TierEffect<>(coil -> Math.round(100 * coil.crackingPower()),
            REGISTRATE.tips("coil.cracking", (tips, text) -> tips.line(TipRole.BONUS, text.line(lang -> lang
                    .source("Each coil tier above §6Cupronickel§7 reduces power by %s%%§7 of base power.")
                    .translation(MinecraftLocale.ZH_CN, "使用§6白铜§7以上的线圈，每升一级降低基础功耗的%s%%§7。"),
                    TipSpec.count(CRACKING_DISCOUNT)))));

    TipSpec BLAST_FURNACE = REGISTRATE.tips("coil.blast_furnace", (tips, text) -> {
        var step = TipSpec.value(HEAT_STEP + "K");
        tips.line(TipSlot.FEATURES, TipRole.STAT, text.line(lang -> lang
                .source("For recipes requiring at least %s, each extra %s multiplies power by %s%%.")
                .translation(MinecraftLocale.ZH_CN, "配方要求至少%s时，每超出%s，耗能乘以%s%%。"),
                step, step, TipSpec.count(HEAT_DISCOUNT_PERCENT)))
                .line(TipSlot.FEATURES, TipRole.BONUS, text.line(lang -> lang
                        .source("Every %s§7 above the required temperature makes one overclock %s%%§7 efficient (perfect).")
                        .translation(MinecraftLocale.ZH_CN, "每超过配方温度%s§7，将一次超频的效率提高到%s%%§7（无损超频）。"),
                        TipSpec.value(2 * HEAT_STEP + "K"), TipSpec.count(100)))
                .line(TipRole.FEATURE, text.line(lang -> lang
                        .source("Each voltage tier above §fMV§7 adds %s to the heat capacity.")
                        .translation(MinecraftLocale.ZH_CN, "电压每高于§fMV§7一级，热容增加%s。"),
                        TipSpec.value(HEAT_PER_TIER + "K")));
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
        int temperature = blastTemperature(furnace.getVoltageTier());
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
