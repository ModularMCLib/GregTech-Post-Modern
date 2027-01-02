package com.modularmc.gtpm.client;

import com.modularmc.gtpm.api.item.ComponentItem;
import com.modularmc.gtpm.api.item.armor.ArmorComponentItem;
import com.modularmc.gtpm.api.item.component.IItemComponent;
import com.modularmc.gtpm.api.item.component.IItemHUDProvider;
import com.modularmc.gtpm.client.renderer.MultiblockInWorldRenderer;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.gui.GuiLayer;

import lombok.NoArgsConstructor;
import org.jetbrains.annotations.NotNull;

@NoArgsConstructor
@VariantEnUS(id = "metaarmor.hud.engine_enabled", value = "Engine Enabled: %s")
@VariantZhCN(id = "metaarmor.hud.engine_enabled", value = "引擎已启用：%s")
@VariantEnUS(id = "metaarmor.hud.gravi_engine", value = "GraviEngine: %s")
@VariantZhCN(id = "metaarmor.hud.gravi_engine", value = "重力引擎：%s")
@VariantEnUS(id = "metaarmor.hud.hover_mode", value = "Hover Mode: %s")
@VariantZhCN(id = "metaarmor.hud.hover_mode", value = "悬浮模式：%s")
@VariantEnUS(id = "metaarmor.hud.status.disabled", value = "§cOFF")
@VariantZhCN(id = "metaarmor.hud.status.disabled", value = "§c关")
@VariantEnUS(id = "metaarmor.hud.status.enabled", value = "§aON")
@VariantZhCN(id = "metaarmor.hud.status.enabled", value = "§a开")
public class HudGuiOverlay implements GuiLayer {

    @EnUS("Supply Mode: %s")
    @ZhCN("供能模式：%s")
    public static final String SUPPLY_MODE_KEY = "mataarmor.hud.supply_mode";

    @Override
    public void render(GuiGraphicsExtractor guiGraphics, DeltaTracker tracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isWindowActive() && mc.level != null &&
                !mc.gui.getDebugOverlay().showDebugScreen() &&
                !mc.options.hideGui) {
            renderHUDMetaArmor(mc.player.getItemBySlot(EquipmentSlot.HEAD), guiGraphics);
            renderHUDMetaArmor(mc.player.getItemBySlot(EquipmentSlot.CHEST), guiGraphics);
            renderHUDMetaArmor(mc.player.getItemBySlot(EquipmentSlot.LEGS), guiGraphics);
            renderHUDMetaArmor(mc.player.getItemBySlot(EquipmentSlot.FEET), guiGraphics);
            renderHUDMetaItem(mc.player.getItemInHand(InteractionHand.MAIN_HAND), guiGraphics);
            renderHUDMetaItem(mc.player.getItemInHand(InteractionHand.OFF_HAND), guiGraphics);
            MultiblockInWorldRenderer.renderPlacementHud(guiGraphics);
        }
    }

    private static void renderHUDMetaArmor(@NotNull ItemStack stack, GuiGraphicsExtractor guiGraphics) {
        if (stack.getItem() instanceof ArmorComponentItem valueItem) {
            if (valueItem.getArmorLogic() instanceof IItemHUDProvider provider) {
                IItemHUDProvider.tryDrawHud(provider, stack, guiGraphics);
            }
        }
    }

    private static void renderHUDMetaItem(@NotNull ItemStack stack, GuiGraphicsExtractor guiGraphics) {
        if (stack.getItem() instanceof ComponentItem valueItem) {
            for (IItemComponent behaviour : valueItem.getComponents()) {
                if (behaviour instanceof IItemHUDProvider provider) {
                    IItemHUDProvider.tryDrawHud(provider, stack, guiGraphics);
                }
            }
        }
    }
}
