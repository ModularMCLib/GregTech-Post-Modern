package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.client.model.ModelSubmission;

import net.minecraft.core.Direction;

/** A cover whose display varies per frame. Extract on the client before the deferred submission phase. */
@FunctionalInterface
public interface IDynamicCoverRenderer {

    /** Read the attached cover now and return a draw command that retains no world or machine references. */
    ModelSubmission extract(MetaMachine machine, Direction face, float partialTick);
}
