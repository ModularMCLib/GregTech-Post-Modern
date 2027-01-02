package com.modularmc.gtpm.client.model;

import com.modularmc.gtpm.client.model.machine.UnbakedMachineModel;
import com.modularmc.gtpm.client.model.pipe.UnbakedPipeModel;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.ModelBaker;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

import com.mojang.serialization.MapCodec;

/** Applies the block-state orientation before baking a machine or pipe model's child variants. */
public record BasicUnbakedModel(Variant variant) implements CustomUnbakedBlockStateModel {

    public static final MapCodec<BasicUnbakedModel> CODEC = Variant.MAP_CODEC.xmap(BasicUnbakedModel::new,
            BasicUnbakedModel::variant);

    @Override
    public MapCodec<BasicUnbakedModel> codec() {
        return CODEC;
    }

    @Override
    public void resolveDependencies(Resolver resolver) {
        variant.resolveDependencies(resolver);
    }

    @Override
    public BlockStateModel bake(ModelBaker baker) {
        var model = baker.getModel(variant.modelLocation());
        return switch (model.wrapped()) {
            case UnbakedMachineModel machine -> machine.bake(baker, model, variant.modelState());
            case UnbakedPipeModel pipe -> pipe.bake(baker, variant.modelState());
            default -> new SingleVariant(variant.bake(baker));
        };
    }
}
