package com.modularmc.gtpm.client.model;

import net.minecraft.client.renderer.SubmitNodeCollector;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A frame's render commands, captured while world and item state can still be read.
 * Capture immutable values only. The render phase may run after the source entity changes.
 */
@FunctionalInterface
public interface ModelSubmission {

    /** Enqueue this draw using the supplied pose and lighting, restoring any changes to the pose stack. */
    void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int packedOverlay);

    /** Freeze a group of layers in submission order. Empty groups have no effect to submit. */
    static @Nullable ModelSubmission sequence(List<ModelSubmission> layers) {
        if (layers.isEmpty()) return null;
        if (layers.size() == 1) return layers.getFirst();
        var commands = List.copyOf(layers);
        return (pose, collector, light, overlay) -> {
            for (var command : commands) command.submit(pose, collector, light, overlay);
        };
    }
}
