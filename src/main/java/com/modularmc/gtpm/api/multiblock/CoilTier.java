package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.machine.MachineTooltip;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

/** Shared coil rules in block tooltip order. Each machine uses only its selected effect. */
@NullMarked
public final class CoilTier extends StructureTier<ICoilType> {

    private static final int SMELTING_PER_LEVEL = 32;
    private static final int HEAT_STEP = 900;
    private static final int HEAT_PER_TIER = 100;
    private static final int HEAT_DISCOUNT_PERCENT = 95;
    private static final int CRACKING_DISCOUNT = 10;
    private static final int PYROLYSIS_BASE = 75;
    private static final int PYROLYSIS_STEP = 50;

    public CoilTier(Registration<ICoilType> definition) {
        super(definition);
    }

    public final TierEffect<ICoilType> blastFurnace = effect("coil.blast_furnace", ICoilType::getCoilTemperature)
            .tips((tips, text) -> {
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
            })
            .itemTips(
                    (coil, heat, lines) -> lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_heat", heat)))
            .register();

    public final TierEffect<ICoilType> smelting = effect("coil.smelting",
            coil -> (long) SMELTING_PER_LEVEL * coil.getLevel())
            .tips((tips, text) -> {
                var formula = text.line(lang -> lang.source("%s × heating coil level")
                        .translation(MinecraftLocale.ZH_CN, "%s × 线圈等级"), SMELTING_PER_LEVEL);
                tips.line(TipRole.STAT, MachineTooltip.maxParallel(formula.withStyle(ChatFormatting.WHITE)))
                        .include(MachineTooltip.BUILT_IN_PARALLEL);
            })
            .itemTips((coil, parallels, lines) -> {
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_smelter"));
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_parallel_smelter", parallels));
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_energy_smelter",
                        smeltingPower(coil, parallels)));
            })
            .register();

    public final TierEffect<ICoilType> pyrolysis = effect("coil.pyrolysis",
            coil -> coil.getTier() == 0 ? PYROLYSIS_BASE : (long) PYROLYSIS_STEP * (coil.getTier() + 1))
            .tips((tips, text) -> tips.line(TipRole.FEATURE, text.line(lang -> lang
                    .source("§aCupronickel§7 coils run %s%% slower. Each tier above §aKanthal§7 adds %s%% speed.")
                    .translation(MinecraftLocale.ZH_CN, "§a白铜§7线圈会使效率降低%s%%，§a坎塔尔合金§7后的每个线圈等级增加%s%%的速度。"),
                    TipSpec.count(100 - PYROLYSIS_BASE), TipSpec.count(PYROLYSIS_STEP))))
            .itemTips((coil, speed, lines) -> {
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_pyro"));
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_speed_pyro", speed));
            })
            .register();

    public final TierEffect<ICoilType> cracking = effect("coil.cracking", coil -> Math.round(100 * crackingPower(coil)))
            .tips((tips, text) -> tips.line(TipRole.BONUS, text.line(lang -> lang
                    .source("Each coil tier above §6Cupronickel§7 reduces power by %s%%§7 of base power.")
                    .translation(MinecraftLocale.ZH_CN, "使用§6白铜§7以上的线圈，每升一级降低基础功耗的%s%%§7。"),
                    TipSpec.count(CRACKING_DISCOUNT))))
            .itemTips((coil, power, lines) -> {
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_cracking"));
                lines.add(Component.translatable("block.gtpm.wire_coil.tooltip_energy_cracking", power));
            })
            .register();

    /** Preserve the unrounded multiplier for recipe power. Only the displayed percentage is rounded. */
    public double crackingPower(ICoilType coil) {
        return 1.0 - coil.getTier() * (CRACKING_DISCOUNT / 100.0);
    }

    public long smeltingPower(ICoilType coil, long parallels) {
        return Math.max(1, 4 * (parallels / (8L * coil.getEnergyDiscount())));
    }

    public int blastTemperature(WorkableElectricMultiblockMachine furnace) {
        return (int) blastFurnace.value(furnace) + HEAT_PER_TIER * Math.max(0, furnace.getVoltageTier() - GTValues.MV);
    }

    @Trans(source = "Coil Temperature Too Low",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "线圈温度不足"))
    private static final String COIL_TEMPERATURE_TOO_LOW_KEY = "gtpm.recipe_modifier.coil_temperature_too_low";

    public ModifierFunction blastOverclock(WorkableElectricMultiblockMachine furnace, GTRecipe recipe) {
        int temperature = blastTemperature(furnace);
        int required = RecipeData.getInt(recipe.data, "ebf_temp");
        if (!RecipeData.contains(recipe.data, "ebf_temp") || required > temperature) {
            return ModifierFunction.cancel(Component.translatable(COIL_TEMPERATURE_TOO_LOW_KEY));
        }
        int steps = (temperature - required) / HEAT_STEP;
        var oc = furnace.getOverclock().getModifier(furnace, recipe, furnace.getOverclockVoltage(), steps / 2);
        if (required < HEAT_STEP || steps == 0) return oc;
        double factor = Math.pow(HEAT_DISCOUNT_PERCENT / 100.0, steps);
        return oc.compose(ModifierFunction.builder().eutMultiplier(factor).build());
    }
}
