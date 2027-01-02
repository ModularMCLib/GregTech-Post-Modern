package com.modularmc.gtpm.client.renderer;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.block.MaterialBlock;
import com.modularmc.gtpm.api.block.MaterialPipeBlock;
import com.modularmc.gtpm.api.data.chemical.ChemicalHelper;
import com.modularmc.gtpm.api.item.tool.ToolHelper;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.steam.SteamMachine;
import com.modularmc.gtpm.api.pipenet.IPipeNode;
import com.modularmc.gtpm.common.blockentity.CableBlockEntity;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockBreakingRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Comparator;
import java.util.List;

/** Extracts mining previews and material colors before level rendering leaves the game thread. */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class BlockSelectionRenderer {

    private BlockSelectionRenderer() {}

    @SubscribeEvent
    public static void extractOutline(ExtractBlockOutlineRenderStateEvent event) {
        var level = event.getLevel();
        BlockPos hit = event.getBlockPos();
        int hitColor = outlineColor(level, hit, event.getBlockState());
        var positions = harvestable(event.getHitResult(), event.getBlockState());
        if (hitColor == 0 && positions.isEmpty()) return;

        var outlines = new ObjectArrayList<Outline>(positions.size() + 1);
        var minecraft = Minecraft.getInstance();
        var models = minecraft.getModelManager().getBlockStateModelSet();
        for (BlockPos pos : positions) {
            if (pos.equals(hit)) continue;
            var state = level.getBlockState(pos);
            boolean translucent = models.get(state).hasMaterialFlag(level, pos, state, BakedQuad.FLAG_TRANSLUCENT);
            int color = outlineColor(level, pos, state);
            if (color == 0) color = event.isHighContrast() ? 0xff57ffe1 : ARGB.black(102);
            outlines.add(new Outline(pos, state.getShape(level, pos, event.getCollisionContext()), color, translucent,
                    state.getBlock() instanceof MaterialBlock));
        }
        // Let vanilla render the original hit when it does not need a custom color, including its debug shapes.
        if (hitColor != 0) {
            var state = event.getBlockState();
            outlines.add(new Outline(hit, state.getShape(level, hit, event.getCollisionContext()), hitColor,
                    event.isInTranslucentPass(), state.getBlock() instanceof MaterialBlock));
        }
        if (outlines.isEmpty()) return;
        outlines.sort(Comparator.comparing(Outline::material));
        float width = minecraft.gameRenderer.getGameRenderState().windowRenderState.appropriateLineWidth;
        event.addCustomRenderer((target, buffers, pose, translucent, frame) -> {
            Vec3 camera = frame.cameraRenderState.pos;
            for (Outline outline : outlines) {
                if (outline.translucent() != translucent) continue;
                if (target.highContrast()) {
                    outline.draw(pose, buffers.getBuffer(RenderTypes.secondaryBlockOutline()), camera, 0xff000000, 7);
                }
                outline.draw(pose, buffers.getBuffer(RenderTypes.lines()), camera, outline.color(), width);
            }
            return hitColor != 0;
        });
    }

    /** Extend the extracted crack animation without replacing another player's progress on a nearby block. */
    @SubscribeEvent
    public static void extractBreaking(ExtractLevelRenderStateEvent event) {
        var breaking = event.getRenderState().blockBreakingRenderStates;
        if (breaking.isEmpty() || !(Minecraft.getInstance().hitResult instanceof BlockHitResult hit)) return;
        var target = breaking.stream().filter(state -> state.blockPos().equals(hit.getBlockPos())).findFirst();
        if (target.isEmpty()) return;
        var progress = target.get();
        var positions = harvestable(hit, progress.blockState());
        if (positions.isEmpty()) return;
        var existing = new LongOpenHashSet(breaking.size());
        for (var state : breaking) existing.add(state.blockPos().asLong());
        for (var pos : positions) {
            if (existing.contains(pos.asLong())) continue;
            breaking.add(new BlockBreakingRenderState(pos, event.getLevel().getBlockState(pos), progress.progress()));
        }
    }

    private static List<BlockPos> harvestable(BlockHitResult hit, BlockState state) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.isShiftKeyDown()) return List.of();
        var stack = player.getMainHandItem();
        if (!ToolHelper.hasBehaviorsComponent(stack) || !stack.isCorrectToolForDrops(state)) return List.of();
        var area = ToolHelper.getAoEDefinition(stack);
        return area.isZero() ? List.of() :
                ToolHelper.getHarvestableBlocks(area, new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /** Zero leaves the default outline intact. Custom colors use the original 40% line opacity. */
    private static int outlineColor(ClientLevel level, BlockPos pos, BlockState state) {
        var config = GTPMConfigHolder.INSTANCE.client.renderer;
        if (config.coloredMaterialBlockOutline) {
            var material = ChemicalHelper.getMaterialEntry(state.getBlock());
            if (!material.isEmpty()) return ARGB.color(102, material.material().getMaterialRGB());
        }
        var entity = level.getBlockEntity(pos);
        if (config.coloredTieredMachineOutline) {
            if (entity instanceof SteamMachine steam) {
                return ARGB.color(102, steam.isHighPressure() ? GTValues.VC_HP_STEAM : GTValues.VC_LP_STEAM);
            }
            if (entity instanceof ITieredMachine tiered) return ARGB.color(102, GTValues.VCM[tiered.getTier()]);
        }
        if (config.coloredWireOutline && entity instanceof IPipeNode<?, ?> pipe) {
            var frame = pipe.getFrameMaterial();
            if (!frame.isNull()) return ARGB.color(102, frame.getMaterialRGB());
            if (pipe instanceof CableBlockEntity cable) {
                return ARGB.color(102, GTValues.VCM[GTUtil.getTierByVoltage(cable.getNodeData().getVoltage())]);
            }
            if (state.getBlock() instanceof MaterialPipeBlock<?, ?, ?> materialPipe) {
                return ARGB.color(102, materialPipe.material.getMaterialRGB());
            }
        }
        return 0;
    }

    private record Outline(BlockPos pos, VoxelShape shape, int color, boolean translucent, boolean material) {

        private void draw(PoseStack pose, VertexConsumer lines, Vec3 camera, int argb, float width) {
            ShapeRenderer.renderShape(pose, lines, shape, pos.getX() - camera.x(), pos.getY() - camera.y(),
                    pos.getZ() - camera.z(), argb, width);
        }
    }
}
