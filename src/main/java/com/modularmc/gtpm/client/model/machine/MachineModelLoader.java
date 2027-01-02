package com.modularmc.gtpm.client.model.machine;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.client.model.machine.multipart.MultiPartUnbakedModel;
import com.modularmc.gtpm.client.model.machine.variant.MultiVariantModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;

import net.minecraft.client.renderer.block.dispatch.VariantSelector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.client.model.StandardModelParameters;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class MachineModelLoader implements UnbakedModelLoader<UnbakedMachineModel> {

    public static final MachineModelLoader INSTANCE = new MachineModelLoader();
    public static final Identifier ID = GTPM.id("machine");

    private MachineModelLoader() {}

    @Override
    public UnbakedMachineModel read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
        var machineId = Identifier.parse(GsonHelper.getAsString(json, "machine"));
        MachineDefinition definition = GTRegistries.MACHINES.getValue(machineId);
        if (definition == null) throw new JsonParseException("Unknown machine " + machineId);

        var states = definition.getStateDefinition();
        Map<MachineRenderState, MultiVariantModel> variants = new Reference2ObjectOpenHashMap<>();
        if (json.has("variants")) {
            for (var entry : json.getAsJsonObject("variants").entrySet()) {
                var model = MultiVariantModel.read(entry.getValue(), context);
                var matches = VariantSelector.predicate(states, entry.getKey());
                for (var state : states.getPossibleStates()) {
                    if (matches.test(state) && variants.put(state, model) != null) {
                        throw new JsonParseException("Overlapping machine variants for " + machineId + " " + state);
                    }
                }
            }
        }
        var multiPart = json.has("multipart") ?
                MultiPartUnbakedModel.deserialize(definition, json.getAsJsonArray("multipart"), context) : null;
        if (variants.isEmpty() && (multiPart == null || multiPart.selectors().isEmpty())) {
            throw new JsonParseException("Missing variants and multipart selectors for " + machineId);
        }
        List<DynamicRender<?, ?>> dynamicRenders = json.has("dynamic_renders") ?
                DynamicRender.CODEC.listOf().parse(JsonOps.INSTANCE, json.get("dynamic_renders")).getOrThrow() : List.of();

        // CTM info etc.
        Set<String> replaceableTextures = new ObjectOpenHashSet<>();
        var array = GsonHelper.getAsJsonArray(json, "replaceable_textures", null);
        if (array != null) {
            for (int i = 0; i < array.size(); i++) {
                String entry = GsonHelper.convertToString(array.get(i), "replaceable_textures[%s]".formatted(i));
                replaceableTextures.add(entry);
            }
        }
        Map<String, Identifier> textureOverrides = new Object2ObjectOpenHashMap<>();
        JsonObject overrideJson = GsonHelper.getAsJsonObject(json, "texture_overrides", null);
        if (overrideJson != null) {
            for (var entry : overrideJson.asMap().entrySet()) {
                String value = GsonHelper.convertToString(entry.getValue(), entry.getKey());
                textureOverrides.put(entry.getKey(), Identifier.parse(value));
            }
        }

        return new UnbakedMachineModel(StandardModelParameters.parse(json, context), definition, variants, multiPart,
                dynamicRenders, replaceableTextures, textureOverrides);
    }
}
