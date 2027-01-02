package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.client.model.GTModelProperties;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.renderer.block.FluidBlockRenderer;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.common.machine.trait.multiblock.MultiblockFluidRendererTrait;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

public class FluidAreaRender extends DynamicRender<WorkableMultiblockMachine, FluidAreaRender>
        implements IMachineRendererModel<WorkableMultiblockMachine> {

    public static final List<RelativeDirection> DEFAULT_FACES = List.of(RelativeDirection.UP);

    // spotless:off
    public static final MapCodec<FluidAreaRender> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FluidBlockRenderer.CODEC.forGetter(FluidAreaRender::getFluidBlockRenderer),
            BuiltInRegistries.FLUID.byNameCodec().optionalFieldOf("fixed_fluid").forGetter(FluidAreaRender::getFixedFluid),
            RelativeDirection.CODEC.listOf().optionalFieldOf("drawn_faces", DEFAULT_FACES).forGetter(FluidAreaRender::getDrawFaces)
    ).apply(instance, FluidAreaRender::new));
    public static final DynamicRenderType<WorkableMultiblockMachine, FluidAreaRender> TYPE = new DynamicRenderType<>(FluidAreaRender.CODEC);
    // spotless:on

    @Getter
    private final FluidBlockRenderer fluidBlockRenderer;
    @Getter
    private final Optional<Fluid> fixedFluid;
    @Getter
    private final List<RelativeDirection> drawFaces;

    public FluidAreaRender(FluidBlockRenderer fluidBlockRenderer, Optional<Fluid> fixedFluid,
                           List<RelativeDirection> drawFaces) {
        this.fluidBlockRenderer = fluidBlockRenderer;
        this.fixedFluid = fixedFluid;
        this.drawFaces = drawFaces.isEmpty() ? DEFAULT_FACES : drawFaces;
    }

    @Override
    public DynamicRenderType<WorkableMultiblockMachine, FluidAreaRender> getType() {
        return TYPE;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public boolean shouldRender(WorkableMultiblockMachine machine, Vec3 cameraPos) {
        return machine.isFormed() && GTPMConfigHolder.INSTANCE.client.renderer.renderFluids;
    }

    @Override
    public @Nullable ModelSubmission extract(WorkableMultiblockMachine machine, float partialTick) {
        var trait = machine.getTrait(MultiblockFluidRendererTrait.TYPE);
        if (trait == null) return null;
        var offsets = trait.getFluidOffsets();
        if (offsets.isEmpty()) return null;
        var fluid = fixedFluid.orElseGet(() -> machine.isActive() ?
                RenderUtil.getRecipeFluidToRender(machine.getRecipeLogic().getLastRecipe()) : null);
        if (fluid == null) return null;

        var planes = new EnumMap<Direction, Collection<BlockPos>>(Direction.class);
        for (var face : drawFaces) {
            var dir = face.getRelative(machine.getFrontFacing(), machine.getUpwardsFacing(), machine.isFlipped());
            planes.put(dir, offsets);
        }
        return fluidBlockRenderer.extract(planes, fluid, machine.getBlockPos(), GTModelProperties.view(machine.getLevel()));
    }

    @Override
    public boolean shouldRenderOffScreen(WorkableMultiblockMachine machine) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(WorkableMultiblockMachine machine) {
        AABB box = IMachineRendererModel.super.getRenderBoundingBox(machine);
        var trait = machine.getTrait(MultiblockFluidRendererTrait.TYPE);
        if (trait == null) return box;
        var offsets = trait.getFluidOffsets();
        for (var offset : offsets) {
            box = box.minmax(new AABB(machine.getBlockPos().offset(offset)));
        }
        return box.inflate(getViewDistance());
    }
}
