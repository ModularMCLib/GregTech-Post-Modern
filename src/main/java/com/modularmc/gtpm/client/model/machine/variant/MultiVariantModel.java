package com.modularmc.gtpm.client.model.machine.variant;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.Variant.SimpleModelState;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.util.random.WeightedList;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.math.Transformation;

import java.util.List;

public record MultiVariantModel(WeightedList<VariantState> variants) implements ResolvableModel {

    public static MultiVariantModel read(JsonElement json, JsonDeserializationContext context) {
        if (!json.isJsonArray()) return new MultiVariantModel(WeightedList.of(List.of(VariantState.read(json, context))));
        var entries = json.getAsJsonArray().asList();
        if (entries.isEmpty()) throw new JsonParseException("Empty variant array");
        return new MultiVariantModel(WeightedList.of(entries.stream().map(v -> VariantState.read(v, context)).toList()));
    }

    @Override
    public void resolveDependencies(Resolver resolver) {
        variants.unwrap().forEach(variant -> variant.value().resolveDependencies(resolver));
    }

    public BlockStateModel bake(ModelBaker baker, SimpleModelState state, Transformation root) {
        var models = variants.map(variant -> variant.bake(baker, state, root));
        return models.unwrap().size() == 1 ? models.unwrap().getFirst().value() : new WeightedVariants(models);
    }
}
