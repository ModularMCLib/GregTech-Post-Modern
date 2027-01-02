package com.modularmc.gtpm.client.gui.fancy;

import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTSceneElement;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo;

import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext;
import com.lowdragmc.lowdraglib2.utils.virtuallevel.TrackedDummyWorld;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * Client-only LDLib2 scene that preserves the rotating single-machine preview used by legacy Fancy pages.
 */
public final class PreviewScene extends GTSceneElement {

    private static final float PREVIEW_FOV = 30;
    private static final float ROTATION_DEGREES_PER_TICK = 2;

    private PreviewScene() {}

    /**
     * Creates a fixed, non-interactive preview scene for the supplied machine block state.
     */
    public static GTSceneElement createScene(MetaMachine machine, int width, int height) {
        TrackedDummyWorld level = new TrackedDummyWorld();
        level.addBlock(BlockPos.ZERO, MultiblockBlockInfo.fromBlockState(machine.getBlockState()));

        PreviewScene scene = new PreviewScene();
        scene.createScene(level)
                .useOrtho(true)
                .setOrthoRange(0.5f)
                .setScalable(false)
                .setDraggable(false)
                .setRenderFacing(false)
                .setRenderSelect(false)
                .setRenderedCore(List.of(BlockPos.ZERO), null);
        WorldSceneRenderer renderer = scene.getRenderer();
        if (renderer == null) {
            throw new IllegalStateException("LDLib2 preview scene did not create a renderer.");
        }
        renderer.setFov(PREVIEW_FOV);
        return UITemplate.setBounds(scene, 0, 0, width, height);
    }

    @Override
    public void drawBackgroundAdditional(IGUIContext context) {
        if (!(context instanceof GUIContext guiContext)) return;
        var modularUI = getModularUI();
        if (modularUI == null) {
            throw new IllegalStateException("LDLib2 preview scene must be attached before rendering.");
        }
        float rotationYaw = (modularUI.getTickCounter() + guiContext.partialTick) *
                ROTATION_DEGREES_PER_TICK;
        setCameraYawAndPitch(rotationYaw, getRotationPitch());
    }
}
