package com.modularmc.gtpm.client.model;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.pipenet.IPipeNode;
import com.modularmc.gtpm.client.model.machine.MachineModel;
import com.modularmc.gtpm.client.renderer.block.BlockEntityTint;
import com.modularmc.gtpm.client.renderer.cover.CoverGeometry;
import com.modularmc.gtpm.common.data.GTMaterialBlocks;

import com.lowdragmc.lowdraglib2.utils.virtuallevel.WrappedBlockAndTintGetter;
import com.modularmc.mmclutils.client.model.ModelUtils;
import com.modularmc.mmclutils.client.model.MutableQuadView;
import com.modularmc.mmclutils.client.model.QuadTransforms;
import com.modularmc.mmclutils.client.model.QuadView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Capture live entity data on the client thread. Only finished quads and immutable values leave this class. */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class GTModelProperties {

    private static final ModelProperty<Map<Direction, BlockState>> COVER_APPEARANCES = new ModelProperty<>();
    private static final Set<BlockEntity> BAKED_ATTACHMENTS = Collections.newSetFromMap(new WeakHashMap<>());

    public static final ModelProperty<Integer> PIPE_CONNECTION_MASK = new ModelProperty<>();
    public static final ModelProperty<Integer> PIPE_BLOCKED_MASK = new ModelProperty<>();
    public static final ModelProperty<QuadCollection> ATTACHMENTS = new ModelProperty<>();
    public static final ModelProperty<MachineModel.Appearance> MACHINE = new ModelProperty<>();

    private GTModelProperties() {}

    /** The model data manager outlives the atlas, so refresh any snapshots containing old quads on reload. */
    @SubscribeEvent
    private static void refreshAttachments(ModelEvent.BakingCompleted event) {
        for (var entity : BAKED_ATTACHMENTS) {
            if (!entity.isRemoved()) entity.requestModelDataUpdate();
        }
        BAKED_ATTACHMENTS.clear();
    }

    /** Query facades and formed casings from the same snapshot used to build the section mesh. */
    public static BlockState appearance(BlockState state, BlockAndLightGetter level, BlockPos pos, Direction side) {
        var data = level.getModelData(pos);
        var covers = data.get(COVER_APPEARANCES);
        var cover = covers == null ? null : covers.get(side);
        if (cover != null) return cover;
        var machine = data.get(MACHINE);
        if (machine == null) return state;
        return machine.casings().getOrDefault(side, machine.baseAppearance());
    }

    /** Preview levels share the level API but do not inherit the client tint view. */
    public static BlockAndTintGetter view(Level level) {
        return level instanceof BlockAndTintGetter tinted ? tinted : new WrappedBlockAndTintGetter(level);
    }

    public static ModelData.Builder capture(MetaMachine machine, ModelData.Builder data) {
        var world = machine.getLevel();
        if (world == null || !world.isClientSide()) return data;
        var level = view(world);
        BlockEntityTint.capture(machine, data);
        var pos = machine.getBlockPos();
        var state = machine.getBlockState();
        var random = RandomSource.create(state.getSeed(pos));
        if (ModelUtils.block(state) instanceof MachineModel model) {
            var appearance = model.capture(machine, level, random);
            data.with(MACHINE, appearance);
            if (!appearance.overlays().getAll().isEmpty() || appearance.replacement() != null) {
                BAKED_ATTACHMENTS.add(machine);
            }
        }
        return attachments(machine, machine.getCoverContainer(), level, random, data, null);
    }

    public static ModelData.Builder capture(IPipeNode<?, ?> pipe, ModelData.Builder data) {
        var entity = pipe.self();
        var world = entity.getLevel();
        if (world == null || !world.isClientSide()) return data;
        var level = view(world);
        BlockEntityTint.capture(pipe, data);
        var random = RandomSource.create(entity.getBlockState().getSeed(entity.getBlockPos()));
        return attachments(entity, pipe.getCoverContainer(), level, random, data, pipe);
    }

    private static ModelData.Builder attachments(BlockEntity entity, ICoverable covers, BlockAndTintGetter level,
                                                 RandomSource random, ModelData.Builder data, @Nullable IPipeNode<?, ?> pipe) {
        var frame = pipe == null || pipe.getFrameMaterial().isNull() ? null :
                GTMaterialBlocks.MATERIAL_BLOCKS.get(TagPrefix.frameGt, pipe.getFrameMaterial());
        if (frame == null && !covers.hasAnyCover()) return data;
        var pos = entity.getBlockPos();
        var quads = new QuadCollection.Builder();
        var appearances = CoverGeometry.renderCovers(quads, covers, pos, level, random);
        if (!appearances.isEmpty()) data.with(COVER_APPEARANCES, appearances);
        if (frame != null) {
            var state = frame.getDefaultState();
            var colors = Minecraft.getInstance().getBlockColors();
            for (var face : ModelUtils.quads(ModelUtils.block(state), level, pos, state, random)) {
                if (face.cullFace() != null && covers.getCoverAtSide(face.cullFace()) != null) continue;
                var quad = face.quad();
                if (quad.materialInfo().isTinted()) {
                    var tint = colors.getTintSource(state, quad.materialInfo().tintIndex());
                    if (tint != null) {
                        var view = new MutableQuadView(QuadView.of(quad, face.cullFace()));
                        QuadTransforms.color(tint.colorInWorld(state, level, pos), true).apply(view);
                        quad = view.bake();
                    }
                }
                quads.addUnculledFace(quad);
            }
        }
        BAKED_ATTACHMENTS.add(entity);
        return data.with(ATTACHMENTS, quads.build());
    }
}
