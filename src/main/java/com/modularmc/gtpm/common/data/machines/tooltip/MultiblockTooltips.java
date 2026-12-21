package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.registrate.localization.MinecraftLocale;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class MultiblockTooltips {

    public static final TipSpec ELECTRIC_BLAST_FURNACE = REGISTRATE.tips("electric_blast_furnace", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Where's the electric smoker?")
                    .translation(MinecraftLocale.ZH_CN, "电力高炉有了，那电力烟熏炉呢？"))));

    public static final TipSpec DISTILLATION_TOWER = REGISTRATE.tips("distillation_tower", (tips, text) -> tips
            .line(TipRole.STAT, text.line(lang -> lang
                    .source("§eRequirement: §fEach fluid product of a distillation recipe needs its own layer.")
                    .translation(MinecraftLocale.ZH_CN, "§e运行要求：§f蒸馏配方的每种流体产物都需要一层蒸馏塔节。"))));

    public static final TipSpec RESEARCH_STATION = REGISTRATE.tips("research_station", (tips, text) -> tips
            .line(TipSlot.SUMMARY, TipRole.LORE, text.line(lang -> lang.source("More than just a Multiblock Scanner")
                    .translation(MinecraftLocale.ZH_CN, "不仅仅是一个多方块扫描仪")))
            .line(TipRole.FEATURE,
                    text.line(lang -> lang.source("Used to scan onto §fData Orbs§7 and §fData Modules§7.")
                            .translation(MinecraftLocale.ZH_CN, "用于扫描§f数据球§7和§f数据模块§7。")))
            .line(TipRole.REQUIREMENT, text.line(lang -> lang.source("Requires §fComputation§7 to work.")
                    .translation(MinecraftLocale.ZH_CN, "需要§f算力§7来进行工作。")))
            .line(TipRole.BONUS,
                    text.line(lang -> lang.source("Providing more Computation allows the recipe to run faster.")
                            .translation(MinecraftLocale.ZH_CN, "提供更多的算力可以使研究进展的更快。"))));

    public static final TipSpec HIGH_PERFORMANCE_COMPUTATION_ARRAY = REGISTRATE.tips("hpca", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Just your average Supercomputer")
                    .translation(MinecraftLocale.ZH_CN, "只是普通的超级计算机")))
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Used to generate §fComputation§7 (and heat).")
                    .translation(MinecraftLocale.ZH_CN, "用于生产§f算力§7（同时会产生热量）。")))
            .line(TipRole.REQUIREMENT,
                    text.line(
                            lang -> lang.source("Requires HPCA components to generate §fCWU/t§7 (Compute Work Units).")
                                    .translation(MinecraftLocale.ZH_CN, "需要HPCA组件来生产§fCWU/t§7（计算工作单元）。")))
            .line(TipSlot.REQUIREMENTS, TipRole.WARNING, text.line(lang -> lang
                    .source("Overheating can damage computation components.")
                    .translation(MinecraftLocale.ZH_CN, "过热可能损坏计算组件。"))));

    private MultiblockTooltips() {}
}
