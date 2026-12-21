package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.registrate.localization.MinecraftLocale;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class MultiblockTooltips {

    public static final TipSpec ELECTRIC_BLAST_FURNACE = REGISTRATE.tips("electric_blast_furnace", (tips, text) -> tips
            .line(TipRole.LORE, text.line(lang -> lang.source("Where's the electric smoker?")
                    .translation(MinecraftLocale.ZH_CN, "电力高炉有了，那电力烟熏炉呢？")))
            .include(ICoilType.BLAST_FURNACE));

    public static final TipSpec RESEARCH_STATION = REGISTRATE.tips("research_station", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("More than just a Multiblock Scanner")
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
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Just your average Supercomputer")
                    .translation(MinecraftLocale.ZH_CN, "只是普通的超级计算机")))
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Used to generate §fComputation§7 (and heat).")
                    .translation(MinecraftLocale.ZH_CN, "用于生产§f算力§7（同时会产生热量）。")))
            .line(TipRole.REQUIREMENT,
                    text.line(
                            lang -> lang.source("Requires HPCA components to generate §fCWU/t§7 (Compute Work Units).")
                                    .translation(MinecraftLocale.ZH_CN, "需要HPCA组件来生产§fCWU/t§7（计算工作单元）。"))));

    private MultiblockTooltips() {}
}
