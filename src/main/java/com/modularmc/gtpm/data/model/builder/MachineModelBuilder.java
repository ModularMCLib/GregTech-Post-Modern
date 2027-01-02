package com.modularmc.gtpm.data.model.builder;

import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.client.model.machine.MachineModelLoader;
import com.modularmc.gtpm.client.model.machine.MachineRenderState;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;

import net.minecraft.client.data.models.blockstates.PropertyValueList;
import net.minecraft.client.renderer.block.dispatch.VariantSelector;
import net.minecraft.client.renderer.block.dispatch.multipart.Condition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.Property;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/** Machine render states have their own property definition, separate from the physical block's rotation. */
@RequiredArgsConstructor
public class MachineModelBuilder {

    @Getter
    private final MachineDefinition owner;
    private final Map<String, List<MachinePart>> variants = new Object2ObjectLinkedOpenHashMap<>();
    private final List<Selector> multipart = new ObjectArrayList<>();
    private final List<DynamicRender<?, ?>> dynamicRenders = new ObjectArrayList<>();
    private final List<String> replaceableTextures = new ObjectArrayList<>();
    private final Map<String, Identifier> textureOverrides = new Object2ObjectLinkedOpenHashMap<>();

    public MachineModelBuilder addDynamicRenderer(Supplier<DynamicRender<?, ?>> render) {
        dynamicRenders.add(render.get());
        return this;
    }

    public MachineModelBuilder addReplaceableTextures(String... names) {
        replaceableTextures.addAll(Arrays.asList(names));
        return this;
    }

    public MachineModelBuilder addTextureOverride(String slot, Identifier texture) {
        textureOverrides.put(slot, texture);
        return this;
    }

    /** Null applies unconditionally. A selector may contain weighted alternatives. */
    public void part(@Nullable Condition condition, MachinePart... models) {
        multipart.add(new Selector(condition, List.of(models)));
    }

    public void variant(PropertyValueList properties, MachinePart... models) {
        var key = properties.getKey();
        if (variants.putIfAbsent(key, List.of(models)) != null) {
            throw new IllegalArgumentException("Duplicate machine variant " + owner.getId() + " " + key);
        }
    }

    public void forAllStatesModels(Function<MachineRenderState, MachinePart> mapper) {
        forAllStates(state -> new MachinePart[] { mapper.apply(state) });
    }

    public void forAllStates(Function<MachineRenderState, MachinePart[]> mapper) {
        forAllStatesExcept(mapper);
    }

    public void forAllStatesExcept(Function<MachineRenderState, MachinePart[]> mapper, Property<?>... ignored) {
        var excluded = Set.of(ignored);
        var seen = new ObjectOpenHashSet<PropertyValueList>();
        for (var state : owner.getStateDefinition().getPossibleStates()) {
            var key = new PropertyValueList(state.getValues().filter(v -> !excluded.contains(v.property())).toList());
            if (seen.add(key)) variant(key, mapper.apply(state));
        }
    }

    /** Apply a customization once per existing selector, including variants that omit irrelevant properties. */
    public void replaceForAllStates(BiFunction<MachineRenderState, MachinePart[], MachinePart[]> mapper) {
        var states = owner.getStateDefinition();
        variants.replaceAll((key, models) -> {
            var match = VariantSelector.predicate(states, key);
            var state = states.getPossibleStates().stream().filter(match).findFirst().orElseThrow();
            return List.of(mapper.apply(state, models.toArray(MachinePart[]::new)));
        });
    }

    public JsonObject toJson() {
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.addProperty("loader", MachineModelLoader.ID.toString());
        json.addProperty("machine", owner.getId().toString());

        var states = owner.getStateDefinition();
        var missing = new ObjectArrayList<>(states.getPossibleStates());
        if (!variants.isEmpty()) {
            var entries = new JsonObject();
            variants.forEach((key, models) -> {
                entries.add(key, MachinePart.toJson(models));
                missing.removeIf(VariantSelector.predicate(states, key));
            });
            json.add("variants", entries);
        }
        if (!multipart.isEmpty()) {
            var entries = new JsonArray();
            for (var part : multipart) {
                var entry = new JsonObject();
                if (part.condition != null) {
                    entry.add("when", Condition.CODEC.encodeStart(JsonOps.INSTANCE, part.condition).getOrThrow());
                    missing.removeIf(part.condition.instantiate(states));
                } else {
                    missing.clear();
                }
                entry.add("apply", MachinePart.toJson(part.models));
                entries.add(entry);
            }
            json.add("multipart", entries);
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Uncovered render states for " + owner.getId() + " " + missing);
        }
        if (!dynamicRenders.isEmpty()) {
            json.add("dynamic_renders", DynamicRender.CODEC.listOf().encodeStart(JsonOps.INSTANCE, dynamicRenders).getOrThrow());
        }
        if (!replaceableTextures.isEmpty()) {
            var names = new JsonArray();
            replaceableTextures.forEach(names::add);
            json.add("replaceable_textures", names);
        }
        if (!textureOverrides.isEmpty()) {
            var overrides = new JsonObject();
            textureOverrides.forEach((key, id) -> overrides.addProperty(key, id.toString()));
            json.add("texture_overrides", overrides);
        }
        return json;
    }

    private record Selector(@Nullable Condition condition, List<MachinePart> models) {}
}
