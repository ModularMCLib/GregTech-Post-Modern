package com.modularmc.gtpm.integration.xei;

import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.chance.logic.ExclusiveRolls;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.common.data.GTChanceLogics;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@TransPrefix(valuePrefix = "gtpm")
@VariantEnUS(id = "recipe.voltage", value = "Usage: %s A @ %s")
@VariantZhCN(id = "recipe.voltage", value = "功耗：%sA @ %s")
@VariantEnUS(id = "recipe.total_eu", value = "Total Usage: %s EU/t")
@VariantZhCN(id = "recipe.total_eu", value = "总功率：%s EU/t")
@VariantEnUS(id = "recipe.not_consumed", value = "Does not get consumed in the process")
@VariantZhCN(id = "recipe.not_consumed", value = "不在加工中消耗")
@VariantEnUS(id = "recipe.chance", value = "Chance: %s +%s/tier")
@VariantZhCN(id = "recipe.chance", value = "概率：%s + %s/电压等级")
@VariantEnUS(id = "recipe.explosive", value = "Explosive: %s")
@VariantZhCN(id = "recipe.explosive", value = "爆炸物：%s")
@VariantEnUS(id = "recipe.dimensions", value = "Dimensions: %s")
@VariantZhCN(id = "recipe.dimensions", value = "维度：%s")
@VariantEnUS(id = "recipe.scan_for_research", value = "Scan for Assembly Line")
@VariantZhCN(id = "recipe.scan_for_research", value = "装配线配方扫描")
@VariantEnUS(id = "gui.content.exclusive_group", value = "Group #%s · %s%% to select · %s%% per unit in group")
@VariantZhCN(id = "gui.content.exclusive_group", value = "互斥组 #%s · 选中概率 %s%% · 组内每单位概率 %s%%")
@VariantEnUS(id = "gui.content.chance_base", value = "Base Chance: %s%%")
@VariantZhCN(id = "gui.content.chance_base", value = "基础概率：%s%%")
@VariantEnUS(id = "gui.content.chance_no_boost", value = "Chance: %s%%")
@VariantZhCN(id = "gui.content.chance_no_boost", value = "概率：%s%%")
@VariantEnUS(id = "gui.content.chance_tier_boost_minus", value = "Bonus Chance: -%s%%/tier")
@VariantZhCN(id = "gui.content.chance_tier_boost_minus", value = "奖励概率：- %s%%/电压等级")
@VariantEnUS(id = "gui.content.per_tick", value = "§aConsumed/Produced Per Tick§r")
@VariantZhCN(id = "gui.content.per_tick", value = "§a每刻（tick）消耗/产生§r")
@VariantEnUS(id = "gui.content.range", value = "%s-%s")
@VariantZhCN(id = "gui.content.range", value = "%s-%s")
@VariantEnUS(id = "gui.content.tips.per_second_short", value = "§a/second§r")
@VariantZhCN(id = "gui.content.tips.per_second_short", value = "§a/秒§r")
@VariantEnUS(id = "gui.content.units.per_second", value = "/s")
@VariantZhCN(id = "gui.content.units.per_second", value = "/s")
@VariantEnUS(id = "jei.bedrock_fluid_diagram", value = "Bedrock Fluid Diagram")
@VariantZhCN(id = "jei.bedrock_fluid_diagram", value = "基岩流体生成信息")
@VariantEnUS(id = "jei.bedrock_ore_diagram", value = "Bedrock Ore Diagram")
@VariantZhCN(id = "jei.bedrock_ore_diagram", value = "基岩矿脉生成信息")
@VariantEnUS(id = "jei.fluid.dep_amount_hover", value = "The amount the vein will be depleted by")
@VariantZhCN(id = "jei.fluid.dep_amount_hover", value = "消耗后消耗的量")
@VariantEnUS(id = "jei.fluid.dep_chance_hover",
             value = "The percentage chance for the vein to be depleted upon harvest")
@VariantZhCN(id = "jei.fluid.dep_chance_hover", value = "开采流体矿脉时消耗的概率")
@VariantEnUS(id = "jei.fluid.dep_yield_hover", value = "The maximum yield of the vein when it is fully depleted")
@VariantZhCN(id = "jei.fluid.dep_yield_hover", value = "流体矿脉殆尽后能开采的最大流体量")
@VariantEnUS(id = "jei.fluid.depleted_rate", value = "Depleted Yield: %d")
@VariantZhCN(id = "jei.fluid.depleted_rate", value = "殆尽后产量：%d")
@VariantEnUS(id = "jei.fluid.depletion_amount", value = "Depletion Amount: %d")
@VariantZhCN(id = "jei.fluid.depletion_amount", value = "消耗量：%d")
@VariantEnUS(id = "jei.fluid.depletion_chance", value = "Depletion Chance: %d%%")
@VariantZhCN(id = "jei.fluid.depletion_chance", value = "消耗概率：%d%%")
@VariantEnUS(id = "jei.fluid.dimension", value = "Dimensions:")
@VariantZhCN(id = "jei.fluid.dimension", value = "维度：")
@VariantEnUS(id = "jei.fluid.max_hover", value = "The maximum yield that any fluid vein of this fluid can have")
@VariantZhCN(id = "jei.fluid.max_hover", value = "流体矿脉所能具有的的最大产量")
@VariantEnUS(id = "jei.fluid.max_yield", value = "Maximum Yield: %d")
@VariantZhCN(id = "jei.fluid.max_yield", value = "最大产量：%d")
@VariantEnUS(id = "jei.fluid.min_hover", value = "The minimum yield that any fluid vein of this fluid can have")
@VariantZhCN(id = "jei.fluid.min_hover", value = "流体矿脉所能具有的的最小产量")
@VariantEnUS(id = "jei.fluid.min_yield", value = "Minimum Yield: %d")
@VariantZhCN(id = "jei.fluid.min_yield", value = "最小产量：%d")
@VariantEnUS(id = "jei.fluid.vein_weight", value = "Vein Weight: %d")
@VariantZhCN(id = "jei.fluid.vein_weight", value = "矿脉权重：%d")
@VariantEnUS(id = "jei.fluid.weight_hover",
             value = "The Weight of the vein. Hover over the fluid to see any possible biome modifications")
@VariantZhCN(id = "jei.fluid.weight_hover", value = "流体矿脉的生成权重。鼠标悬于图标可查看该流体在特定生物群系中特殊的生成权重")
@VariantEnUS(id = "jei.materials.average_mass", value = "Average mass: %d")
@VariantZhCN(id = "jei.materials.average_mass", value = "平均质量：%d")
@VariantEnUS(id = "jei.materials.average_neutrons", value = "Average neutrons: %d")
@VariantZhCN(id = "jei.materials.average_neutrons", value = "平均中子数：%d")
@VariantEnUS(id = "jei.materials.average_protons", value = "Average protons: %d")
@VariantZhCN(id = "jei.materials.average_protons", value = "平均质子数：%d")
@VariantEnUS(id = "jei.multiblock_info", value = "Multiblock Info")
@VariantZhCN(id = "jei.multiblock_info", value = "多方块结构信息")
@VariantEnUS(id = "jei.ore.between.0", value = "Between Ore")
@VariantZhCN(id = "jei.ore.between.0", value = "中层矿石")
@VariantEnUS(id = "jei.ore.between.1", value = "Spawns in the middle %d layers of the vein, with other ores")
@VariantZhCN(id = "jei.ore.between.1", value = "和其他矿石一起生成在矿脉的中间%d层")
@VariantEnUS(id = "jei.ore.biome_weighting", value = "§d%s Weight: §3%d")
@VariantZhCN(id = "jei.ore.biome_weighting", value = "§d%s的生成权重：§3%d")
@VariantEnUS(id = "jei.ore.biome_weighting_no_spawn", value = "§d%s Weight: §cCannot Spawn")
@VariantZhCN(id = "jei.ore.biome_weighting_no_spawn", value = "§d%s的生成权重：§c无法生成")
@VariantEnUS(id = "jei.ore.biome_weighting_title", value = "§dModified Biome Total Weights:")
@VariantZhCN(id = "jei.ore.biome_weighting_title", value = "§d特定生物群系中的例外权重：")
@VariantEnUS(id = "jei.ore.ore_weight", value = "Weight in vein: %d%%")
@VariantZhCN(id = "jei.ore.ore_weight", value = "矿脉内生成权重：%d%%")
@VariantEnUS(id = "jei.ore.primary.0", value = "Top Ore")
@VariantZhCN(id = "jei.ore.primary.0", value = "顶层矿石")
@VariantEnUS(id = "jei.ore.primary.1", value = "Spawns in the top %d layers of the vein")
@VariantZhCN(id = "jei.ore.primary.1", value = "在矿脉的顶部%d层生成")
@VariantEnUS(id = "jei.ore.secondary.0", value = "Bottom Ore")
@VariantZhCN(id = "jei.ore.secondary.0", value = "底层矿石")
@VariantEnUS(id = "jei.ore.secondary.1", value = "Spawns in the bottom %d layers of the vein")
@VariantZhCN(id = "jei.ore.secondary.1", value = "在矿脉的底部%d层生成")
@VariantEnUS(id = "jei.ore.sporadic.0", value = "Sporadic Ore")
@VariantZhCN(id = "jei.ore.sporadic.0", value = "散布矿石")
@VariantEnUS(id = "jei.ore.sporadic.1", value = "Spawns anywhere in the vein")
@VariantZhCN(id = "jei.ore.sporadic.1", value = "生成在矿脉的任何地方")
@VariantEnUS(id = "jei.ore.surface_rock.0", value = "Surface Rocks with this material denote vein spawn locations.")
@VariantZhCN(id = "jei.ore.surface_rock.0", value = "这种地表岩石标志着矿脉的生成位置。")
@VariantEnUS(id = "jei.ore.surface_rock.1",
             value = "They can be broken for 3 Tiny Piles of the dust, with Fortune giving a bonus.")
@VariantZhCN(id = "jei.ore.surface_rock.1", value = "挖掘掉落3小撮粉受时运加成")
@VariantEnUS(id = "jei.ore_processing_diagram", value = "Ore Processing Diagram")
@VariantZhCN(id = "jei.ore_processing_diagram", value = "矿物处理流程图")
@VariantEnUS(id = "jei.ore_vein_diagram", value = "Ore Vein Diagram")
@VariantZhCN(id = "jei.ore_vein_diagram", value = "矿脉生成信息")
@VariantEnUS(id = "jei.ore_vein_diagram.chance", value = "§eChance: %s§r")
@VariantZhCN(id = "jei.ore_vein_diagram.chance", value = "§e概率：%s§r")
@VariantEnUS(id = "jei.ore_vein_diagram.dimensions", value = "Dimensions:")
@VariantZhCN(id = "jei.ore_vein_diagram.dimensions", value = "维度：")
@VariantEnUS(id = "jei.ore_vein_diagram.weight", value = "Weight: %s")
@VariantZhCN(id = "jei.ore_vein_diagram.weight", value = "权重：%s")
@VariantEnUS(id = "jei.programmed_circuit", value = "Programmed Circuit Page")
@VariantZhCN(id = "jei.programmed_circuit", value = "编程电路页")
@VariantEnUS(id = "gui.content.chance_base_logic", value = "Base Chance: %s%% (%s)")
@VariantZhCN(id = "gui.content.chance_base_logic", value = "基础概率：%s%% (%s)")
@VariantEnUS(id = "gui.content.chance_boosted", value = "Chance at Tier: %s%%")
@VariantZhCN(id = "gui.content.chance_boosted", value = "当前等级概率：%s%%")
@VariantEnUS(id = "gui.content.chance_boosted_logic", value = "Chance at Tier: %s%% (%s)")
@VariantZhCN(id = "gui.content.chance_boosted_logic", value = "当前等级概率：%s%%（%s）")
@VariantEnUS(id = "gui.content.chance_nc", value = "§cNot Consumed§r")
@VariantZhCN(id = "gui.content.chance_nc", value = "§c不会被消耗§r")
@VariantEnUS(id = "gui.content.chance_no_boost_logic", value = "Chance: %s%% (%s)")
@VariantZhCN(id = "gui.content.chance_no_boost_logic", value = "概率：%s%%（%s）")
@VariantEnUS(id = "recipe.duration", value = "Duration: %s secs")
@VariantZhCN(id = "recipe.duration", value = "耗时：%s秒")
@VariantEnUS(id = "recipe.max_eu", value = "Max. EU: %s EU")
@VariantZhCN(id = "recipe.max_eu", value = "最大功率：%s EU")
@VariantEnUS(id = "recipe.total", value = "Total: %s EU")
@VariantZhCN(id = "recipe.total", value = "总计：%s EU")
public final class GTRecipeXEIHelper {

    public static final int LINE_HEIGHT = 10;

    private GTRecipeXEIHelper() {}

    @NotNull
    public static List<Component> getRecipeParaText(GTRecipeDefinition recipe, int duration, long eu) {
        List<Component> texts = new ObjectArrayList<>();
        if (!RecipeData.getBoolean(recipe.data, "hide_duration")) {
            texts.add(Component.translatable("gtpm.recipe.duration", NumberUtils.formatGrouped(duration / 20f)));
        }
        if (eu != 0) {
            long work = RecipeData.getLong(recipe.data, CWURecipeCapability.TOTAL_CWU);
            long ticks = duration;
            if (work > 0) {
                long minimum = CWURecipeCapability.sum(recipe.tickInputs.get(CWURecipeCapability.CAP));
                ticks = Math.ceilDiv(work, Math.max(1, minimum));
            }
            long total = MathUtils.saturatedMultiplyNonNegative(Math.abs(eu), ticks);
            texts.add(Component.translatable(work > 0 ? "gtpm.recipe.max_eu" : "gtpm.recipe.total",
                    NumberUtils.formatGrouped(total)));
        }

        return texts;
    }

    /** The same item/fluid choice is shared within one side and phase of the displayed recipe. */
    public static double selectionChance(GTRecipeDefinition recipe, Content content, IO io, boolean tick) {
        if (content.group == null) return 1;
        var stage = io == IO.IN ? (tick ? recipe.tickInputs : recipe.inputs) :
                (tick ? recipe.tickOutputs : recipe.outputs);
        return (double) content.group.chance() / ExclusiveRolls.groups(stage).denominator();
    }

    public static void setConsumedChance(Content content, ChanceLogic logic, List<Component> tooltips,
                                         int boostedChance, double selection) {
        if (content.group != null) {
            tooltips.add(Component.translatable("gtpm.gui.content.exclusive_group", content.group.id(),
                    FormattingUtil.formatNumber2Places(100 * selection),
                    FormattingUtil.formatNumber2Places(100d * boostedChance / content.maxChance))
                    .withStyle(ChatFormatting.YELLOW));
            if (content.tierChanceBoost == 0) return;
            logic = GTChanceLogics.OR;
        }
        if (content.chance >= content.maxChance) return;
        if (boostedChance == 0) {
            tooltips.add(Component.translatable("gtpm.gui.content.chance_nc"));
            return;
        }

        float baseChanceFloat = 100f * content.chance / content.maxChance;
        if (content.tierChanceBoost != 0) {
            float boostedChanceFloat = 100f * boostedChance / content.maxChance;

            if (logic != GTChanceLogics.NONE && logic != GTChanceLogics.OR) {
                tooltips.add(Component.translatable("gtpm.gui.content.chance_base_logic",
                        FormattingUtil.formatNumber2Places(baseChanceFloat), logic.getTranslation())
                        .withStyle(ChatFormatting.YELLOW));
            } else {
                tooltips.add(FormattingUtil.formatPercentage2Places("gtpm.gui.content.chance_base",
                        baseChanceFloat));
            }

            String key = "gtpm.gui.content.chance_tier_boost_" +
                    ((content.tierChanceBoost > 0) ? "plus" : "minus");
            tooltips.add(FormattingUtil.formatPercentage2Places(key,
                    Math.abs(100f * content.tierChanceBoost / content.maxChance)));

            if (logic != GTChanceLogics.NONE && logic != GTChanceLogics.OR) {
                tooltips.add(Component.translatable("gtpm.gui.content.chance_boosted_logic",
                        FormattingUtil.formatNumber2Places(boostedChanceFloat), logic.getTranslation())
                        .withStyle(ChatFormatting.YELLOW));
            } else {
                tooltips.add(FormattingUtil.formatPercentage2Places("gtpm.gui.content.chance_boosted",
                        boostedChanceFloat));
            }
        } else if (logic != GTChanceLogics.NONE && logic != GTChanceLogics.OR) {
            tooltips.add(Component.translatable("gtpm.gui.content.chance_no_boost_logic",
                    FormattingUtil.formatNumber2Places(baseChanceFloat), logic.getTranslation())
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            tooltips.add(FormattingUtil.formatPercentage2Places("gtpm.gui.content.chance_no_boost",
                    baseChanceFloat));
        }
    }
}
