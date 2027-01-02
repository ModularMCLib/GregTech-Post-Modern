package com.modularmc.gtpm.api.item.armor;

import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IElectricItem;
import com.modularmc.gtpm.common.data.GTSoundEntries;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.core.mixins.ServerGamePacketListenerFloatingTickAccessor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import com.google.common.math.LongMath;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIntPair;
import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class ArmorUtils {

    public static final int MIN_NIGHTVISION_CHARGE = 4;
    public static final int NIGHTVISION_DURATION = 20; // 20 seconds
    // Flashing starts at 10 seconds + two second buffer to prevent flicker
    public static final int NIGHT_VISION_RESET = 12;

    // Server thread only. Slot numbers never retain a player or an old inventory after respawn.
    private static final Map<Player, IntList> CHARGING_SLOTS = new WeakHashMap<>();

    /** Charges from the worn chestplate every ten ticks, discovering new targets every five seconds. */
    public static void chargeInventory(Player player, ItemStack chestplate, IElectricItem source) {
        if (player.tickCount % 10 != 0) return;
        var inventory = player.getInventory();
        var slots = CHARGING_SLOTS.get(player);
        if (slots == null || player.tickCount % 100 == 0) {
            slots = new IntArrayList();
            for (int slot = 0; slot <= Inventory.SLOT_OFFHAND; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack == chestplate || stack.isEmpty()) continue;
                var target = GTCapabilityHelper.getElectricItem(stack);
                if (target != null && target.getTier() <= source.getTier() &&
                        target.getMaxCharge() - target.getCharge() >= target.getTransferLimit()) {
                    slots.add(slot);
                }
            }
            CHARGING_SLOTS.put(player, slots);
        }

        var iterator = slots.iterator();
        while (iterator.hasNext()) {
            var stack = inventory.getItem(iterator.nextInt());
            var target = stack == chestplate ? null : GTCapabilityHelper.getElectricItem(stack);
            if (target == null || target.getTier() > source.getTier() || target.getCharge() == target.getMaxCharge()) {
                iterator.remove();
                continue;
            }

            long amount = LongMath.saturatedMultiply(target.getTransferLimit(), 10);
            if (!source.canUse(amount)) continue;
            long charged = target.charge(amount, source.getTier(), true, false);
            if (charged > 0) source.discharge(charged, source.getTier(), true, false, false);
            if (target.getCharge() == target.getMaxCharge()) iterator.remove();
        }
    }

    /**
     * Spawn particle behind player with speedY speed
     */
    public static void spawnParticle(Level world, Player player, @Nullable ParticleOptions type, double speedY) {
        if (type != null) {
            Vec3 forward = player.getForward();
            world.addParticle(type, player.getX() - forward.x, player.getY() + 0.5D, player.getZ() - forward.z, 0.0D,
                    speedY, 0.0D);
        }
    }

    public static void playJetpackSound(Player player) {
        if (player.level().isClientSide()) {
            float cons = (float) player.getDeltaMovement().y + player.moveDist;
            cons = Mth.clamp(cons, 0.6F, 1.0F);

            if (player.getDeltaMovement().y > 0.05F) {
                cons += 0.1F;
            }

            if (player.getDeltaMovement().y < -0.05F) {
                cons -= 0.4F;
            }

            player.playSound(GTSoundEntries.JET_ENGINE.getMainEvent(), 0.3F, cons);
        }
    }

    /**
     * Resets private field, amount of ticks player in the sky
     */
    public static void resetPlayerFloatingTime(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            ((ServerGamePacketListenerFloatingTickAccessor) serverPlayer.connection).setAboveGroundTickCount(0);
        }
    }

    /** Finishes the first food in the player's inventory and writes any use remainder back to its slot. */
    public static boolean eat(Player player) {
        if (!player.getFoodData().needsFood()) return false;
        var inventory = player.getInventory();
        for (int slot = 0; slot <= Inventory.SLOT_OFFHAND; slot++) {
            ItemStack food = inventory.getItem(slot);
            if (!food.has(DataComponents.FOOD) || !food.has(DataComponents.CONSUMABLE)) continue;
            var result = EventHooks.onItemUseFinish(player, food.copy(), player.getUseItemRemainingTicks(),
                    food.finishUsingItem(player.level(), player));
            inventory.setItem(slot, result);
            return true;
        }
        return false;
    }

    /**
     * Modular HUD class for armor
     * now available only string rendering, if will be needed,
     * may be will add some additional functions
     */
    public static class ModularHUD {

        private byte stringAmount = 0;
        private final List<Component> stringList;
        private static final Minecraft mc = Minecraft.getInstance();

        public ModularHUD() {
            this.stringList = new ArrayList<>();
        }

        public void newString(Component string) {
            this.stringAmount++;
            this.stringList.add(string);
        }

        public void draw(GuiGraphicsExtractor poseStack) {
            for (int i = 0; i < stringAmount; i++) {
                IntIntPair coords = this.getStringCoord(i);
                poseStack.text(mc.font, stringList.get(i), coords.firstInt(), coords.secondInt(), 0xFFFFFFFF,
                        false);
            }
        }

        private IntIntPair getStringCoord(int index) {
            int posX;
            int posY;
            int fontHeight = mc.font.lineHeight;
            int windowHeight = mc.getWindow().getGuiScaledHeight();
            int windowWidth = mc.getWindow().getGuiScaledWidth();
            int stringWidth = mc.font.width(stringList.get(index));
            switch (GTPMConfigHolder.INSTANCE.client.armorHud.hudLocation) {
                case 1 -> {
                    posX = 1 + GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetX;
                    posY = 1 + GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetY + (fontHeight * index);
                }
                case 2 -> {
                    posX = windowWidth - (1 + GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetX) - stringWidth;
                    posY = 1 + GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetY + (fontHeight * index);
                }
                case 3 -> {
                    posX = 1 + GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetX;
                    posY = windowHeight - fontHeight * (stringAmount - index) - 1 -
                            GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetY;
                }
                case 4 -> {
                    posX = windowWidth - (1 + GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetX) - stringWidth;
                    posY = windowHeight - fontHeight * (stringAmount - index) - 1 -
                            GTPMConfigHolder.INSTANCE.client.armorHud.hudOffsetY;
                }
                default -> throw new IllegalArgumentException(
                        "Armor Hud config hudLocation is improperly configured. Allowed values: [1,2,3,4]");
            }
            return IntIntPair.of(posX, posY);
        }

        public void reset() {
            this.stringAmount = 0;
            this.stringList.clear();
        }
    }
}
