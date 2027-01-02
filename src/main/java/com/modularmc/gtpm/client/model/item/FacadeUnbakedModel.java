package com.modularmc.gtpm.client.model.item;

import com.modularmc.gtpm.client.renderer.cover.FacadeCoverRenderer;

import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.DelegateUnbakedModel;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.serialization.MapCodec;
import org.joml.Matrix4fc;

import java.util.List;

/** Keeps the default cover's display transforms while replacing its geometry for valid facade stacks. */
public final class FacadeUnbakedModel extends DelegateUnbakedModel {

    private FacadeUnbakedModel(UnbakedModel fallback) {
        super(fallback);
    }

    public static final class Loader implements UnbakedModelLoader<FacadeUnbakedModel> {

        public static final Loader INSTANCE = new Loader();

        @Override
        public FacadeUnbakedModel read(JsonObject json, JsonDeserializationContext context) {
            return new FacadeUnbakedModel(context.deserialize(json.get("default_model"), UnbakedModel.class));
        }
    }

    public record Item(Identifier model) implements ItemModel.Unbaked {

        public static final MapCodec<Item> CODEC = Identifier.CODEC.fieldOf("model").xmap(Item::new, Item::model);

        @Override
        public MapCodec<Item> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(model);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            var baker = context.blockModelBaker();
            var root = baker.getModel(model);
            var slots = root.getTopTextureSlots();
            var geometry = root.bakeTopGeometry(slots, baker, BlockModelRotation.IDENTITY);
            var props = new ModelRenderProperties(root.getTopGuiLight().lightLikeBlock(),
                    baker.materials().resolveSlot(slots, "cover", root), root.getTopTransforms());
            var fallback = new CuboidItemModelWrapper(List.of(), geometry, props, transformation);
            return (output, stack, resolver, display, level, owner, seed) -> {
                var quads = FacadeCoverRenderer.itemQuads(stack, seed);
                if (quads.isEmpty()) {
                    fallback.update(output, stack, resolver, display, level, owner, seed);
                } else {
                    var faces = new QuadCollection.Builder();
                    quads.forEach(faces::addUnculledFace);
                    new CuboidItemModelWrapper(List.of(), faces.build(), props, transformation)
                            .update(output, stack, resolver, display, level, owner, seed);
                }
            };
        }
    }
}
