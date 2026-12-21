package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.client.util.TooltipHelper;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.machine.trait.hpca.HPCAComponentTrait;
import com.modularmc.gtpm.common.machine.trait.hpca.HPCAComputationProviderTrait;
import com.modularmc.gtpm.common.machine.trait.hpca.HPCACoolantProviderTrait;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class HPCAComponentTooltips {

    private static final TipSpec.Template UPKEEP = REGISTRATE.tipText("hpca_component.upkeep",
            lang -> lang.source("§eUpkeep Energy: §7%s EU/t").translation(MinecraftLocale.ZH_CN, "§e维持耗能：§7%s EU/t"));
    private static final TipSpec.Template MAX_ENERGY = REGISTRATE.tipText("hpca_component.max_energy",
            lang -> lang.source("§6Max Energy Use: §7%s EU/t").translation(MinecraftLocale.ZH_CN, "§6最大耗能：§7%s EU/t"));
    private static final TipSpec.Template COMPUTATION = REGISTRATE.tipText("hpca_component.computation",
            lang -> lang.source("§9Computation: §7%s CWU/t").translation(MinecraftLocale.ZH_CN, "§9算力：§7%s CWU/t"));
    private static final TipSpec.Template COOLING_REQUIRED = REGISTRATE.tipText("hpca_component.cooling_required",
            lang -> lang.source("§cRequires up to §7%s cooling").translation(MinecraftLocale.ZH_CN, "§c最多需要 §7%s 冷却"));
    private static final TipSpec.Template COOLING_PROVIDED = REGISTRATE.tipText("hpca_component.cooling_provided",
            lang -> lang.source("§aCooling Provided: §7%s").translation(MinecraftLocale.ZH_CN, "§a提供冷却：§7%s"));
    private static final TipSpec.Template COOLANT = REGISTRATE.tipText("hpca_component.coolant",
            lang -> lang.source("§cRequires up to §7%s mB/t§7 of %s")
                    .translation(MinecraftLocale.ZH_CN, "§c最多需要 §7%s mB/t§7 的%s"));
    private static final TipSpec ACTIVE_COOLING = REGISTRATE.tips("hpca_component.active_cooling", (tips, text) -> tips
            .line(TipRole.STAT, text.line(lang -> lang.source("§bCooling type: §fActive")
                    .translation(MinecraftLocale.ZH_CN, "§b冷却类型：§f主动"))));
    private static final TipSpec PASSIVE_COOLING = REGISTRATE.tips("hpca_component.passive_cooling",
            (tips, text) -> tips
                    .line(TipRole.STAT, text.line(lang -> lang.source("§bCooling type: §fPassive")
                            .translation(MinecraftLocale.ZH_CN, "§b冷却类型：§f被动"))));
    private static final TipSpec BRIDGE = REGISTRATE.tips("hpca_component.bridge", (tips, text) -> tips
            .line(TipSlot.SUMMARY, TipRole.SUPPORTED,
                    text.line(lang -> lang.source("Allows the §fHPCA§7 to connect to §fNetwork Switches")
                            .translation(MinecraftLocale.ZH_CN, "允许§fHPCA§7与§f网络交换机§7连接"))));
    private static final TipSpec OVERHEAT = REGISTRATE.tips("hpca_component.overheat", (tips, text) -> {
        var warning = text.template(lang -> lang.source("HPCA overheating can damage this component")
                .translation(MinecraftLocale.ZH_CN, "HPCA 过热可能损坏此组件"));
        tips.dynamicLine(TipSlot.REQUIREMENTS, TipRole.WARNING,
                context -> warning.component().withStyle(TooltipHelper.BLINKING_ORANGE.getCurrent()));
    });

    private HPCAComponentTooltips() {}

    public static TipSpec component(HPCAComponentTrait specification) {
        var tips = TipSpec.builder().include(PartTooltips.EXCLUSIVE);
        if (specification.upkeepEUt() > 0 && specification.upkeepEUt() != specification.maxEUt()) {
            tips.line(TipRole.STAT, UPKEEP.component(NumberUtils.formatGrouped(specification.upkeepEUt())));
        }
        if (specification.maxEUt() > 0) {
            tips.line(TipRole.STAT, MAX_ENERGY.component(NumberUtils.formatGrouped(specification.maxEUt())));
        }
        if (specification instanceof HPCAComputationProviderTrait computation) {
            tips.line(TipRole.STAT, COMPUTATION.component(computation.getCWUPerTick()))
                    .line(TipRole.STAT, COOLING_REQUIRED.component(computation.getCoolingPerTick()));
        } else if (specification instanceof HPCACoolantProviderTrait cooling) {
            tips.include(cooling.isActiveCooler() ? ACTIVE_COOLING : PASSIVE_COOLING);
            if (cooling.isActiveCooler()) {
                tips.line(TipRole.STAT,
                        COOLANT.component(cooling.getMaxCoolantPerTick(), GTMaterials.PCBCoolant.getLocalizedName()));
            }
            tips.line(TipRole.STAT, COOLING_PROVIDED.component(cooling.getCoolingAmount()));
        }
        if (specification.allowBridging()) tips.include(BRIDGE);
        if (specification.canBeDamaged()) tips.include(OVERHEAT);
        return tips.build();
    }
}
