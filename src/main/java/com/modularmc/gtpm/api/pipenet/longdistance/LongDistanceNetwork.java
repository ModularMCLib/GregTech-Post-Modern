package com.modularmc.gtpm.api.pipenet.longdistance;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData;
import com.modularmc.gtpm.utils.GTUtil;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.saveddata.SavedDataType;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

public class LongDistanceNetwork {

    static {
        FieldCodecs.registerContextual(LongDistanceNetwork.class, (ContextualFieldCodec<LongDistanceNetwork>) context ->
                WorldData.NetworkData.CODEC.xmap(entry -> entry.restore((WorldData) context.holder()), WorldData.NetworkData::new));
    }

    // all pipes and endpoints in this net
    private final ObjectOpenHashSet<BlockPos> longDistancePipeBlocks = new ObjectOpenHashSet<>();
    @Getter
    private final LongDistancePipeType pipeType;
    private final WorldData world;
    // stores all connected endpoints, but only the first two are being used
    private final List<ILDEndpoint> endpoints = new ArrayList<>();
    private final ObjectOpenHashSet<BlockPos> unloadedEndpoints = new ObjectOpenHashSet<>();
    private int activeInputIndex = -1, activeOutputIndex = -1;

    protected LongDistanceNetwork(LongDistancePipeType pipeType, WorldData world) {
        this.pipeType = pipeType;
        this.world = world;
    }

    @Nullable
    public static LongDistanceNetwork get(LevelAccessor world, BlockPos pos) {
        var data = WorldData.get(world);
        return data == null ? null : data.getNetwork(pos);
    }

    /**
     * Calculates one or more networks based on the given starting points.
     * For this it will start a new thread to keep the main thread free.
     */
    protected void recalculateNetwork(Collection<BlockPos> starts) {
        invalidateNetwork(true);
        // start a new thread where all given starting points are being walked
        new NetworkBuilder(world, this, starts).start();
    }

    /**
     * Called from the {@link NetworkBuilder} to set the gathered data
     */
    protected void setData(Collection<BlockPos> pipes, List<ILDEndpoint> endpoints) {
        invalidateEndpoints();
        this.longDistancePipeBlocks.clear();
        this.longDistancePipeBlocks.addAll(pipes);
        this.endpoints.clear();
        this.unloadedEndpoints.clear();
        this.endpoints.addAll(endpoints);
        if (this.longDistancePipeBlocks.isEmpty()) {
            invalidateNetwork(false);
            return;
        }
        for (BlockPos pos : this.longDistancePipeBlocks) {
            this.world.putNetwork(pos, this);
        }
    }

    /**
     * Removes the pipe at the given position and recalculates all neighbour positions if necessary
     */
    public void onRemovePipe(BlockPos pos) {
        // remove the network from that pos
        this.longDistancePipeBlocks.remove(pos);
        this.unloadedEndpoints.remove(pos);
        this.world.removeNetwork(pos);
        if (this.longDistancePipeBlocks.isEmpty()) {
            invalidateNetwork(false);
            return;
        }
        // find amount of neighbour networks
        List<BlockPos> neighbours = new ArrayList<>();
        BlockPos.MutableBlockPos offsetPos = new BlockPos.MutableBlockPos();
        for (Direction facing : GTUtil.DIRECTIONS) {
            offsetPos.set(pos).move(facing);
            LongDistanceNetwork network = world.getNetwork(offsetPos);
            if (network == this) {
                neighbours.add(offsetPos.immutable());
            }
        }
        if (neighbours.size() > 1) {
            // the pipe had more than 1 neighbour
            // the network might need to be recalculated for each neighbour
            recalculateNetwork(neighbours);
        }
    }

    private void addEndpoint(ILDEndpoint endpoint) {
        unloadedEndpoints.remove(endpoint.getBlockPos());
        if (!this.endpoints.contains(endpoint)) {
            this.endpoints.add(endpoint);
        }
    }

    public void onRemoveEndpoint(ILDEndpoint endpoint) {
        // invalidate all linked endpoints
        endpoint.invalidateLink();
        if (this.endpoints.remove(endpoint)) {
            invalidateEndpoints();
        }
        onRemovePipe(endpoint.getBlockPos());
    }

    /**
     * Adds a new pipe to the network
     */
    public void onPlacePipe(BlockPos pos) {
        this.longDistancePipeBlocks.add(pos);
        this.world.putNetwork(pos, this);
    }

    /**
     * Adds a new endpoint to the network
     */
    public void onPlaceEndpoint(ILDEndpoint endpoint) {
        addEndpoint(endpoint);
        this.longDistancePipeBlocks.add(endpoint.getBlockPos());
        this.world.putNetwork(endpoint.getBlockPos(), this);
    }

    /**
     * Merge a network into this network
     */
    protected void mergePipeNet(LongDistanceNetwork network) {
        if (getPipeType() != network.getPipeType()) {
            throw new IllegalStateException("Can't merge unequal pipe types, " + getPipeType().getName() + " and " +
                    network.getPipeType().getName() + " !");
        }
        for (BlockPos pos : network.longDistancePipeBlocks) {
            this.world.putNetwork(pos, this);
            this.longDistancePipeBlocks.add(pos);
        }
        unloadedEndpoints.addAll(network.unloadedEndpoints);
        network.endpoints.forEach(this::addEndpoint);
        for (ILDEndpoint endpoint1 : this.endpoints) {
            endpoint1.invalidateLink();
        }
        network.invalidateNetwork(false);
    }

    /**
     * invalidate this network
     */
    protected void invalidateNetwork(boolean removeFromWorld) {
        if (removeFromWorld) {
            for (BlockPos pos : this.longDistancePipeBlocks) {
                this.world.removeNetwork(pos);
            }
        }
        this.longDistancePipeBlocks.clear();
        this.unloadedEndpoints.clear();
        this.world.networkList.remove(this);
        invalidateEndpoints();
        this.endpoints.clear();
    }

    public void invalidateEndpoints() {
        this.activeInputIndex = -1;
        this.activeOutputIndex = -1;
        for (ILDEndpoint endpoint : this.endpoints) {
            endpoint.invalidateLink();
        }
    }

    /**
     * Finds the first other endpoint for the given endpoint connected to this network.
     *
     * @param endpoint endpoint to find another endpoint for
     * @return other endpoint or null if none is found
     */
    @Nullable
    public ILDEndpoint getOtherEndpoint(ILDEndpoint endpoint) {
        // return null for invalid network configurations
        if (!isValid() || (!endpoint.isInput() && !endpoint.isOutput())) return null;

        // check if endpoint really exists in this network
        int thisIndex = this.endpoints.indexOf(endpoint);
        if (thisIndex < 0) {
            // endpoint not found in this network, something is wrong, recalculate network
            recalculateNetwork(Collections.singleton(endpoint.getBlockPos()));
            return null;
        }

        if (isIOIndexInvalid()) {
            // current endpoint indexes are invalid
            invalidateEndpoints();
        } else if (this.activeInputIndex >= 0) {
            // there is an active input and output endpoint
            ILDEndpoint in = this.endpoints.get(this.activeInputIndex);
            ILDEndpoint out = this.endpoints.get(this.activeOutputIndex);
            if (!this.pipeType.satisfiesMinLength(in, out)) {
                invalidateEndpoints();
                return getOtherEndpoint(endpoint);
            }
            if (in == endpoint) {
                if (!endpoint.isInput()) throw new IllegalStateException("Other endpoint from input was itself");
                // given endpoint is the current input, and therefore we return the output
                return out;
            }
            if (out == endpoint) {
                if (!endpoint.isOutput()) throw new IllegalStateException("Other endpoint from output was itself");
                // given endpoint is the current output, and therefore we return the input
                return in;
            }
            return null;
        }

        // find a valid endpoint in this net
        int otherIndex = find(endpoint);
        if (otherIndex >= 0) {
            // found other endpoint
            ILDEndpoint other = this.endpoints.get(otherIndex);
            // set active endpoints
            this.activeOutputIndex = endpoint.isOutput() ? thisIndex : otherIndex;
            this.activeInputIndex = endpoint.isInput() ? thisIndex : otherIndex;
            return other;
        }
        return null;
    }

    private int find(ILDEndpoint endpoint) {
        for (int i = 0; i < this.endpoints.size(); i++) {
            ILDEndpoint other = this.endpoints.get(i);
            if (other.isRemoved()) {
                other.invalidateLink();
                this.endpoints.remove(i--);
                continue;
            }
            if (endpoint != other &&
                    (other.isOutput() || other.isInput()) &&
                    other.isInput() != endpoint.isInput() &&
                    this.pipeType.satisfiesMinLength(endpoint, other)) {
                // found valid endpoint with minimum distance
                return i;
            }
        }
        return -1;
    }

    public boolean isIOIndexInvalid() {
        return (this.activeInputIndex >= 0 && this.activeInputIndex >= this.endpoints.size()) ||
                (this.activeOutputIndex >= 0 && this.activeOutputIndex >= this.endpoints.size()) ||
                this.activeInputIndex < 0 != this.activeOutputIndex < 0;
    }

    public ILDEndpoint getActiveInputIndex() {
        return this.activeInputIndex >= 0 ? this.endpoints.get(this.activeInputIndex) : null;
    }

    public ILDEndpoint getActiveOutputIndex() {
        return this.activeOutputIndex >= 0 ? this.endpoints.get(this.activeOutputIndex) : null;
    }

    /**
     * @return the total amount of connected and valid ld pipe blocks and endpoints
     */
    public int getTotalSize() {
        return this.longDistancePipeBlocks.size();
    }

    /**
     * @return the total amount of connected and valid endpoints
     */
    public int getEndpointAmount() {
        return this.endpoints.size();
    }

    /**
     * @return the total amount of connected and valid ld pipe blocks
     */
    public int getPipeAmount() {
        return getTotalSize() - getEndpointAmount();
    }

    /**
     * @return if this network has more than one valid endpoint
     */
    public boolean isValid() {
        return getEndpointAmount() > 1;
    }

    /**
     * Stores all pipe data for a world/dimension
     */
    public static class WorldData extends ManagedSavedData {

        // A chunk pos to block pos to network map map
        private final Long2ObjectMap<Object2ObjectMap<BlockPos, LongDistanceNetwork>> networks = new Long2ObjectOpenHashMap<>();
        // All existing networks in this world
        @SaveField
        private final ObjectOpenHashSet<LongDistanceNetwork> networkList = new ObjectOpenHashSet<>();
        private final WeakReference<LevelAccessor> worldRef;

        private static final SavedDataType<WorldData> TYPE = levelType(GTPM.id("gtceu_long_dist_pipe"), WorldData::new);

        private WorldData(ServerLevel level) {
            worldRef = new WeakReference<>(level);
        }

        public static @Nullable WorldData get(LevelAccessor level) {
            return level instanceof ServerLevel serverLevel ? serverLevel.getDataStorage().computeIfAbsent(TYPE) : null;
        }

        private static long getChunkPos(BlockPos pos) {
            return ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
        }

        public LongDistanceNetwork getNetwork(BlockPos pos) {
            return this.networks.getOrDefault(getChunkPos(pos), Object2ObjectMaps.emptyMap()).get(pos);
        }

        private void putNetwork(BlockPos pos, LongDistanceNetwork network) {
            indexNetwork(pos, network);
            networkList.add(network);
            setDirty();
        }

        private void indexNetwork(BlockPos pos, LongDistanceNetwork network) {
            long chunkPos = getChunkPos(pos);
            Object2ObjectMap<BlockPos, LongDistanceNetwork> chunkNetworks = this.networks.get(chunkPos);
            if (chunkNetworks == null) {
                chunkNetworks = new Object2ObjectOpenHashMap<>();
                this.networks.put(chunkPos, chunkNetworks);
            }
            chunkNetworks.put(pos, network);
        }

        private void removeNetwork(BlockPos pos) {
            long chunkPos = getChunkPos(pos);
            Object2ObjectMap<BlockPos, LongDistanceNetwork> chunkNetworks = this.networks.get(chunkPos);
            if (chunkNetworks != null) {
                chunkNetworks.remove(pos);
                if (chunkNetworks.isEmpty()) {
                    this.networks.remove(chunkPos);
                }
            }
            this.setDirty();
        }

        private record NetworkData(LongDistancePipeType type, int input, int output,
                                   List<BlockPos> pipes, List<BlockPos> endpoints) {

            private static final Codec<List<BlockPos>> POSITIONS = Codec.LONG.xmap(BlockPos::of, BlockPos::asLong).listOf();
            private static final Codec<NetworkData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    ExtraCodecs.idResolverCodec(Codec.STRING, LongDistancePipeType::getPipeType, LongDistancePipeType::getName)
                            .fieldOf("type").forGetter(NetworkData::type),
                    Codec.INT.fieldOf("in").forGetter(NetworkData::input),
                    Codec.INT.fieldOf("out").forGetter(NetworkData::output),
                    POSITIONS.fieldOf("pipes").forGetter(NetworkData::pipes),
                    POSITIONS.fieldOf("endpoints").forGetter(NetworkData::endpoints)
            ).apply(instance, NetworkData::new));

            private NetworkData(LongDistanceNetwork network) {
                this(network.pipeType, network.activeInputIndex, network.activeOutputIndex,
                        List.copyOf(network.longDistancePipeBlocks),
                        Stream.concat(network.endpoints.stream().map(ILDEndpoint::getBlockPos),
                                network.unloadedEndpoints.stream()).toList());
            }

            private LongDistanceNetwork restore(WorldData data) {
                var level = data.getWorld();
                var network = type.createNetwork(data);
                network.longDistancePipeBlocks.addAll(pipes);
                pipes.forEach(pos -> data.indexNetwork(pos, network));
                for (BlockPos pos : endpoints) {
                    if (!level.hasChunkAt(pos)) {
                        network.unloadedEndpoints.add(pos);
                    } else {
                        var endpoint = ILDEndpoint.tryGet(level, pos);
                        if (endpoint != null) network.addEndpoint(endpoint);
                    }
                }
                if (network.endpoints.size() == endpoints.size()) {
                    network.activeInputIndex = input;
                    network.activeOutputIndex = output;
                    if (network.isIOIndexInvalid()) network.invalidateEndpoints();
                }
                return network;
            }
        }

        public LevelAccessor getWorld() {
            return this.worldRef.get();
        }
    }
}
