package com.modularmc.gtpm.common.item.armor;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.item.armor.ArmorComponentItem;
import com.modularmc.gtpm.api.item.armor.ArmorUtils;
import com.modularmc.gtpm.api.item.armor.IArmorLogic;
import com.modularmc.gtpm.api.item.component.*;
import com.modularmc.gtpm.api.item.datacomponents.GTArmor;
import com.modularmc.gtpm.api.misc.forge.FilteredFluidHandlerItemStack;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.utils.GradientUtil;
import com.modularmc.gtpm.utils.input.SyncedKeyMappings;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import it.unimi.dsi.fastutil.ints.IntIntPair;
import it.unimi.dsi.fastutil.objects.AbstractObject2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

@TransKey("metaarmor.hud.fuel_lvl")
@EnUS("Fuel Level: %s")
@ZhCN("燃料存储：%s")
@NullMarked
public class PowerlessJetpack implements IArmorLogic, IJetpack, IItemHUDProvider {

    // Map of FluidIngredient -> burn time
    @TransKey("metaitem.liquid_fuel_jetpack.tooltip")
    @EnUS("Uses Combustion Generator Fuels for Thrust")
    @ZhCN("利用内燃发电机的燃料来提供推进动力")
    public static final AbstractObject2IntMap<SizedFluidIngredient> FUELS = new Object2IntOpenHashMap<>();
    public static final long tankCapacity = 16000L;

    private ArmorUtils.@Nullable ModularHUD HUD;

    @Override
    public void onArmorTick(Level world, Player player, ItemStack stack) {
        GTArmor.Mutable data = stack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY).toMutable();

        boolean jetpackEnabled = data.enabled();
        boolean hoverMode = data.hover();
        byte toggleTimer = data.toggleTimer();

        String messageKey = null;
        if (toggleTimer == 0) {
            if (SyncedKeyMappings.JETPACK_ENABLE.isKeyDown(player)) {
                jetpackEnabled = !jetpackEnabled;
                messageKey = "metaarmor.jetpack.flight." + (jetpackEnabled ? "enable" : "disable");
                data.enabled(jetpackEnabled);
            } else if (SyncedKeyMappings.ARMOR_HOVER.isKeyDown(player)) {
                hoverMode = !hoverMode;
                messageKey = "metaarmor.jetpack.hover." + (hoverMode ? "enable" : "disable");
                data.hover(hoverMode);
            }

            if (messageKey != null) {
                toggleTimer = 5;
                player.sendOverlayMessage(Component.translatable(messageKey));
            }
        }

        if (toggleTimer > 0) toggleTimer--;
        data.toggleTimer(toggleTimer);

        stack.set(GTDataComponents.ARMOR_DATA, data.toImmutable());
        performFlying(player, jetpackEnabled, hoverMode, stack);
    }

    @Override
    public ArmorType getArmorType() {
        return ArmorType.CHESTPLATE;
    }

    @Override
    public int getArmorDisplay(Player player, ItemStack armor, EquipmentSlot slot) {
        return 0;
    }

    @Override
    public void addToolComponents(ArmorComponentItem item) {
        item.attachComponents(new Behaviour(tankCapacity));
    }

    @Override
    public Identifier getArmorTexture(ItemStack stack, EquipmentSlot slot) {
        return GTPM.id("textures/armor/liquid_fuel_jetpack.png");
    }

    @Override
    public void drawHUD(ItemStack item, GuiGraphicsExtractor guiGraphics) {
        if (HUD == null) HUD = new ArmorUtils.ModularHUD();
        var tank = getTank(item);
        if (tank != null) {
            long stored = tank.getAmountAsLong(0);
            if (stored == 0) return;
            String formatted = String.format("%.1f", stored * 100.0 / tank.getCapacityAsLong(0, FluidResource.EMPTY));
            this.HUD.newString(Component.translatable("metaarmor.hud.fuel_lvl", formatted + "%"));
            GTArmor data = item.get(GTDataComponents.ARMOR_DATA);

            if (data != null) {
                Component status = data.enabled() ?
                        Component.translatable("metaarmor.hud.status.enabled") :
                        Component.translatable("metaarmor.hud.status.disabled");
                Component result = Component.translatable("metaarmor.hud.engine_enabled", status);
                this.HUD.newString(result);

                status = data.hover() ?
                        Component.translatable("metaarmor.hud.status.enabled") :
                        Component.translatable("metaarmor.hud.status.disabled");
                result = Component.translatable("metaarmor.hud.hover_mode", status);
                this.HUD.newString(result);
            }
        }
        this.HUD.draw(guiGraphics);
        this.HUD.reset();
    }

    @Override
    public int getEnergyPerUse() {
        return 1;
    }

    private static @Nullable ResourceHandler<FluidResource> getTank(ItemStack stack) {
        return ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM);
    }

    private static @Nullable SizedFluidIngredient findFuel(ResourceHandler<FluidResource> tank) {
        long stored = tank.getAmountAsLong(0);
        if (stored == 0) return null;
        var resource = tank.getResource(0);
        for (var fuel : FUELS.keySet()) {
            if (stored >= fuel.amount() && resource.test(fuel.ingredient())) return fuel;
        }
        return null;
    }

    @Override
    public boolean canUseEnergy(ItemStack stack, int amount) {
        if (stack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY).burnTimer() >= amount) return true;
        var tank = getTank(stack);
        return tank != null && findFuel(tank) != null;
    }

    @Override
    public void drainEnergy(ItemStack stack, int amount) {
        var armor = stack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY);
        int remaining = armor.burnTimer();
        if (remaining < amount) {
            var tank = getTank(stack);
            if (tank == null) return;
            var fuel = findFuel(tank);
            if (fuel == null) return;
            try (var transaction = Transaction.openRoot()) {
                if (tank.extract(0, tank.getResource(0), fuel.amount(), transaction) != fuel.amount()) return;
                transaction.commit();
            }
            remaining += FUELS.getInt(fuel);
        }
        stack.set(GTDataComponents.ARMOR_DATA, armor.setBurnTimer(remaining - amount));
    }

    @Override
    public boolean hasEnergy(ItemStack stack) {
        return canUseEnergy(stack, getEnergyPerUse());
    }

    public static class Behaviour implements IDurabilityBar, IItemComponent, ISubItemHandler, IAddInformation,
                                  IInteractionItem, IComponentCapability {

        public final long maxCapacity;
        private final IntIntPair durabilityBarColors;

        public Behaviour(long internalCapacity) {
            this.maxCapacity = internalCapacity;
            this.durabilityBarColors = GradientUtil.getGradient(0xB7AF08, 10);
        }

        @Override
        public float getDurabilityForDisplay(ItemStack itemStack) {
            var tank = getTank(itemStack);
            return tank == null ? 0.0f : (float) tank.getAmountAsLong(0) / maxCapacity;
        }

        @Nullable
        @Override
        public IntIntPair getDurabilityColorsForDisplay(ItemStack itemStack) {
            return durabilityBarColors;
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
                                    TooltipFlag isAdvanced) {
            GTArmor data = stack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY);

            Component state = data.enabled() ? Component.translatable("metaarmor.hud.status.enabled") :
                    Component.translatable("metaarmor.hud.status.disabled");
            tooltipComponents.add(Component.translatable("metaarmor.hud.engine_enabled", state));

            state = data.hover() ? Component.translatable("metaarmor.hud.status.enabled") :
                    Component.translatable("metaarmor.hud.status.disabled");
            tooltipComponents.add(Component.translatable("metaarmor.hud.hover_mode", state));
        }

        @Override
        public void attachCapabilities(RegisterCapabilitiesEvent event, Item item) {
            event.registerItem(Capabilities.Fluid.ITEM, (stack, access) ->
                    new FilteredFluidHandlerItemStack(access, maxCapacity, true, fluid -> {
                        for (var fuel : FUELS.keySet()) {
                            if (fuel.ingredient().test(fluid)) return true;
                        }
                        return false;
                    }), item);
        }

        @Override
        public void fillItemCategory(Item item, CreativeModeTab category, NonNullList<ItemStack> items) {
            items.add(item.getDefaultInstance());
        }
    }
}
