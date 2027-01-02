package com.modularmc.gtpm.api.gui.texture;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelperClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.model.quad.MutableQuad;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

/**
 * Item stack texture that cycles through multiple stacks on client ticks.
 */
public class ItemStackTexture extends TransformTexture {

    public ItemStack[] items;
    private int index;
    private int ticks;
    private int color = -1;
    private long lastTick;

    public ItemStackTexture() {
        this(Items.APPLE);
    }

    public ItemStackTexture(ItemStack... itemStacks) {
        this.items = itemStacks;
    }

    public ItemStackTexture(Item... items) {
        this.items = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            this.items[i] = new ItemStack(items[i]);
        }
    }

    public ItemStackTexture setItems(ItemStack... itemStacks) {
        this.items = itemStacks;
        this.index = 0;
        return this;
    }

    @Override
    public ItemStackTexture setColor(int color) {
        this.color = color;
        return this;
    }

    @Override
    public ItemStackTexture copy() {
        var copy = new ItemStackTexture(items);
        copy.color = color;
        copy.copyTransform(this);
        return copy;
    }

    @Override
    public void updateTick() {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        long tick = Minecraft.getInstance().level.getGameTime();
        if (tick == lastTick) {
            return;
        }
        lastTick = tick;
        if (items.length > 1 && ++ticks % 20 == 0 && ++index == items.length) {
            index = 0;
        }
    }

    @Override
    protected void drawInternal(GUIContext context, float x, float y, float width, float height) {
        if (items.length == 0) {
            return;
        }
        updateTick();
        if (index >= items.length) {
            index = 0;
        }
        ItemStack itemStack = items[index];
        if (itemStack.isEmpty()) {
            return;
        }
        context.pose.pushPose();
        context.pose.translate(x, y);
        context.pose.scale(width / 16f, height / 16f);
        int tint = ARGB.multiply(color, context.getElementColor());
        if (tint == -1) {
            DrawerHelperClient.drawItemStack(context, itemStack, 0, 0, 0);
        } else {
            drawTinted(context, itemStack, tint);
        }
        context.pose.popPose();
    }

    private static void drawTinted(GUIContext context, ItemStack stack, int tint) {
        // Each layer owns its quad list. Recolor copies so other icons using the same baked model stay unchanged.
        var layers = new ObjectArrayList<LayerRenderState>();
        var state = new TrackingItemStackRenderState() {

            @Override
            public LayerRenderState newLayer() {
                var layer = super.newLayer();
                layers.add(layer);
                return layer;
            }
        };
        var client = context.mc;
        client.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, client.level,
                client.player, 0);
        state.appendModelIdentityElement(tint);
        var quad = new MutableQuad();
        for (var layer : layers) {
            layer.prepareQuadList().replaceAll(source -> {
                quad.setFrom(source);
                for (int i = 0; i < 4; i++) {
                    quad.setColor(i, ARGB.multiply(quad.color(i), tint));
                }
                return quad.toBakedQuad();
            });
        }
        context.addItem(new GuiItemRenderState(context.pose.copyPose(), state, 0, 0, context.peekScissor()));
        var font = IClientItemExtensions.of(stack).getFont(stack, IClientItemExtensions.FontContext.ITEM_COUNT);
        context.graphics.itemDecorations(font == null ? client.font : font, stack, 0, 0);
    }
}
