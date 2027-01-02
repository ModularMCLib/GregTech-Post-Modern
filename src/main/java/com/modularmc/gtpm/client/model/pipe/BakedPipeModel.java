package com.modularmc.gtpm.client.model.pipe;

import com.modularmc.gtpm.api.blockentity.PipeBlockEntity;
import com.modularmc.gtpm.api.pipenet.Node;
import com.modularmc.gtpm.client.model.GTModelProperties;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** The null direction denotes the center, which can be omitted when all six connections are open. */
public record BakedPipeModel(Map<@Nullable Direction, BlockStateModel> parts, Map<Direction, BlockStateModel> restrictors)
        implements DynamicBlockStateModel {

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> output) {
        var data = level.getModelData(pos);
        var connected = data.get(GTModelProperties.PIPE_CONNECTION_MASK);
        var blocked = data.get(GTModelProperties.PIPE_BLOCKED_MASK);
        if (connected == null || connected != Node.ALL_OPENED) {
            parts.get(null).collectParts(level, pos, state, random, output);
        }
        if (connected == null) return;

        for (var dir : GTUtil.DIRECTIONS) {
            if (!PipeBlockEntity.isConnected(connected, dir)) continue;
            parts.get(dir).collectParts(level, pos, state, random, output);
            if (blocked != null && PipeBlockEntity.isFaceBlocked(blocked, dir)) {
                var restrictor = restrictors.get(dir);
                if (restrictor != null) restrictor.collectParts(level, pos, state, random, output);
            }
        }
        var attachments = data.get(GTModelProperties.ATTACHMENTS);
        if (attachments != null) output.add(new SimpleModelWrapper(attachments, true, particleMaterial()));
    }

    @Override
    public Material.Baked particleMaterial() {
        return parts.get(null).particleMaterial();
    }

    @Override
    public int materialFlags() {
        int flags = 0;
        for (var part : parts.values()) flags |= part.materialFlags();
        for (var restrictor : restrictors.values()) flags |= restrictor.materialFlags();
        return flags;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        var attachments = level.getModelData(pos).get(GTModelProperties.ATTACHMENTS);
        return materialFlags() | (attachments == null ? 0 : attachments.materialFlags());
    }
}
