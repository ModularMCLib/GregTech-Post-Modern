package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.item.datacomponents.LargeItemContent;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.machine.storage.CreativeChestMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumChestMachine;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.mmclutils.client.model.ModelUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.MapCodec;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import static com.modularmc.mmclutils.utils.MatrixUtils.*;

public class QuantumChestItemRender extends DynamicRender<QuantumChestMachine, QuantumChestItemRender>
        implements IMachineRendererModel<QuantumChestMachine> {

    // spotless:off
    public static final MapCodec<QuantumChestItemRender> CODEC = MapCodec.unit(QuantumChestItemRender::new);
    public static final DynamicRenderType<QuantumChestMachine, QuantumChestItemRender> TYPE = new DynamicRenderType<>(QuantumChestItemRender.CODEC);
    // spotless:on

    @Override
    public DynamicRenderType<QuantumChestMachine, QuantumChestItemRender> getType() {
        return TYPE;
    }

    @Override
    public @Nullable ModelSubmission extractItem(ItemStack stack, ItemDisplayContext displayContext) {
        LargeItemContent content = stack.get(GTDataComponents.LARGE_ITEM_CONTENT);
        if (content == null || content.stored().isEmpty()) return null;
        var client = Minecraft.getInstance();
        float ticks = (client.level == null ? 0 : client.level.getGameTime() % 80) +
                client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        return chest(Direction.NORTH, Direction.NORTH, content.stored(), content.amount(),
                stack.is(GTMachines.CREATIVE_ITEM.getItem()), ticks);
    }

    @Override
    public @Nullable ModelSubmission extract(QuantumChestMachine machine, float partialTick) {
        var item = machine.getStored();
        if (item.isEmpty()) item = machine.getLockedItem();
        if (item.isEmpty()) return null;
        return chest(machine.getFrontFacing(), machine.getUpwardsFacing(), item, machine.getStoredAmount(),
                machine instanceof CreativeChestMachine, machine.getLevel().getGameTime() % 80 + partialTick);
    }

    private static ModelSubmission chest(Direction front, Direction up, ItemStack item, long amount,
                                         boolean creative, float ticks) {
        var model = ModelUtils.resolveItem(item, ItemDisplayContext.FIXED, Minecraft.getInstance().level, null,
                Item.getId(item.getItem()) + item.getDamageValue());
        var spin = new Quaternionf().rotateY(ticks * Mth.TWO_PI / 80);
        return storage(front, up, amount, creative, (pose, collector, light, overlay) -> {
            pose.pushPose();
            pose.translate(0.5f, 0.5f, 0.5f);
            if (front.getAxis().isVertical()) pose.mulPose(getRotation(Direction.NORTH, front));
            pose.mulPose(spin);
            pose.scale(0.6f, 0.6f, 0.6f);
            model.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        });
    }

    /** Chests and tanks share a window, rotation about the front axis and a full-bright quantity label. */
    public static ModelSubmission storage(Direction front, Direction up, long amount, boolean creative,
                                          ModelSubmission contents) {
        float angle = upwardFacingAngle(up) + (up.getAxis() == Direction.Axis.X ? Mth.PI : 0);
        var rotation = new Quaternionf().rotationAxis(angle, getDirectionAxis(front));
        String text = creative ? "∞" : amount <= 0 ? "*" : FormattingUtil.formatNumberReadable(amount, false);
        var font = Minecraft.getInstance().font;
        var line = font.getSplitter().stringWidth(text);
        var label = Component.literal(text).getVisualOrderText();
        float y = -font.lineHeight / 2f;
        return (pose, collector, light, overlay) -> {
            pose.pushPose();
            pose.rotateAround(rotation, .5f, .5f, .5f);
            contents.submit(pose, collector, light, overlay);
            pose.translate(front.getStepX() / -16f, front.getStepY() / -16f, front.getStepZ() / -16f);
            RenderUtil.moveToFace(pose, .5f, .5f, .5f, front);
            RenderUtil.rotateToFace(pose, front, Direction.NORTH);
            float scale = (creative ? 3f : 1f) / 64f;
            pose.translate(0, 6f / 64, 0);
            pose.scale(scale, scale, scale);
            collector.submitText(pose, -line / 2, y, label, false, Font.DisplayMode.NORMAL,
                    LightCoordsUtil.FULL_BRIGHT, -1, 0, 0);
            pose.popPose();
        };
    }
}
