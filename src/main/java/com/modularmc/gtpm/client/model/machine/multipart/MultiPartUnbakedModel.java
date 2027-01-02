package com.modularmc.gtpm.client.model.machine.multipart;

import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.client.model.machine.MachineRenderState;

import net.minecraft.client.renderer.block.dispatch.Variant.SimpleModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.level.block.state.StateDefinition;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.mojang.math.Transformation;

import java.util.List;

public record MultiPartUnbakedModel(StateDefinition<MachineDefinition, MachineRenderState> definition,
                                    List<MultiPartSelector> selectors) implements ResolvableModel {

    public static MultiPartUnbakedModel deserialize(MachineDefinition definition, JsonArray elements,
                                                   JsonDeserializationContext context) {
        return new MultiPartUnbakedModel(definition.getStateDefinition(), elements.asList().stream()
                .map(element -> MultiPartSelector.read(element, context)).toList());
    }

    @Override
    public void resolveDependencies(Resolver resolver) {
        selectors.forEach(selector -> selector.variant().resolveDependencies(resolver));
    }

    public MultiPartBakedModel bake(ModelBaker baker, SimpleModelState state, Transformation root) {
        var parts = selectors.stream().map(selector -> new MultiPartBakedModel.Part(
                selector.predicate(definition), selector.variant().bake(baker, state, root))).toList();
        return new MultiPartBakedModel(definition.getPossibleStates(), parts);
    }
}
