package com.modularmc.gtpm.client.model.machine.variant;

import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant.SimpleModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.random.Weighted;
import net.neoforged.neoforge.client.model.UnbakedElementsHelper;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import com.mojang.math.Quadrant;
import com.mojang.math.Transformation;
import com.mojang.serialization.JsonOps;

/** Either a named model or an inline child of the machine, with its local orientation. */
public record VariantState(Either<Identifier, UnbakedModel> model, SimpleModelState state) implements ResolvableModel {

    public static Weighted<VariantState> read(JsonElement element, JsonDeserializationContext context) {
        var json = element.getAsJsonObject();
        var child = json.get("model");
        Either<Identifier, UnbakedModel> model = child.isJsonPrimitive() ?
                Either.left(Identifier.parse(child.getAsString())) : Either.right(context.deserialize(child, UnbakedModel.class));
        var state = SimpleModelState.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        int weight = json.has("weight") ? ExtraCodecs.POSITIVE_INT.parse(JsonOps.INSTANCE, json.get("weight")).getOrThrow() : 1;
        return new Weighted<>(new VariantState(model, state), weight);
    }

    @Override
    public void resolveDependencies(Resolver resolver) {
        model.ifLeft(resolver::markDependency).ifRight(child -> {
            if (child.parent() != null) resolver.markDependency(child.parent());
            child.resolveDependencies(resolver);
        });
    }

    public BlockStateModel bake(ModelBaker baker, SimpleModelState parent, Transformation root) {
        var resolved = model.map(baker::getModel, child -> baker.resolveInlineModel(child, () -> "machine part"));
        var outer = Quadrant.fromXYZAngles(parent.x(), parent.y(), parent.z());
        var inner = Quadrant.fromXYZAngles(state.x(), state.y(), state.z());
        var rotation = BlockModelRotation.get(outer.compose(inner));
        var oriented = state.uvLock() || parent.uvLock() ? rotation.withUvLock() : rotation;
        return new SingleVariant(SimpleModelWrapper.bake(baker, resolved,
                UnbakedElementsHelper.composeRootTransformIntoModelState(oriented, root)));
    }
}
