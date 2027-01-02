package com.modularmc.gtpm.client.model.machine;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.client.model.GTModelProperties;
import com.modularmc.gtpm.client.model.IBlockEntityRendererBakedModel;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.TextureOverrideModel;
import com.modularmc.gtpm.client.model.ctm.CTMMeshBuilder;
import com.modularmc.gtpm.client.renderer.cover.CoverGeometry;
import com.modularmc.gtpm.client.renderer.cover.ICoverRenderer;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.util.FacadeBlockAndTintGetter;
import com.modularmc.gtpm.common.machine.trait.AutoOutputTrait;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.client.model.ConnectedTextureUtils;
import com.modularmc.mmclutils.client.model.ModelUtils;
import com.modularmc.mmclutils.client.model.QuadUtils;
import com.modularmc.mmclutils.client.model.QuadUtils.Face;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.model.data.ModelData;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MachineModel implements IBlockEntityRendererBakedModel<MetaMachine> {

    public static final Identifier PIPE_OVERLAY = GTPM.id("block/overlay/machine/overlay_pipe");
    public static final Identifier FLUID_OUTPUT_OVERLAY = GTPM.id("block/overlay/machine/overlay_fluid_output");
    public static final Identifier ITEM_OUTPUT_OVERLAY = GTPM.id("block/overlay/machine/overlay_item_output");

    private static final AABB OUTPUT_OVERLAY_BOUNDS = new AABB(0, 0, 0, 1, 1, 1).inflate(0.006f);
    private static final AABB AUTO_OUTPUT_OVERLAY_BOUNDS = new AABB(0, 0, 0, 1, 1, 1).inflate(0.008f);

    private static TextureAtlasSprite pipeOverlaySprite;
    private static TextureAtlasSprite fluidOutputOverlaySprite;
    private static TextureAtlasSprite itemOutputOverlaySprite;

    @Getter
    private final MachineDefinition definition;
    private final Map<MachineRenderState, BlockStateModel> modelsByState;
    @Getter
    private final List<IMachineRendererModel<?>> dynamicRenders = new ObjectArrayList<>();
    private final List<IControllerModelRenderer> partRenderers = new ObjectArrayList<>();
    private final Set<String> replaceable;
    private final Map<String, TextureAtlasSprite> overrides;
    private final Material.@Nullable Baked particle;

    public MachineModel(MachineDefinition definition, Map<MachineRenderState, BlockStateModel> modelsByState,
                        List<DynamicRender<?, ?>> dynamicRenders, Set<String> replaceable,
                        Map<String, TextureAtlasSprite> overrides, Material.@Nullable Baked particle) {
        this.definition = definition;
        this.modelsByState = modelsByState;
        this.replaceable = replaceable;
        this.overrides = overrides;
        this.particle = particle;
        for (var renderer : dynamicRenders) {
            if (renderer instanceof IMachineRendererModel<?> layer) this.dynamicRenders.add(layer);
            if (renderer instanceof IControllerModelRenderer parts) partRenderers.add(parts);
        }
    }

    public static void initSprites(TextureAtlas atlas) {
        pipeOverlaySprite = atlas.getSprite(PIPE_OVERLAY);
        fluidOutputOverlaySprite = atlas.getSprite(FLUID_OUTPUT_OVERLAY);
        itemOutputOverlaySprite = atlas.getSprite(ITEM_OUTPUT_OVERLAY);
    }

    public record Appearance(MachineRenderState state, BlockState baseAppearance, Map<Direction, BlockState> casings,
                             QuadCollection overlays, @Nullable TextureOverrideModel replacement) {}

    /** Resolve live controller, output trait and cover-dependent geometry before publishing model data. */
    public Appearance capture(MetaMachine machine, BlockAndTintGetter level, RandomSource random) {
        var layers = new QuadCollection.Builder();
        var trait = machine.getTrait(AutoOutputTrait.TYPE);
        if (trait != null) {
            if (trait.supportsAutoOutputItems()) {
                output(layers, trait.getItemOutputDirection(), trait.isAutoOutputItems(), itemOutputOverlaySprite);
            }
            if (trait.supportsAutoOutputFluids()) {
                output(layers, trait.getFluidOutputDirection(), trait.isAutoOutputFluids(), fluidOutputOverlaySprite);
            }
        }
        Map<Direction, BlockState> casings = Map.of();
        TextureOverrideModel replacement = null;
        if (machine instanceof IMultiPart part && part.isFormed()) {
            var appearances = new EnumMap<Direction, BlockState>(Direction.class);
            for (var side : GTUtil.DIRECTIONS) {
                var casing = part.getFormedAppearance(machine.getBlockState(), machine.getBlockPos(), side);
                if (casing != null) appearances.put(side, casing);
            }
            casings = Map.copyOf(appearances);
            if (part.replacePartModelWhenFormed()) {
                for (var controller : part.getControllers()) {
                    var model = ModelUtils.block(controller.getBlockState());
                    if (model instanceof MachineModel parent) {
                        replacement = TextureOverrideModel.capture(parent.overrides, replaceable, parent.partRenderers,
                                controller, part, level, machine.getBlockPos(), casings, random);
                        break;
                    }
                }
            }
        }
        return new Appearance(machine.getRenderState(), definition.getAppearance().get(), casings, layers.build(), replacement);
    }

    private static void output(QuadCollection.Builder builder, @Nullable Direction side, boolean active,
                               TextureAtlasSprite icon) {
        if (side == null) return;
        builder.addCulledFace(side, ICoverRenderer.face(OUTPUT_OVERLAY_BOUNDS, side, pipeOverlaySprite, 0));
        if (active) builder.addCulledFace(side, ICoverRenderer.face(AUTO_OUTPUT_OVERLAY_BOUNDS, side, icon, 15));
    }

    private @Nullable Appearance appearance(ModelData data) {
        var value = data.get(GTModelProperties.MACHINE);
        return value != null && value.state.is(definition) ? value : null;
    }

    private BlockStateModel base(@Nullable Appearance appearance) {
        return modelsByState.get(appearance == null ? definition.defaultRenderState() : appearance.state);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> output) {
        var data = level.getModelData(pos);
        var appearance = appearance(data);
        var model = base(appearance);
        if (level == BlockAndTintGetter.EMPTY) {
            model.collectParts(level, pos, state, random, output);
            return;
        }

        var replacement = appearance == null ? null : appearance.replacement;
        var material = model.particleMaterial(level, pos, state);
        var connected = ConnectedTextureUtils.wrap(model, CTMMeshBuilder.REPLACEMENT_FLAGS, (view, at, block, face) -> {
            var visible = replacement == null ? face : replacement.replace(face);
            if (visible == null) return List.of();
            var patches = connect(appearance, view, at, block, visible);
            if (patches != null) return patches;
            return visible == face ? null : List.of(visible);
        });
        connected.collectParts(level, pos, state, random, output);
        if (replacement != null && !replacement.faces().isEmpty()) {
            var additional = new ObjectArrayList<Face>();
            for (var face : replacement.faces()) {
                var patches = connect(appearance, level, pos, state, face);
                if (patches == null) additional.add(face);
                else patches.forEach(additional::add);
            }
            output.add(new SimpleModelWrapper(QuadUtils.collect(additional), true, material));
        }
        if (appearance != null && !appearance.overlays.getAll().isEmpty()) {
            output.add(new SimpleModelWrapper(appearance.overlays, true, material));
        }
        var attachments = data.get(GTModelProperties.ATTACHMENTS);
        if (attachments != null) output.add(new SimpleModelWrapper(attachments, true, material));
    }

    private static @Nullable Iterable<Face> connect(@Nullable Appearance appearance, BlockAndTintGetter level,
                                                    BlockPos pos, BlockState state, Face face) {
        var side = face.cullFace();
        var casing = appearance == null || side == null ? null : appearance.casings.get(side);
        if (casing == null) return CTMMeshBuilder.connectedFaces(level, pos, state, face);
        var view = new FacadeBlockAndTintGetter(level, pos, casing, null);
        return CTMMeshBuilder.connectedFaces(view, pos, casing, face);
    }

    @Override
    public Material.Baked particleMaterial() {
        return particle == null ? base(null).particleMaterial() : particle;
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return particle == null ? base(appearance(level.getModelData(pos))).particleMaterial(level, pos, state) : particle;
    }

    @Override
    public int materialFlags() {
        return base(null).materialFlags();
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        var data = level.getModelData(pos);
        var appearance = appearance(data);
        int flags = base(appearance).materialFlags(level, pos, state);
        if (level != BlockAndTintGetter.EMPTY) flags |= CTMMeshBuilder.REPLACEMENT_FLAGS;
        if (appearance != null) {
            flags |= appearance.overlays.materialFlags();
            if (appearance.replacement != null) flags |= appearance.replacement.materialFlags();
        }
        var attachments = data.get(GTModelProperties.ATTACHMENTS);
        return attachments == null ? flags : flags | attachments.materialFlags();
    }

    // The machine definition owns the renderers and guarantees their feature types.
    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public List<ModelSubmission> extract(MetaMachine machine, float partialTick, Vec3 cameraPos) {
        if (machine.getDefinition() != definition) return List.of();
        List<ModelSubmission> output = new ObjectArrayList<>();
        CoverGeometry.extractDynamicCovers(machine, partialTick, output);
        for (IMachineRendererModel render : dynamicRenders) {
            if (!render.shouldRender(machine, cameraPos)) continue;
            var submission = render.extract(machine, partialTick);
            if (submission != null) output.add(submission);
        }
        return List.copyOf(output);
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public AABB getRenderBoundingBox(MetaMachine machine) {
        AABB bounds = IBlockEntityRendererBakedModel.super.getRenderBoundingBox(machine);

        if (machine.getDefinition() != getDefinition()) return bounds;
        if (dynamicRenders.isEmpty()) return bounds;

        for (IMachineRendererModel model : dynamicRenders) {
            bounds = bounds.minmax(model.getRenderBoundingBox(machine));
        }
        return bounds;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public boolean shouldRenderOffScreen(MetaMachine machine) {
        if (machine.getDefinition() != getDefinition()) return false;
        if (dynamicRenders.isEmpty()) return false;

        for (IMachineRendererModel render : dynamicRenders) {
            if (render.shouldRenderOffScreen(machine)) return true;
        }
        return false;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public boolean shouldRender(MetaMachine machine, Vec3 cameraPos) {
        if (machine.getDefinition() != getDefinition()) return false;
        if (machine.getCoverContainer().hasDynamicCovers()) return true;
        if (dynamicRenders.isEmpty()) return false;

        for (IMachineRendererModel model : dynamicRenders) {
            if (model.shouldRender(machine, cameraPos)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getViewDistance() {
        int distance = 0;
        for (var model : dynamicRenders) {
            distance = Math.max(distance, model.getViewDistance());
        }
        return distance;
    }

    @Override
    public BlockEntityType<? extends MetaMachine> getBlockEntityType() {
        return getDefinition().getBlockEntityType();
    }
}
