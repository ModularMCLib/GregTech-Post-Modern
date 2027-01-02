package com.modularmc.gtpm.data.model.builder;

import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** A machine variant can embed a textured template in place of a model reference. */
public record MachinePart(Variant variant, int weight, ExtendedModelTemplateBuilder template,
                          Map<TextureSlot, Material> textures) {

    public static MachinePart reference(Identifier location) {
        return reference(new Variant(location));
    }

    public static MachinePart reference(Variant variant) {
        return new MachinePart(variant, 1, ExtendedModelTemplateBuilder.builder(), Map.of());
    }

    public static MachinePart inline(Identifier parent) {
        return new MachinePart(new Variant(parent), 1, ExtendedModelTemplateBuilder.builder().parent(parent),
                new Object2ObjectLinkedOpenHashMap<>());
    }

    public MachinePart withUvLock(boolean lock) {
        return new MachinePart(variant.withUvLock(lock), weight, template, textures);
    }

    public MachinePart texture(String name, Identifier texture) {
        textures.put(TextureSlot.create(name), new Material(texture));
        return this;
    }

    public void generate(Identifier id, BiConsumer<Identifier, ModelInstance> output) {
        output.accept(id, () -> template.build().createBaseTemplate(id, textures));
    }

    private JsonObject toJson() {
        var json = Variant.CODEC.encodeStart(JsonOps.INSTANCE, variant).getOrThrow().getAsJsonObject();
        var model = template.build();
        if (model.model.isPresent()) {
            json.add("model", model.createBaseTemplate(variant.modelLocation(), textures));
        }
        if (weight != 1) json.addProperty("weight", weight);
        return json;
    }

    public static JsonElement toJson(List<MachinePart> parts) {
        if (parts.size() == 1) return parts.getFirst().toJson();
        JsonArray result = new JsonArray();
        parts.forEach(part -> result.add(part.toJson()));
        return result;
    }
}
