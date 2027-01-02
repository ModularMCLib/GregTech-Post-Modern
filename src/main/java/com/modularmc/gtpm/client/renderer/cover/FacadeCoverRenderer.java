package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.client.util.FacadeBlockAndTintGetter;
import com.modularmc.gtpm.common.cover.FacadeCover;
import com.modularmc.gtpm.common.item.behavior.FacadeItemBehaviour;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.client.model.ModelUtils;
import com.modularmc.mmclutils.client.model.MutableQuadView;
import com.modularmc.mmclutils.client.model.QuadTransforms;
import com.modularmc.mmclutils.client.model.QuadUtils.Face;
import com.modularmc.mmclutils.client.model.QuadView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Clip the source model to the attached face without mutating shared block quads. */
public final class FacadeCoverRenderer implements ICoverRenderer {

    public static final FacadeCoverRenderer INSTANCE = new FacadeCoverRenderer();
    private static final Map<BlockState, List<BakedQuad>> ITEMS = new Reference2ObjectOpenHashMap<>();
    private static final Map<Direction, QuadTransforms.Transform> PLANES = new EnumMap<>(Direction.class);

    static {
        var bounds = new AABB(0, 0, 0, 1, 1, 1).deflate(0.002);
        double depth = 1.0 / 16;
        for (var side : GTUtil.DIRECTIONS) {
            var plane = switch (side) {
                case DOWN -> bounds.setMaxY(depth);
                case UP -> bounds.setMinY(1 - depth);
                case NORTH -> bounds.setMaxZ(depth);
                case SOUTH -> bounds.setMinZ(1 - depth);
                case WEST -> bounds.setMaxX(depth);
                case EAST -> bounds.setMinX(1 - depth);
            };
            PLANES.put(side, QuadTransforms.clamp(plane));
        }
    }

    private FacadeCoverRenderer() {}

    public static void clearItemModelCache() {
        ITEMS.clear();
    }

    /** Inventory geometry is independent of the world. Cache one weighted selection per facade state and reload. */
    public static List<BakedQuad> itemQuads(ItemStack stack, int seed) {
        var state = FacadeItemBehaviour.getFacadeStateNullable(stack);
        if (state == null) return List.of();
        return ITEMS.computeIfAbsent(state, facade -> {
            var result = new ObjectArrayList<BakedQuad>();
            var colors = Minecraft.getInstance().getBlockColors();
            for (var face : ModelUtils.quads(ModelUtils.block(facade), RandomSource.create(seed))) {
                var quad = clipped(face, Direction.NORTH);
                if (quad.material().isTinted()) {
                    var tint = colors.getTintSource(facade, quad.material().tintIndex());
                    if (tint != null) QuadTransforms.color(tint.color(facade), true).apply(quad);
                }
                result.add(quad.bake());
            }
            return List.copyOf(result);
        });
    }

    private static MutableQuadView clipped(Face face, Direction side) {
        var copy = new MutableQuadView(QuadView.of(face.quad(), face.cullFace()));
        PLANES.get(side).apply(copy);
        return copy;
    }

    @Override
    public void renderCover(QuadCollection.Builder output, CoverBehavior cover, BlockPos pos, BlockAndTintGetter level,
                            RandomSource random) {
        var facade = ((FacadeCover) cover).getFacadeState();
        if (facade.getRenderShape() != RenderShape.MODEL) return;
        var side = cover.attachedSide;
        var colors = Minecraft.getInstance().getBlockColors();
        var view = new FacadeBlockAndTintGetter(level, pos, facade, null);
        boolean showBack = cover.coverHolder.shouldRenderBackSide();
        for (var face : ModelUtils.quads(ModelUtils.block(facade), view, pos, facade, random)) {
            if (!showBack && face.cullFace() != null && face.cullFace() != side) continue;
            var quad = clipped(face, side);
            if (quad.material().isTinted()) {
                var tint = colors.getTintSource(facade, quad.material().tintIndex());
                if (tint != null) QuadTransforms.color(tint.colorInWorld(facade, view, pos), true).apply(quad);
            }
            if (showBack && face.cullFace() != side) output.addUnculledFace(quad.bake());
            else output.addCulledFace(side, quad.bake());
        }
    }

    @Override
    public boolean shouldRenderBackPlateForSide(CoverBehavior cover, Direction side) {
        return side != cover.attachedSide;
    }
}
