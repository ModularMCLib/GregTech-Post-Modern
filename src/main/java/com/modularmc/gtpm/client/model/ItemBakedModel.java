package com.modularmc.gtpm.client.model;

import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.model.machine.MachineModel;
import com.modularmc.gtpm.client.model.machine.UnbakedMachineModel;

import com.modularmc.mmclutils.client.model.ModelUtils;
import com.modularmc.mmclutils.client.model.QuadUtils;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.Variant.SimpleModelState;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** The ordinary item layer owns foil and tints. Only extra machine effects use special rendering. */
public record ItemBakedModel(ItemModel base, Map<ItemDisplayContext, Effects> effects,
                             ModelRenderProperties properties, Matrix4fc transform) implements ItemModel {

    @Override
    public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver,
                       ItemDisplayContext context, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        base.update(output, stack, resolver, context, level, owner, seed);
        var renderer = effects.get(context);
        var submissions = renderer.extractArgument(stack);
        if (submissions.isEmpty()) return;
        var layer = output.newLayer();
        layer.setLocalTransform(transform);
        properties.applyToLayer(layer, context);
        layer.setupSpecialModel(renderer, submissions);
        output.setAnimated();
        output.appendModelIdentityElement(submissions);
    }

    public record Unbaked(Identifier model) implements ItemModel.Unbaked {

        public static final MapCodec<Unbaked> CODEC = Identifier.CODEC.fieldOf("model").xmap(Unbaked::new, Unbaked::model);

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(model);
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transform) {
            var baker = context.blockModelBaker();
            var root = baker.getModel(model);
            if (!(root.wrapped() instanceof UnbakedMachineModel source)) {
                return new CuboidItemModelWrapper.Unbaked(model, Optional.empty(), List.of()).bake(context, transform);
            }
            MachineModel machine = source.bake(baker, root, SimpleModelState.DEFAULT);
            var geometry = QuadUtils.collect(ModelUtils.quads(machine, RandomSource.create(42)));
            var props = new ModelRenderProperties(root.getTopGuiLight().lightLikeBlock(),
                    machine.particleMaterial(), root.getTopTransforms());
            int highestTint = geometry.getAll().stream().mapToInt(quad -> quad.materialInfo().tintIndex()).max().orElse(-1);
            List<ItemTintSource> tints = new ObjectArrayList<>();
            for (int i = 0; i <= highestTint; i++) tints.add(new GTItemTintSource(i));
            var base = new CuboidItemModelWrapper(tints, geometry, props, transform);
            if (machine.getDynamicRenders().isEmpty()) return base;
            var effects = new EnumMap<ItemDisplayContext, Effects>(ItemDisplayContext.class);
            var extents = CuboidItemModelWrapper.computeExtents(geometry.getAll());
            for (var display : ItemDisplayContext.values()) {
                effects.put(display, new Effects(display, machine.getDynamicRenders(), extents));
            }
            return new ItemBakedModel(base, effects, props, transform);
        }
    }

    public record Effects(ItemDisplayContext display, List<IMachineRendererModel<?>> renderers, Vector3fc[] extents)
            implements SpecialModelRenderer<List<ModelSubmission>> {

        @Override
        public List<ModelSubmission> extractArgument(ItemStack stack) {
            List<ModelSubmission> result = new ObjectArrayList<>();
            for (var renderer : renderers) {
                var submission = renderer.extractItem(stack, display);
                if (submission != null) result.add(submission);
            }
            return List.copyOf(result);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            for (var point : extents) output.accept(point);
        }

        @Override
        public void submit(List<ModelSubmission> submissions, PoseStack poses, SubmitNodeCollector collector,
                           int light, int overlay, boolean foil, int outline) {
            for (var submission : submissions) submission.submit(poses, collector, light, overlay);
        }
    }
}
