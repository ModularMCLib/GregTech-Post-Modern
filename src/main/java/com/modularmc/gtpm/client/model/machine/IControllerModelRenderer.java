package com.modularmc.gtpm.client.model.machine;

import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;

import com.modularmc.mmclutils.client.model.QuadUtils.Face;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Resolves the appearance of a formed part on the client thread before its model data is published. */
public interface IControllerModelRenderer {

    /** Select one variant for all faces. An empty result leaves the controller's ordinary casing in effect. */
    List<Face> renderPartModel(MultiblockControllerMachine controller, IMultiPart part,
                               BlockAndTintGetter level, RandomSource random);
}
