package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.integration.ae2.machine.MEHatchPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEInputBusPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;

import com.modularmc.registrate.localization.MinecraftLocale;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class AEPartTooltips {

    private static final TipSpec SHARED = TipSpec.builder()
            .line(TipRole.SUPPORTED, PartTooltips.SHARING.component()).build();
    private static final TipSpec COPY_SETTINGS = REGISTRATE.tips("me_part.copy_settings", (tips, text) -> tips
            .line(TipRole.RIGHT_CLICK,
                    text.line(lang -> lang.source(
                            "Sneak-right-click with a Data Stick to copy settings, or right-click to apply them")
                            .translation(MinecraftLocale.ZH_CN, "手持闪存潜行右键复制设置，直接右键应用设置"))));
    private static final TipSpec OUTPUT_BUFFER = REGISTRATE.tips("me_part.output_buffer", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Buffers output until the ME network can accept it")
                    .translation(MinecraftLocale.ZH_CN, "缓存产物，直到 ME 网络可以接收"))));

    public static final TipSpec ITEM_INPUT = REGISTRATE.tips("me_input_bus", (tips, text) -> tips
            .include(PartTooltips.ITEM_INPUT)
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Automatically fetches items from the ME network")
                    .translation(MinecraftLocale.ZH_CN, "自动从 ME 网络获取物品")))
            .include(COPY_SETTINGS).include(SHARED));
    public static final TipSpec ITEM_OUTPUT = REGISTRATE.tips("me_output_bus", (tips, text) -> tips
            .include(PartTooltips.ITEM_OUTPUT)
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Stores items directly in the ME network")
                    .translation(MinecraftLocale.ZH_CN, "将物品直接存入 ME 网络")))
            .include(OUTPUT_BUFFER).include(SHARED));
    public static final TipSpec FLUID_INPUT = REGISTRATE.tips("me_input_hatch", (tips, text) -> tips
            .include(PartTooltips.FLUID_INPUT)
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Automatically fetches fluids from the ME network")
                    .translation(MinecraftLocale.ZH_CN, "自动从 ME 网络获取流体")))
            .include(COPY_SETTINGS).include(SHARED));
    public static final TipSpec FLUID_OUTPUT = REGISTRATE.tips("me_output_hatch", (tips, text) -> tips
            .include(PartTooltips.FLUID_OUTPUT)
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Stores fluids directly in the ME network")
                    .translation(MinecraftLocale.ZH_CN, "将流体直接存入 ME 网络")))
            .include(OUTPUT_BUFFER).include(SHARED));

    private static final TipSpec.Template STOCKING_SLOTS = REGISTRATE.tipText("me_part.stocking_slots",
            lang -> lang.source("Stocking Slots: %s").translation(MinecraftLocale.ZH_CN, "库存配置槽：%s"));

    public static final TipSpec STOCKING_ITEMS = REGISTRATE.tips("me_stocking_input_bus", (tips, text) -> tips
            .include(PartTooltips.ITEM_INPUT)
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Uses items directly from ME storage")
                    .translation(MinecraftLocale.ZH_CN, "直接使用 ME 网络储存的物品")))
            .line(TipRole.FEATURE, STOCKING_SLOTS.component(MEInputBusPartMachine.CONFIG_SIZE))
            .line(TipRole.FEATURE,
                    text.line(lang -> lang.source("Auto-pull selects matching items with the largest ME stocks")
                            .translation(MinecraftLocale.ZH_CN, "自动拉取优先配置 ME 网络中库存最多且符合筛选条件的物品")))
            .include(COPY_SETTINGS).include(SHARED));
    public static final TipSpec STOCKING_FLUIDS = REGISTRATE.tips("me_stocking_input_hatch", (tips, text) -> tips
            .include(PartTooltips.FLUID_INPUT)
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Uses fluids directly from ME storage")
                    .translation(MinecraftLocale.ZH_CN, "直接使用 ME 网络储存的流体")))
            .line(TipRole.FEATURE, STOCKING_SLOTS.component(MEHatchPartMachine.CONFIG_SIZE))
            .line(TipRole.FEATURE,
                    text.line(lang -> lang.source("Auto-pull selects matching fluids with the largest ME stocks")
                            .translation(MinecraftLocale.ZH_CN, "自动拉取优先配置 ME 网络中库存最多且符合筛选条件的流体")))
            .include(COPY_SETTINGS).include(SHARED));

    private static final TipSpec LINK_PROXY = REGISTRATE.tips("me_pattern_buffer.link", (tips, text) -> tips
            .line(TipRole.RIGHT_CLICK, text.line(lang -> lang
                    .source("§fSneak-right-click the §6ME Pattern Buffer§f with a Data Stick, then right-click the §6ME Pattern Buffer Proxy§f to link them.")
                    .translation(MinecraftLocale.ZH_CN, "§f手持闪存潜行右键§6ME 样板总成§f，然后右键§6ME 样板总成镜像§f绑定。"))));
    public static final TipSpec PATTERN_BUFFER = REGISTRATE.tips("me_pattern_buffer", (tips, text) -> tips
            .line(TipRole.STAT, text.line(lang -> lang.source("§6Pattern capacity: %s")
                    .translation(MinecraftLocale.ZH_CN, "§6样板容量：%s"),
                    TipSpec.count(MEPatternBufferPartMachine.MAX_PATTERN_COUNT)))
            .line(TipRole.HEADING, text.line(lang -> lang.source("Pattern Supply")
                    .translation(MinecraftLocale.ZH_CN, "提供样板")))
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Stores AE2 crafting patterns for multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构存放 AE2 样板")))
            .line(TipRole.FEATURE,
                    text.line(lang -> lang.source("Patterns can use ingredients from the shared inventory")
                            .translation(MinecraftLocale.ZH_CN, "样板可以使用共享库存中的材料")))
            .include(SHARED).include(LINK_PROXY));
    public static final TipSpec PATTERN_BUFFER_PROXY = REGISTRATE.tips("me_pattern_buffer_proxy", (tips, text) -> tips
            .line(TipRole.FEATURE,
                    text.line(lang -> lang.source("§fConnects a single §6ME Pattern Buffer§f to multiple machines.")
                            .translation(MinecraftLocale.ZH_CN, "§f可以将一个§6ME 样板总成§f连接到多台机器。")))
            .line(TipRole.FEATURE,
                    text.line(lang -> lang
                            .source("§fAll connected proxies share the patterns in the §6original buffer§f.")
                            .translation(MinecraftLocale.ZH_CN, "§f所有已绑定的总成镜像共用§6原始总成§f中的样板。")))
            .line(TipSlot.FEATURES, TipRole.LORE, text.line(lang -> lang.source("§fLet the factory grow!")
                    .translation(MinecraftLocale.ZH_CN, "§f让工厂蓬勃发展！")))
            .include(SHARED).include(LINK_PROXY));

    private AEPartTooltips() {}
}
