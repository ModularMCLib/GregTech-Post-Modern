package com.modularmc.gtpm.api.item.component;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.GTCapability;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IElectricItem;
import com.modularmc.gtpm.api.capability.compat.FeCompat;
import com.modularmc.gtpm.api.item.capability.ElectricItem;
import com.modularmc.gtpm.api.tooltip.TipLine;
import com.modularmc.gtpm.api.tooltip.TipMeter;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.client.renderer.item.ToolChargeBarRenderer;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.FormattingUtil;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;

import org.jspecify.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;

@TransPrefix(valuePrefix = "metaitem")
@VariantEnUS(id = "electric.discharge_mode.disabled", value = "§eDischarge Mode Disabled")
@VariantZhCN(id = "electric.discharge_mode.disabled", value = "§e释能模式已禁用")
@VariantEnUS(id = "electric.discharge_mode.enabled", value = "§eDischarge Mode Enabled")
@VariantZhCN(id = "electric.discharge_mode.enabled", value = "§e释能模式已启用")
@VariantEnUS(id = "generic.electric_item.stored", value = "%d/%d EU (%s)")
@VariantZhCN(id = "generic.electric_item.stored", value = "%d/%d EU（%s）")
@VariantEnUS(id = "electric.discharge_mode.tooltip", value = "Use while sneaking to toggle discharge mode")
@VariantZhCN(id = "electric.discharge_mode.tooltip", value = "潜行右击以开关释能模式")
@VariantEnUS(id = "generic.electric_item.tooltip", value = "%s/%s EU - Tier %s")
@VariantZhCN(id = "generic.electric_item.tooltip", value = "%s/%s EU - %s电压")
public class ElectricStats implements IInteractionItem, ISubItemHandler, IAddInformation, IItemLifeCycle,
                           IComponentCapability, IItemDecoratorComponent {

    public static final ElectricStats EMPTY = ElectricStats.create(0, 0, false, false);

    public final long maxCharge;
    public final int tier;

    public final boolean chargeable;
    public final boolean dischargeable;

    protected ElectricStats(long maxCharge, int tier, boolean chargeable, boolean dischargeable) {
        this.maxCharge = maxCharge;
        this.tier = tier;
        this.chargeable = chargeable;
        this.dischargeable = dischargeable;
    }

    public static ElectricStats create(long maxCharge, int tier, boolean chargeable, boolean dischargeable) {
        return new ElectricStats(maxCharge, tier, chargeable, dischargeable);
    }

    @Override
    public void attachCapabilities(RegisterCapabilitiesEvent event, Item item) {
        event.registerItem(GTCapability.CAPABILITY_ELECTRIC_ITEM, (stack, unused) -> createItem(stack), item);
    }

    public IElectricItem createItem(ItemStack stack) {
        return new ElectricItem(stack, maxCharge, tier, chargeable, dischargeable);
    }

    /** Selects the charge texture from empty (0) through full (7), including max-tier batteries. */
    public static int getChargeLevel(ItemStack stack) {
        var item = GTCapabilityHelper.getElectricItem(stack);
        if (item == null) return 0;
        long charge = item.getCharge();
        if (charge == 0) return 0;
        long capacity = item.getMaxCharge();
        // Split the threshold ceil(level * capacity / 7) before multiplying to avoid long overflow.
        long step = capacity / 7;
        long remainder = capacity % 7;
        for (int level = 7; level > 0; level--) {
            if (charge >= level * step + Math.ceilDiv(level * remainder, 7)) return level;
        }
        return 0;
    }

    @Override
    public InteractionResult use(ItemStack item, Level level, Player player,
                                                  InteractionHand usedHand) {
        var electricItem = GTCapabilityHelper.getElectricItem(item);
        if (electricItem != null && electricItem.canProvideChargeExternally() && player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                boolean isInDischargeMode = isInDischargeMode(item);
                String locale = "metaitem.electric.discharge_mode." + (isInDischargeMode ? "disabled" : "enabled");
                player.sendOverlayMessage(Component.translatable(locale));
                setInDischargeMode(item, !isInDischargeMode);
            }
            return InteractionResult.SUCCESS;
        }
        return IInteractionItem.super.use(item, level, player, usedHand);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        var electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (!level.isClientSide() && entity instanceof Player player && electricItem != null &&
                electricItem.canProvideChargeExternally() &&
                isInDischargeMode(stack) && electricItem.getCharge() > 0L) {
            long transferLimit = electricItem.getTransferLimit();

            if (GTPM.MODS.CURIOS.isLoaded()) {
                var inventory = CuriosApi.getCuriosInventory(player);
                if (inventory.isPresent()) {
                    var curios = inventory.get();
                    for (var equipped : curios.findCurios(stackInSlot -> !stackInSlot.isEmpty())) {
                        if (transferLimit == 0) break;
                        var target = equipped.stack().copy();
                        long charged = chargeItemStack(transferLimit, electricItem, target);
                        if (charged > 0) {
                            var location = equipped.slotContext();
                            curios.setEquippedCurio(location.identifier(), location.index(), target);
                            transferLimit -= charged;
                        }
                    }
                }
            }

            var inventoryPlayer = player.getInventory();
            for (int i = 0; i < inventoryPlayer.getContainerSize(); i++) {
                var itemInSlot = inventoryPlayer.getItem(i);
                long chargedAmount = chargeItemStack(transferLimit, electricItem, itemInSlot);
                if (chargedAmount > 0L) {
                    transferLimit -= chargedAmount;
                }
                if (transferLimit == 0L) break;
            }
        }
    }

    private static long chargeItemStack(long maxDischargeAmount, IElectricItem source, ItemStack target) {
        var slotElectricItem = GTCapabilityHelper.getElectricItem(target);
        if (slotElectricItem != null && !slotElectricItem.canProvideChargeExternally()) {
            return chargeElectricItem(maxDischargeAmount, source, slotElectricItem);
        } else if (GTPMConfigHolder.INSTANCE.compat.energy.nativeEUToFE) {
            var feEnergyItem = GTCapabilityHelper.getForgeEnergyItem(target);
            if (feEnergyItem != null && !EnergyHandlerUtil.isFull(feEnergyItem)) {
                return chargeForgeEnergyItem(maxDischargeAmount, source, feEnergyItem);
            }
        }
        return 0;
    }

    private static long chargeElectricItem(long maxDischargeAmount, IElectricItem source,
                                           IElectricItem target) {
        long maxDischarged = source.discharge(maxDischargeAmount, source.getTier(), false, false, true);
        long maxReceived = target.charge(maxDischarged, source.getTier(), false, true);
        if (maxReceived > 0L) {
            long resultDischarged = source.discharge(maxReceived, source.getTier(), false, true, false);
            target.charge(resultDischarged, source.getTier(), false, false);
            return resultDischarged;
        }
        return 0L;
    }

    private static long chargeForgeEnergyItem(long maxDischargeAmount, IElectricItem source, EnergyHandler target) {
        long maxDischarged = source.discharge(maxDischargeAmount, source.getTier(), false, true, true);
        long received = FeCompat.insertEu(target, maxDischarged, null);
        if (received > 0L) {
            source.discharge(received, source.getTier(), false, true, false);
            return received;
        }
        return 0L;
    }

    private static void setInDischargeMode(ItemStack itemStack, boolean isDischargeMode) {
        GTCapabilityHelper.getElectricItem(itemStack).setDischargeMode(isDischargeMode);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem == null) return;
        addCurrentChargeTooltip(tooltipComponents, electricItem.getCharge(), electricItem.getMaxCharge(),
                electricItem.getTier(), electricItem.canProvideChargeExternally());
        if (electricItem.canProvideChargeExternally()) {
            tooltipComponents.add(new TipLine(Component.translatable("metaitem.electric.discharge_mode.tooltip"),
                    TipRole.RIGHT_CLICK));
        }
    }

    public static void addCurrentChargeTooltip(List<Component> tooltip, long currentCharge, long maxCharge, int tier,
                                               boolean showTimeRemaining) {
        double percentage = maxCharge > 0 ? (double) currentCharge / maxCharge : 0;
        boolean exact = GTUtil.isShiftDown();
        String current = exact ? NumberUtils.formatGrouped(currentCharge) :
                FormattingUtil.formatNumberReadable(currentCharge);
        String max = exact ? NumberUtils.formatGrouped(maxCharge) :
                FormattingUtil.formatNumberReadable(maxCharge);

        ChatFormatting color = ChatFormatting.RED;
        if (percentage > 0.5) {
            color = ChatFormatting.GREEN;
        } else if (percentage > 0.3) {
            color = ChatFormatting.YELLOW;
        }

        MutableComponent chargeDetails;
        if (showTimeRemaining) {
            long currentSeconds = Math.max(0, currentCharge) / GTValues.V[tier] / 20;
            long maxSeconds = maxCharge / GTValues.V[tier] / 20;
            long currentChargeTime;
            long maxChargeTime;
            Component unit;
            if (currentSeconds <= 60) {
                maxChargeTime = maxSeconds;
                currentChargeTime = currentSeconds;
                unit = Component.translatable("item.gtpm.battery.charge_unit.second");
            } else if (currentSeconds / 60 <= 60) {
                maxChargeTime = maxSeconds / 60;
                currentChargeTime = currentSeconds / 60;
                unit = Component.translatable("item.gtpm.battery.charge_unit.minute");
            } else {
                maxChargeTime = maxSeconds / 3600;
                currentChargeTime = currentSeconds / 3600;
                unit = Component.translatable("item.gtpm.battery.charge_unit.hour");
            }
            chargeDetails = Component.translatable("item.gtpm.battery.charge_detailed",
                    current, max, GTValues.VNF[tier],
                    NumberUtils.formatGrouped(currentChargeTime), NumberUtils.formatGrouped(maxChargeTime),
                    unit);
        } else {
            chargeDetails = Component.translatable("metaitem.generic.electric_item.tooltip",
                    current, max, GTValues.VNF[tier]);
        }
        tooltip.add(new TipLine(chargeDetails.withStyle(color), TipRole.STAT,
                TipMeter.of(currentCharge, maxCharge, TipMeter.ENERGY_START, TipMeter.ENERGY_END)));
    }

    private static boolean isInDischargeMode(ItemStack itemStack) {
        var electric = GTCapabilityHelper.getElectricItem(itemStack);
        if (electric == null) {
            return false;
        }
        return electric.isDischargeMode();
    }

    @Override
    public void fillItemCategory(Item item, CreativeModeTab category, NonNullList<ItemStack> items) {
        items.add(new ItemStack(item));
        var stack = new ItemStack(item);
        var electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem != null) {
            electricItem.charge(electricItem.getMaxCharge(), electricItem.getTier(), true, false);
            items.add(stack);
        }
    }

    public static ElectricStats createElectricItem(long maxCharge, int tier) {
        return new ElectricStats(maxCharge, tier, true, false);
    }

    public static ElectricStats createRechargeableBattery(long maxCharge, int tier) {
        return new ElectricStats(maxCharge, tier, true, true);
    }

    public static ElectricStats createBattery(long maxCharge, int tier, boolean rechargeable) {
        return new ElectricStats(maxCharge, tier, rechargeable, true);
    }

    @Override
    public boolean render(GuiGraphicsExtractor guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        var electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem != null) {
            return ToolChargeBarRenderer.renderElectricBar(guiGraphics, electricItem.getCharge(),
                    electricItem.getMaxCharge(), xOffset, yOffset, stack.isBarVisible());
        }
        return false;
    }

    @TransPrefix(valuePrefix = "item.gtpm.battery")
    @VariantEnUS(id = "charge_detailed", value = "%s/%s EU§7 - Tier %s §7(%s/%s %s remaining§7)")
    @VariantZhCN(id = "charge_detailed", value = "%s/%sEU-%s级§7（剩余供能时长：%s/%s%s§7）")
    @VariantEnUS(id = "charge_time", value = "§aHolds %s %s of Power (%s)")
    @VariantZhCN(id = "charge_time", value = "§a最大供能时长：%s%s（%s）")
    @VariantEnUS(id = "charge_unit.second", value = "seconds")
    @VariantZhCN(id = "charge_unit.second", value = "秒")
    @VariantEnUS(id = "charge_unit.minute", value = "minutes")
    @VariantZhCN(id = "charge_unit.minute", value = "分")
    @VariantEnUS(id = "charge_unit.hour", value = "hours")
    @VariantZhCN(id = "charge_unit.hour", value = "时")
    private static final class BatteryTranslations {}
}
