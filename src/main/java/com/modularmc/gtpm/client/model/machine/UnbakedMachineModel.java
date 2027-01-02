package com.modularmc.gtpm.client.model.machine;

import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.client.model.machine.multipart.MultiPartUnbakedModel;
import com.modularmc.gtpm.client.model.machine.variant.MultiVariantModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;

import com.modularmc.mmclutils.client.model.ModelUtils;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant.SimpleModelState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.AbstractUnbakedModel;
import net.neoforged.neoforge.client.model.NeoForgeModelProperties;
import net.neoforged.neoforge.client.model.StandardModelParameters;

import com.mojang.math.Transformation;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class UnbakedMachineModel extends AbstractUnbakedModel {

    private final MachineDefinition definition;
    private final Map<MachineRenderState, MultiVariantModel> variants;
    private final @Nullable MultiPartUnbakedModel multipart;
    private final List<DynamicRender<?, ?>> renders;
    private final Set<String> replaceableTextures;
    private final Map<String, Identifier> textureOverrides;

    public UnbakedMachineModel(StandardModelParameters parameters, MachineDefinition definition,
                               Map<MachineRenderState, MultiVariantModel> variants,
                               @Nullable MultiPartUnbakedModel multipart, List<DynamicRender<?, ?>> renders,
                               Set<String> replaceableTextures, Map<String, Identifier> textureOverrides) {
        super(parameters);
        this.definition = definition;
        this.variants = variants;
        this.multipart = multipart;
        this.renders = renders;
        this.replaceableTextures = replaceableTextures;
        this.textureOverrides = textureOverrides;
    }

    @Override
    public void resolveDependencies(Resolver resolver) {
        if (multipart != null) multipart.resolveDependencies(resolver);
        variants.values().forEach(part -> part.resolveDependencies(resolver));
    }

    public MachineModel bake(ModelBaker baker, ResolvedModel root, SimpleModelState rotation) {
        Map<String, TextureAtlasSprite> overrides = new Object2ObjectOpenHashMap<>();
        textureOverrides.forEach((slot, texture) -> overrides.put(slot, baker.materials().get(new Material(texture), root).sprite()));

        var transform = root.getTopAdditionalProperties().getOrDefault(NeoForgeModelProperties.TRANSFORM, Transformation.IDENTITY);
        var parts = multipart == null ? null : multipart.bake(baker, rotation, transform);
        Map<MultiVariantModel, BlockStateModel> baked = new Reference2ObjectOpenHashMap<>();
        Map<MachineRenderState, BlockStateModel> models = new Reference2ObjectOpenHashMap<>();
        for (var state : definition.getStateDefinition().getPossibleStates()) {
            var layers = new ObjectArrayList<BlockStateModel>();
            if (parts != null) layers.addAll(parts.parts(state));
            var variant = variants.get(state);
            if (variant != null) layers.add(baked.computeIfAbsent(variant, model -> model.bake(baker, rotation, transform)));
            models.put(state, layers.isEmpty() ? new SingleVariant(baker.missingBlockModelPart()) : ModelUtils.combine(layers));
        }

        var slots = root.getTopTextureSlots();
        var particle = slots.getMaterial("particle") == null ? null : root.resolveParticleMaterial(slots, baker);
        return new MachineModel(definition, models, renders, replaceableTextures, overrides, particle);
    }
}
