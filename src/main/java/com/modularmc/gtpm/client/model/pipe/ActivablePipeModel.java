package com.modularmc.gtpm.client.model.pipe;

import com.modularmc.gtpm.api.block.PipeBlock;
import com.modularmc.gtpm.api.block.property.GTBlockStateProperties;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.data.model.builder.PipeModelBuilder;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import lombok.Setter;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public class ActivablePipeModel extends PipeModel {

    @Setter
    public @Nullable Identifier sideActive, endActive;
    @Setter
    public @Nullable Identifier sideSecondaryActive, endSecondaryActive;
    @Setter
    public @Nullable Identifier sideOverlayActive, endOverlayActive;
    @Setter
    public int activeEmissivity = 15;

    public ActivablePipeModel(PipeBlock<?, ?, ?> block, float thickness, Identifier side, Identifier end,
                              GTBlockstateProvider provider) {
        super(block, provider, thickness, side, end);
    }

    @Override
    protected PipeModelBuilder segment(Identifier parent, @Nullable Direction face, float start, float finish,
                                       boolean active) {
        if (!active) return super.segment(parent, face, start, finish, false);
        var part = new PipeModelBuilder(parent);
        var activeSide = sideActive == null ? side : sideActive;
        var activeEnd = endActive == null ? end : endActive;
        part.particle(activeSide);
        part.layer(face, minCoord, maxCoord, start, finish, 0, 0, 1, SIDE_KEY, END_KEY, activeSide, activeEnd,
                sideActive == null ? 0 : activeEmissivity, endActive == null ? 0 : activeEmissivity);
        part.layer(face, minCoord, maxCoord, start, finish, 0.001f, 0, 1, SIDE_SECONDARY_KEY, END_SECONDARY_KEY,
                sideSecondaryActive == null ? sideSecondary : sideSecondaryActive,
                endSecondaryActive == null ? endSecondary : endSecondaryActive,
                sideSecondaryActive == null ? 0 : activeEmissivity, endSecondaryActive == null ? 0 : activeEmissivity);
        part.layer(face, minCoord, maxCoord, start, finish, 0.002f, 2, 2, SIDE_OVERLAY_KEY, END_OVERLAY_KEY,
                sideOverlayActive == null ? sideOverlay : sideOverlayActive,
                endOverlayActive == null ? endOverlay : endOverlayActive,
                sideOverlayActive == null ? 0 : activeEmissivity, endOverlayActive == null ? 0 : activeEmissivity);
        return part;
    }

    @Override
    protected void createBlockState(Identifier model) {
        if (!block.defaultBlockState().hasProperty(GTBlockStateProperties.ACTIVE)) {
            super.createBlockState(model);
            return;
        }
        provider.state(MultiVariantGenerator.dispatch(block).with(BlockModelGenerators.createBooleanModelDispatch(
                GTBlockStateProperties.ACTIVE, GTBlockstateProvider.dynamic(new Variant(generateBlock(true))),
                GTBlockstateProvider.dynamic(new Variant(model)))));
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ActivablePipeModel pipeModel)) return false;
        return super.equals(o) &&
                Objects.equals(sideActive, pipeModel.sideActive) &&
                Objects.equals(endActive, pipeModel.endActive) &&
                Objects.equals(sideSecondaryActive, pipeModel.sideSecondaryActive) &&
                Objects.equals(endSecondaryActive, pipeModel.endSecondaryActive) &&
                Objects.equals(sideOverlayActive, pipeModel.sideOverlayActive) &&
                Objects.equals(endOverlayActive, pipeModel.endOverlayActive);
    }

    @Override
    public int hashCode() {
        int result = super.hashCode();
        result = 31 * result + Objects.hashCode(sideActive);
        result = 31 * result + Objects.hashCode(endActive);
        result = 31 * result + Objects.hashCode(sideSecondaryActive);
        result = 31 * result + Objects.hashCode(endSecondaryActive);
        result = 31 * result + Objects.hashCode(sideOverlayActive);
        result = 31 * result + Objects.hashCode(endOverlayActive);
        return result;
    }
}
