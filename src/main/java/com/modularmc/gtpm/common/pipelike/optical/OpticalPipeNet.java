package com.modularmc.gtpm.common.pipelike.optical;

import com.modularmc.gtpm.api.pipenet.Node;
import com.modularmc.gtpm.api.pipenet.PipeNet;
import com.modularmc.gtpm.common.blockentity.OpticalPipeBlockEntity;
import com.modularmc.gtpm.common.computation.ComputationNetworkManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public class OpticalPipeNet extends PipeNet<OpticalPipeProperties> {

    private record Endpoint(BlockPos pos, Direction side) {}

    private final LevelOpticalPipeNet optical;
    private long nextActivity;
    private final Object2ObjectOpenHashMap<Endpoint, OpticalRoutePath> routes = new Object2ObjectOpenHashMap<>();

    public static @Nullable OpticalRoutePath route(ServerLevel level, BlockPos pipePos, Direction side) {
        if (!level.hasChunk(SectionPos.blockToSectionCoord(pipePos.getX()),
                SectionPos.blockToSectionCoord(pipePos.getZ())) ||
                !(level.getBlockEntity(pipePos) instanceof OpticalPipeBlockEntity pipe) ||
                !pipe.isConnected(side))
            return null;
        var net = pipe.getOpticalPipeNet();
        return net == null ? null : net.getNetData(pipePos, side);
    }

    public OpticalPipeNet(LevelOpticalPipeNet world) {
        super(world);
        optical = world;
    }

    /** The visual pulse lasts 100 ticks, so repeated lookups do not rescan a lit cable. */
    public void indicateActivity() {
        var level = getLevel();
        if (level.getGameTime() < nextActivity) return;
        nextActivity = level.getGameTime() + 100;
        for (var pos : getAllNodes().keySet()) {
            if (level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ())) &&
                    level.getBlockEntity(pos) instanceof OpticalPipeBlockEntity pipe) {
                pipe.setActive(true, 100);
            }
        }
    }

    @Nullable
    public OpticalRoutePath getNetData(BlockPos pipePos, Direction facing) {
        var source = new Endpoint(pipePos, facing);
        var path = routes.get(source);
        if (path != null) return path;
        path = OpticalNetWalker.createNetData(this, pipePos, facing);
        if (path == null || path == OpticalNetWalker.FAILED_MARKER) return null;
        routes.put(source, path);
        return path;
    }

    @Override
    protected void onNodeConnectionsUpdate() {
        super.onNodeConnectionsUpdate();
        onPipeConnectionsUpdate();
    }

    @Override
    public void onNeighbourUpdate(BlockPos fromPos) {
        onPipeConnectionsUpdate();
    }

    @Override
    public void onPipeConnectionsUpdate() {
        routes.clear();
        optical.invalidateResearch();
        ComputationNetworkManager.get(getLevel()).markTopologyDirty();
    }

    @Override
    protected void transferNodeData(Map<BlockPos, Node<OpticalPipeProperties>> transferredNodes,
                                    PipeNet<OpticalPipeProperties> parentNet) {
        super.transferNodeData(transferredNodes, parentNet);
        onPipeConnectionsUpdate();
        parentNet.onPipeConnectionsUpdate();
    }

    @Override
    protected DataComponentMap writeNodeData(OpticalPipeProperties nodeData) {
        return DataComponentMap.EMPTY;
    }

    @Override
    protected OpticalPipeProperties readNodeData(DataComponentMap components) {
        return OpticalPipeProperties.INSTANCE;
    }
}
