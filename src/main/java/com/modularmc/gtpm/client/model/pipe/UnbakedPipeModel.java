package com.modularmc.gtpm.client.model.pipe;

import com.modularmc.gtpm.client.model.machine.variant.MultiVariantModel;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.Variant.SimpleModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.AbstractUnbakedModel;
import net.neoforged.neoforge.client.model.StandardModelParameters;

import com.mojang.math.Transformation;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class UnbakedPipeModel extends AbstractUnbakedModel {

    private final Map<@Nullable Direction, MultiVariantModel> parts;
    private final Map<Direction, MultiVariantModel> restrictors;

    public UnbakedPipeModel(StandardModelParameters parameters, Map<@Nullable Direction, MultiVariantModel> parts,
                            Map<Direction, MultiVariantModel> restrictors) {
        super(parameters);
        this.parts = parts;
        this.restrictors = restrictors;
    }

    @Override
    public void resolveDependencies(Resolver resolver) {
        parts.values().forEach(part -> part.resolveDependencies(resolver));
        restrictors.values().forEach(part -> part.resolveDependencies(resolver));
    }

    public BakedPipeModel bake(ModelBaker baker, SimpleModelState state) {
        var root = parameters.rootTransform() == null ? Transformation.IDENTITY : parameters.rootTransform();
        Map<@Nullable Direction, BlockStateModel> bakedParts = new Reference2ObjectOpenHashMap<>();
        parts.forEach((direction, part) -> bakedParts.put(direction, part.bake(baker, state, root)));
        Map<Direction, BlockStateModel> bakedRestrictors = new EnumMap<>(Direction.class);
        restrictors.forEach((direction, part) -> bakedRestrictors.put(direction, part.bake(baker, state, root)));
        return new BakedPipeModel(bakedParts, bakedRestrictors);
    }
}
