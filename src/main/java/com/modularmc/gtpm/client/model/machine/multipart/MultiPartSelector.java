package com.modularmc.gtpm.client.model.machine.multipart;

import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.client.model.machine.MachineRenderState;
import com.modularmc.gtpm.client.model.machine.variant.MultiVariantModel;

import net.minecraft.client.renderer.block.dispatch.multipart.Condition;
import net.minecraft.world.level.block.state.StateDefinition;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import java.util.Optional;
import java.util.function.Predicate;

/** Vanilla conditions applied to the machine's own state definition and inline model alternatives. */
public record MultiPartSelector(Optional<Condition> condition, MultiVariantModel variant) {

    public static MultiPartSelector read(JsonElement element, JsonDeserializationContext context) {
        var json = element.getAsJsonObject();
        var condition = Optional.ofNullable(json.get("when"))
                .map(value -> Condition.CODEC.parse(JsonOps.INSTANCE, value).getOrThrow());
        return new MultiPartSelector(condition, MultiVariantModel.read(json.get("apply"), context));
    }

    public Predicate<MachineRenderState> predicate(StateDefinition<MachineDefinition, MachineRenderState> definition) {
        return condition.<Predicate<MachineRenderState>>map(c -> c.instantiate(definition)).orElse(state -> true);
    }
}
