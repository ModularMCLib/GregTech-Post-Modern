package com.modularmc.gtpm.common.item.armor;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IElectricItem;
import com.modularmc.gtpm.api.item.armor.ArmorComponentItem;
import com.modularmc.gtpm.api.item.armor.ArmorUtils;
import com.modularmc.gtpm.api.item.datacomponents.GTArmor;
import com.modularmc.gtpm.client.HudGuiOverlay;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.core.IFireImmuneEntity;
import com.modularmc.gtpm.utils.input.SyncedKeyMappings;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@TransKey("metaarmor.qts.share.error")
@EnUS("QuarkTech™ Suite: §cNot enough power for charging!")
@ZhCN("夸克高科™套装：§c能量不足，无法供能！")
public class AdvancedQuarkTechSuite extends QuarkTechSuite implements IJetpack {

    public AdvancedQuarkTechSuite(int energyPerUse, long capacity, int tier) {
        super(ArmorType.CHESTPLATE, energyPerUse, capacity, tier);
    }

    @Override
    public void onArmorTick(Level level, Player player, ItemStack stack) {
        IElectricItem cont = GTCapabilityHelper.getElectricItem(stack);
        if (cont == null) {
            return;
        }

        GTArmor.Mutable data = stack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY).toMutable();
        boolean hoverMode = data.hover();
        byte toggleTimer = data.toggleTimer();
        boolean canShare = data.canShare();
        boolean jetpackEnabled = data.enabled();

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
            } else if (SyncedKeyMappings.ARMOR_CHARGING.isKeyDown(player)) {
                canShare = !canShare;
                if (canShare && cont.getCharge() == 0) { // Only allow for charging to be enabled if charge is nonzero
                    messageKey = "metaarmor.qts.share.error";
                    canShare = false;
                } else {
                    messageKey = "metaarmor.qts.share." + (canShare ? "enable" : "disable");
                }
                data.canShare(canShare);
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

        if (type == ArmorType.CHESTPLATE && !player.fireImmune()) {
            ((IFireImmuneEntity) player).gtceu$setFireImmune(true);
            if (player.isOnFire()) player.extinguishFire();
        }

        if (canShare) ArmorUtils.chargeInventory(player, stack, cont);
    }

    @Override
    public void addInfo(ItemStack itemStack, List<Component> lines) {
        super.addInfo(itemStack, lines);
        GTArmor data = itemStack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY);

        Component state = data.enabled() ? Component.translatable("metaarmor.hud.status.enabled") :
                Component.translatable("metaarmor.hud.status.disabled");
        lines.add(Component.translatable("metaarmor.hud.engine_enabled", state));

        state = data.canShare() ? Component.translatable("metaarmor.hud.status.enabled") :
                Component.translatable("metaarmor.hud.status.disabled");
        lines.add(Component.translatable("metaarmor.energy_share.tooltip", state));
        lines.add(Component.translatable("metaarmor.energy_share.tooltip.guide"));

        state = data.hover() ? Component.translatable("metaarmor.hud.status.enabled") :
                Component.translatable("metaarmor.hud.status.disabled");
        lines.add(Component.translatable("metaarmor.hud.hover_mode", state));
    }

    @Override
    public InteractionResult onRightClick(Level world, Player player, InteractionHand hand) {
        ItemStack armor = player.getItemInHand(hand);
        if (armor.getItem() instanceof ArmorComponentItem && player.isShiftKeyDown()) {
            GTArmor data = armor.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY);
            boolean canShare = data.canShare();
            IElectricItem cont = GTCapabilityHelper.getElectricItem(armor);
            if (cont == null) {
                return InteractionResult.FAIL;
            }

            canShare = !canShare;
            if (!world.isClientSide()) {
                if (canShare && cont.getCharge() == 0) {
                    player.sendSystemMessage(Component.translatable("metaarmor.energy_share.error"));
                } else if (canShare) {
                    player.sendSystemMessage(Component.translatable("metaarmor.energy_share.enable"));
                } else {
                    player.sendSystemMessage(Component.translatable("metaarmor.energy_share.disable"));
                }
            }

            canShare = canShare && (cont.getCharge() != 0);
            final boolean finalCanShare = canShare;
            armor.update(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY,
                    data1 -> data1.setCanShare(finalCanShare));
            return InteractionResult.SUCCESS;
        } else {
            return super.onRightClick(world, player, hand);
        }
    }

    @Override
    public void drawHUD(ItemStack item, GuiGraphicsExtractor guiGraphics) {
        addCapacityHUD(item, this.HUD);
        IElectricItem cont = GTCapabilityHelper.getElectricItem(item);
        if (cont == null) return;
        if (!cont.canUse(energyPerUse)) return;
        GTArmor data = item.get(GTDataComponents.ARMOR_DATA);
        if (data != null) {
            Component status = data.enabled() ?
                    Component.translatable("metaarmor.hud.status.enabled") :
                    Component.translatable("metaarmor.hud.status.disabled");
            Component result = Component.translatable("metaarmor.hud.engine_enabled", status);
            this.HUD.newString(result);

            status = data.canShare() ?
                    Component.translatable("metaarmor.hud.status.enabled") :
                    Component.translatable("metaarmor.hud.status.disabled");
            this.HUD.newString(Component.translatable(HudGuiOverlay.SUPPLY_MODE_KEY, status));

            status = data.hover() ?
                    Component.translatable("metaarmor.hud.status.enabled") :
                    Component.translatable("metaarmor.hud.status.disabled");
            this.HUD.newString(Component.translatable("metaarmor.hud.hover_mode", status));
        }
        this.HUD.draw(guiGraphics);
        this.HUD.reset();
    }

    /*
     * @Override
     * public ArmorProperties getProperties(EntityLivingBase player, @NotNull ItemStack armor, DamageSource source,
     * double damage, EntityEquipmentSlot equipmentSlot) {
     * int damageLimit = Integer.MAX_VALUE;
     * IElectricItem item = armor.getCapability(GregtechCapabilities.CAPABILITY_ELECTRIC_ITEM, null);
     * if (item == null) {
     * return new ArmorProperties(0, 0, damageLimit);
     * }
     * if (energyPerUse > 0) {
     * damageLimit = (int) Math.min(damageLimit, 25.0D * item.getCharge() / (energyPerUse * 250.0D));
     * }
     * return new ArmorProperties(8, getDamageAbsorption() * getAbsorption(armor), damageLimit);
     * }
     *
     * @Override
     * public boolean handleUnblockableDamage(EntityLivingBase entity, @NotNull ItemStack armor, DamageSource source,
     * double damage, EntityEquipmentSlot equipmentSlot) {
     * return source != DamageSource.FALL && source != DamageSource.DROWN && source != DamageSource.STARVE;
     * }
     */

    @Override
    public Identifier getArmorTexture(ItemStack stack, EquipmentSlot slot) {
        return GTPM.id("textures/armor/advanced_quark_tech_suite_1.png");
    }

    @Override
    public double getDamageAbsorption() {
        return 1.5D;
    }

    @Override
    public boolean canUseEnergy(@NotNull ItemStack stack, int amount) {
        IElectricItem container = getIElectricItem(stack);
        if (container == null)
            return false;
        return container.canUse(amount);
    }

    @Override
    public void drainEnergy(@NotNull ItemStack stack, int amount) {
        IElectricItem container = getIElectricItem(stack);
        if (container == null)
            return;
        container.discharge(amount, tier, true, false, false);
    }

    @Override
    public boolean hasEnergy(@NotNull ItemStack stack) {
        IElectricItem container = getIElectricItem(stack);
        if (container == null)
            return false;
        return container.getCharge() > 0;
    }

    @Nullable
    private static IElectricItem getIElectricItem(@NotNull ItemStack stack) {
        return GTCapabilityHelper.getElectricItem(stack);
    }

    @Override
    public double getSprintEnergyModifier() {
        return 6.0D;
    }

    @Override
    public double getSprintSpeedModifier() {
        return 2.4D;
    }

    @Override
    public double getVerticalHoverSpeed() {
        return 0.45D;
    }

    @Override
    public double getVerticalHoverSlowSpeed() {
        return 0.0D;
    }

    @Override
    public double getVerticalAcceleration() {
        return 0.15D;
    }

    @Override
    public double getVerticalSpeed() {
        return 0.9D;
    }

    @Override
    public double getSidewaysSpeed() {
        return 0.21D;
    }

    @Override
    public @Nullable ParticleOptions getParticle() {
        return null;
    }

    @Override
    public float getFallDamageReduction() {
        return 8f;
    }
}
