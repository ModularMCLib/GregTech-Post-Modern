package com.modularmc.gtpm.common.data.machines.tooltip;

import com.modularmc.gtpm.api.tooltip.TipLine;
import com.modularmc.gtpm.api.tooltip.TipMeter;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.machine.storage.DrumMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumChestMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

public final class StorageTooltips {

    private StorageTooltips() {}

    @Trans(source = "§7Compact place to store all your fluids",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7小小身体，大大肚量"))
    private static final String QUANTUM_TANK_TOOLTIP_KEY = "gtpm.machine.quantum_tank.tooltip";

    public static TipSpec tank(long capacity) {
        return TipSpec.builder()
                .line(TipSlot.SUMMARY, TipRole.LORE, Component.translatable(QUANTUM_TANK_TOOLTIP_KEY))
                .line(TipRole.STAT, Component.translatable("gtpm.universal.tooltip.fluid_storage_capacity",
                        NumberUtils.formatGrouped(capacity)))
                .dynamic((context, lines) -> {
                    FluidStack fluid;
                    long amount;
                    if (context.machine() instanceof QuantumTankMachine tank) {
                        fluid = tank.getStored();
                        amount = tank.getStoredAmount();
                    } else if (context.machine() instanceof DrumMachine drum) {
                        fluid = drum.getStored();
                        amount = fluid.getAmount();
                    } else {
                        var content = context.stack().get(GTDataComponents.LARGE_FLUID_CONTENT);
                        if (content == null) {
                            fluid = context.stack()
                                    .getOrDefault(GTDataComponents.FLUID_CONTENT, SimpleFluidContent.EMPTY)
                                    .copy();
                            amount = fluid.getAmount();
                        } else {
                            fluid = content.stored();
                            amount = content.amount();
                        }
                    }
                    if (fluid.isEmpty()) return;
                    if (amount == 0) amount = fluid.getAmount();
                    Component text = Component.translatable("gtpm.universal.tooltip.fluid_stored", fluid.getHoverName(),
                            NumberUtils.formatGrouped(amount));
                    lines.add(new TipLine(text, TipRole.STAT,
                            TipMeter.of(amount, capacity, TipMeter.FLUID_START, TipMeter.FLUID_END)));
                })
                .build();
    }

    @Trans(source = "§7Better than Storage Drawers",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7比储物抽屉好"))
    private static final String QUANTUM_CHEST_TOOLTIP_KEY = "gtpm.machine.quantum_chest.tooltip";

    @Trans(source = "§6Item Capacity: §f%s items",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§6物品容量：§f%s物品"))
    private static final String TOTAL_ITEM_STORAGE_KEY = "gtpm.universal.tooltip.item_storage_total";

    public static TipSpec chest(long capacity) {
        return TipSpec.builder()
                .line(TipSlot.SUMMARY, TipRole.LORE, Component.translatable(QUANTUM_CHEST_TOOLTIP_KEY))
                .dynamic((context, lines) -> {
                    ItemStack item;
                    long amount;
                    if (context.machine() instanceof QuantumChestMachine chest) {
                        item = chest.getStored();
                        amount = chest.getStoredAmount();
                    } else {
                        var storage = context.stack().get(GTDataComponents.LARGE_ITEM_CONTENT);
                        item = storage == null ? ItemStack.EMPTY : storage.stored();
                        amount = storage == null ? 0 : storage.amount();
                    }
                    Component capacityText = Component.translatable(TOTAL_ITEM_STORAGE_KEY,
                            NumberUtils.formatGrouped(capacity));
                    Component meterText = capacityText;
                    if (!item.isEmpty()) {
                        lines.add(new TipLine(capacityText, TipRole.STAT));
                        meterText = Component.translatable("gtpm.universal.tooltip.item_stored", item.getHoverName(),
                                NumberUtils.formatGrouped(amount));
                    }
                    lines.add(new TipLine(meterText, TipRole.STAT,
                            TipMeter.of(amount, capacity, TipMeter.FLUID_START, TipMeter.FLUID_END)));
                })
                .build();
    }
}
