package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.machine.multiblock.CleanroomType;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.registrate.localization.MinecraftLocale;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class MaintenanceTooltips {

    private static final TipSpec DISABLED = REGISTRATE.tips("maintenance_hatch.disabled", (tips, text) -> tips
            .line(TipRole.UNSUPPORTED,
                    text.line(lang -> lang.source("Maintenance is disabled by the server configuration")
                            .translation(MinecraftLocale.ZH_CN, "服务端配置已关闭维护机制"))));
    public static final TipSpec MANUAL = maintenance(REGISTRATE.tips("maintenance_hatch", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Repairs multiblock faults with tools or duct tape")
                    .translation(MinecraftLocale.ZH_CN, "使用工具或胶带修复多方块结构的维护故障")))));
    public static final TipSpec AUTOMATIC = maintenance(REGISTRATE.tips("auto_maintenance_hatch", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Automatically handles multiblock maintenance")
                    .translation(MinecraftLocale.ZH_CN, "自动维护多方块结构")))));
    private static final TipSpec CLEANING = REGISTRATE.tips("cleaning_maintenance_hatch", (tips, text) -> tips
            .line(TipRole.SUPPORTED, text.line(lang -> lang.source("Provides air purification")
                    .translation(MinecraftLocale.ZH_CN, "附带清洁功能")))
            .line(TipSlot.FEATURES, TipRole.STAT, text.line(lang -> lang.source("Cleanroom type:")
                    .translation(MinecraftLocale.ZH_CN, "清洁方式："))));

    private MaintenanceTooltips() {}

    public static TipSpec maintenance(TipSpec active) {
        return TipSpec.builder()
                .include(PartTooltips.EXCLUSIVE)
                .deferred(context -> GTPMConfigHolder.INSTANCE.machines.enableMaintenance ? active : DISABLED)
                .build();
    }

    public static TipSpec cleaning(CleanroomType cleanroom) {
        return TipSpec.builder().include(AUTOMATIC).include(CLEANING)
                .line(TipSlot.FEATURES, TipRole.STAT, Component.literal("  ")
                        .append(Component.translatable(cleanroom.translationKey()).withStyle(ChatFormatting.GREEN)))
                .build();
    }
}
