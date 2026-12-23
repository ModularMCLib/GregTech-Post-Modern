package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.MachineTooltip;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.common.machine.multiblock.part.DualHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.HyperthreadHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.MufflerPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ReservoirHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.SteamHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.SteamItemBusPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.steam.SteamParallelMultiblockMachine;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

/** Reusable descriptions and capacity rows for multiblock parts. */
public final class PartTooltips {

    public static final TipSpec.Template SHARING = REGISTRATE.tipText("part_sharing.shared",
            lang -> lang.source("Multiblock sharing: §aAllowed")
                    .translation(MinecraftLocale.ZH_CN, "多方块结构共享：§a允许"));
    public static final TipSpec SHARED = TipSpec.builder()
            .line(TipSlot.FEATURES, TipRole.STAT, SHARING.component()).build();
    public static final TipSpec EXCLUSIVE = REGISTRATE.tips("part_sharing.exclusive", (tips, text) -> tips
            .line(TipSlot.FEATURES, TipRole.STAT, text.line(lang -> lang.source("Multiblock sharing: §4Forbidden")
                    .translation(MinecraftLocale.ZH_CN, "多方块结构共享：§4禁止"))));

    private static final TipSpec CONTROL_HATCH = REGISTRATE.tips("control_hatch", (tips, text) -> tips
            .line(TipRole.UNSUPPORTED, text.line(lang -> lang.source("Cannot be shared by multiple multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "不可由多个多方块结构共享")))
            .line(TipRole.DETAIL,
                    text.line(lang -> lang.source("A control hatch can only belong to one machine at a time.")
                            .translation(MinecraftLocale.ZH_CN, "一个控制仓只能同时连接一台机器。"))));
    private static final TipSpec.Template THREAD_CAPACITY = REGISTRATE.tipText("hyperthread_hatch.capacity",
            lang -> lang.source("Provides up to %s independent processing threads.")
                    .translation(MinecraftLocale.ZH_CN, "可为机器提供 %s 条独立加工线程。"));
    private static final TipSpec THREAD_PARALLEL = REGISTRATE.tips("hyperthread_hatch", (tips, text) -> tips
            .line(TipRole.DETAIL,
                    text.line(lang -> lang
                            .source("Each thread has the full parallel limit and shares power and supplies.")
                            .translation(MinecraftLocale.ZH_CN, "每条线程都可使用完整并行上限，共用功率与库存。")))
            .include(CONTROL_HATCH));

    private static final TipSpec.Template ITEM_SLOTS = REGISTRATE.tipText("part.item_slots",
            lang -> lang.source("§6Item Slots: §7%s").translation(MinecraftLocale.ZH_CN, "§6物品槽位数量：§7%s"));
    private static final TipSpec.Template FLUID_CAPACITY = REGISTRATE.tipText("part.fluid_capacity",
            lang -> lang.source("§9Fluid Capacity: §7%s mB").translation(MinecraftLocale.ZH_CN, "§9流体容量：§7%s mB"));
    private static final TipSpec.Template MULTIPLE_TANKS = REGISTRATE.tipText("part.multiple_tanks",
            lang -> lang.source("§9Fluid Capacity: §7%s tanks, %s mB each")
                    .translation(MinecraftLocale.ZH_CN, "§9流体容量：§7共%s个流体槽，每个%s mB"));
    private static final TipSpec.Template RECOVERY_CHANCE = REGISTRATE.tipText("muffler_hatch.recovery",
            lang -> lang.source("§bRecovery Chance: §7%s").translation(MinecraftLocale.ZH_CN, "§b回收概率：§7%s"));

    public static final TipSpec ITEM_INPUT = REGISTRATE.tips("item_bus.input", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Item Input for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构输入物品"))));
    public static final TipSpec ITEM_OUTPUT = REGISTRATE.tips("item_bus.output", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Item Output for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构输出物品"))));
    public static final TipSpec FLUID_INPUT = REGISTRATE.tips("fluid_hatch.input", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Fluid Input for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构输入流体"))));
    public static final TipSpec FLUID_OUTPUT = REGISTRATE.tips("fluid_hatch.output", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Fluid Output for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构输出流体"))));
    private static final TipSpec DUAL_INPUT = REGISTRATE.tips("dual_hatch.input", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Item and Fluid Input for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构输入物品和流体"))));
    private static final TipSpec DUAL_OUTPUT = REGISTRATE.tips("dual_hatch.output", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Item and Fluid Output for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构输出物品和流体"))));

    private static final TipSpec STEAM_ONLY = REGISTRATE.tips("steam_part.requirement", (tips, text) -> tips
            .line(TipRole.UNSUPPORTED, text.line(lang -> lang.source("Cannot be used in non-steam multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "无法用于非蒸汽驱动的多方块结构"))));
    public static final TipSpec STEAM_HATCH = REGISTRATE.tips("steam_input_hatch", (tips, text) -> tips
            .include(fluidStorage(1, SteamHatchPartMachine.INITIAL_TANK_CAPACITY))
            .line(TipRole.FEATURE, text.line(lang -> lang.source("§eAccepted fluid: §fSteam")
                    .translation(MinecraftLocale.ZH_CN, "§e接受流体：§f蒸汽")))
            .line(TipSlot.FEATURES, TipRole.STAT, text.line(lang -> lang.source("Conversion rate: %s mB/EU")
                    .translation(MinecraftLocale.ZH_CN, "转换比例：%s mB/EU"),
                    Component
                            .literal(FormattingUtil.formatNumber2Places(SteamParallelMultiblockMachine.CONVERSION_RATE))
                            .withStyle(ChatFormatting.RED)))
            .include(STEAM_ONLY).include(SHARED));
    private static final TipSpec ITEM_PASSTHROUGH = REGISTRATE.tips("item_passthrough_hatch", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Transfers items from one side to the other")
                    .translation(MinecraftLocale.ZH_CN, "将物品从一侧传输到另一侧"))));
    private static final TipSpec FLUID_PASSTHROUGH = REGISTRATE.tips("fluid_passthrough_hatch", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Transfers fluids from one side to the other")
                    .translation(MinecraftLocale.ZH_CN, "将流体从一侧输送到另一侧"))));
    public static final TipSpec RESERVOIR = REGISTRATE.tips("reservoir_hatch", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Automatically refills its water tank")
                    .translation(MinecraftLocale.ZH_CN, "自动补满内部水槽")))
            .include(fluidStorage(1, ReservoirHatchPartMachine.FLUID_AMOUNT))
            .include(SHARED));
    public static final TipSpec COKE_OVEN = REGISTRATE.tips("coke_oven_hatch", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Allows automation access for the Coke Oven")
                    .translation(MinecraftLocale.ZH_CN, "使焦炉能够自动化")))
            .include(EXCLUSIVE));
    public static final TipSpec PUMP = REGISTRATE.tips("pump_hatch", (tips, text) -> tips
            .line(TipRole.SUMMARY, text.line(lang -> lang.source("Primitive Fluid Output for the Water Pump")
                    .translation(MinecraftLocale.ZH_CN, "为原始水泵输出流体")))
            .include(SHARED));
    public static final TipSpec TANK_VALVE = REGISTRATE.tips("tank_valve", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Fills and drains multiblock tanks")
                    .translation(MinecraftLocale.ZH_CN, "用于吞吐多方块储罐中的流体")))
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Automatically outputs when facing down")
                    .translation(MinecraftLocale.ZH_CN, "正面向下时自动输出")))
            .include(EXCLUSIVE));
    private static final TipSpec MUFFLER = REGISTRATE.tips("muffler_hatch", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Recovers waste from machines")
                    .translation(MinecraftLocale.ZH_CN, "从机器中回收废料")))
            .line(TipSlot.REQUIREMENTS, TipRole.WARNING, text.line(lang -> lang.source("DO NOT OBSTRUCT THE OUTPUT!")
                    .translation(MinecraftLocale.ZH_CN, "切 勿 阻 隔 输 出 口！"))));
    public static final TipSpec ROTOR_HOLDER = REGISTRATE.tips("rotor_holder", (tips, text) -> tips
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Rotor Holder for Multiblocks")
                    .translation(MinecraftLocale.ZH_CN, "为多方块结构固定转子，")))
            .line(TipRole.FEATURE, text.line(lang -> lang.source("Holds Rotor in place so it will not fly away")
                    .translation(MinecraftLocale.ZH_CN, "使其不能飞走")))
            .line(TipSlot.FEATURES, TipRole.REQUIREMENT,
                    text.line(lang -> lang.source("Keep the 3×3 area in front clear")
                            .translation(MinecraftLocale.ZH_CN, "正面 3×3 区域必须保持通畅")))
            .include(EXCLUSIVE));

    private PartTooltips() {}

    public static TipSpec itemBus(int tier, IO io) {
        return TipSpec.builder().include(io == IO.OUT ? ITEM_OUTPUT : ITEM_INPUT)
                .include(itemStorage(ItemBusPartMachine.itemSlots(tier)))
                .include(SHARED).build();
    }

    public static TipSpec steamBus(IO io) {
        return TipSpec.builder().include(io == IO.OUT ? ITEM_OUTPUT : ITEM_INPUT)
                .include(STEAM_ONLY).include(itemStorage(ItemBusPartMachine.itemSlots(SteamItemBusPartMachine.TIER)))
                .include(SHARED).build();
    }

    public static TipSpec fluidHatch(TipSpec description, int tier, int initialCapacity, int tanks) {
        return TipSpec.builder().include(description)
                .include(fluidStorage(tanks, FluidHatchPartMachine.getTankCapacity(initialCapacity, tier)))
                .include(SHARED).build();
    }

    public static TipSpec itemPassthrough(int tier) {
        return TipSpec.builder().include(ITEM_PASSTHROUGH)
                .include(itemStorage(ItemBusPartMachine.itemSlots(tier)))
                .include(SHARED).build();
    }

    public static TipSpec fluidPassthrough(int tier) {
        return fluidHatch(FLUID_PASSTHROUGH, tier, FluidHatchPartMachine.INITIAL_TANK_CAPACITY_1X, 1);
    }

    public static TipSpec dualHatch(int tier, IO io) {
        int itemSlots = DualHatchPartMachine.itemSlots(tier);
        int tanks = DualHatchPartMachine.tankSlotsForInventory(itemSlots);
        return TipSpec.builder().include(io == IO.OUT ? DUAL_OUTPUT : DUAL_INPUT)
                .include(itemStorage(itemSlots))
                .include(fluidStorage(tanks,
                        DualHatchPartMachine.getTankCapacity(DualHatchPartMachine.INITIAL_TANK_CAPACITY, tier)))
                .include(SHARED).build();
    }

    public static TipSpec hyperthreadHatch(int tier) {
        return TipSpec.builder()
                .line(TipSlot.STATS, TipRole.BONUS,
                        THREAD_CAPACITY.component(HyperthreadHatchPartMachine.threadCapacity(tier)))
                .include(THREAD_PARALLEL).build();
    }

    public static TipSpec parallelHatch(long capacity) {
        return TipSpec.builder()
                .line(TipRole.STAT, MachineTooltip.maxParallel(TipSpec.count(capacity)))
                .include(CONTROL_HATCH).build();
    }

    public static TipSpec muffler(int tier) {
        return TipSpec.builder().include(MUFFLER)
                .line(TipSlot.FEATURES, TipRole.STAT,
                        RECOVERY_CHANCE.component(MufflerPartMachine.recoveryPercent(tier) + "%"))
                .include(SHARED).build();
    }

    public static TipSpec itemStorage(int slots) {
        return TipSpec.builder().line(TipSlot.FEATURES, TipRole.STAT, ITEM_SLOTS.component(slots)).build();
    }

    public static TipSpec fluidStorage(int tanks, long capacityPerTank) {
        String capacity = NumberUtils.formatGrouped(capacityPerTank);
        return TipSpec.builder()
                .line(TipSlot.FEATURES, TipRole.STAT,
                        tanks == 1 ? FLUID_CAPACITY.component(capacity) : MULTIPLE_TANKS.component(tanks, capacity))
                .build();
    }
}
