package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.multiblock.ConstructionQueue;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine.StructureCheckStatus;
import com.modularmc.gtpm.api.multiblock.index.ChunkStructureAccess;
import com.modularmc.gtpm.api.multiblock.index.ChunkStructureIndex;
import com.modularmc.gtpm.api.multiblock.index.StructureSearchIndex;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternCheckSession;
import com.modularmc.gtpm.api.multiblock.scheduling.FormationCheckQueue;
import com.modularmc.gtpm.api.multiblock.scheduling.FormationExecutors;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import it.unimi.dsi.fastutil.objects.ReferenceSets;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.Executor;

public class MultiblockWorldSavedData extends SavedData {

    public static MultiblockWorldSavedData getOrCreate(ServerLevel serverLevel) {
        return serverLevel.getDataStorage().computeIfAbsent(
                new Factory<>(MultiblockWorldSavedData::new, MultiblockWorldSavedData::new),
                "gtceu_multiblock");
    }

    /**
     * Store all formed multiblocks' structure info
     */
    public final Object2ObjectOpenHashMap<StructureMappingKey, MultiblockState> mapping;
    /**
     * Chunk pos mapping.
     */
    public final Object2ObjectOpenHashMap<ChunkPos, ReferenceSet<MultiblockState>> chunkPosMapping;
    private final Reference2ObjectOpenHashMap<MultiblockState, LongOpenHashSet> indexedPositions = new Reference2ObjectOpenHashMap<>();
    private final Reference2ObjectOpenHashMap<MultiblockState, Long2ObjectOpenHashMap<IntOpenHashSet>> indexedChunks = new Reference2ObjectOpenHashMap<>();
    private final Reference2ObjectLinkedOpenHashMap<MultiblockState, LongOpenHashSet> changedPositions = new Reference2ObjectLinkedOpenHashMap<>();
    private final ReferenceOpenHashSet<MultiblockControllerMachine> controllers = new ReferenceOpenHashSet<>();
    private final StructureSearchIndex searchRegions = new StructureSearchIndex();
    private final Reference2ObjectOpenHashMap<MultiblockState, PendingPatternCheck> scheduledChecks = new Reference2ObjectOpenHashMap<>();
    private final Reference2IntOpenHashMap<MultiblockState> retryDelays = new Reference2IntOpenHashMap<>();
    private long patternGeneration = StructurePatternRegistry.generation();
    private final FormationCheckQueue<PendingPatternCheck> pendingChecks = new FormationCheckQueue<>();
    private @Nullable MultiblockState invalidatingCheck;

    private MultiblockWorldSavedData() {
        this.mapping = new Object2ObjectOpenHashMap<>();
        this.chunkPosMapping = new Object2ObjectOpenHashMap<>();
    }

    private MultiblockWorldSavedData(CompoundTag tag, HolderLookup.Provider provider) {
        this();
    }

    public ReferenceSet<MultiblockState> getControllersInChunk(ChunkPos chunkPos) {
        return chunkPosMapping.getOrDefault(chunkPos, ReferenceSets.emptySet());
    }

    public void addMapping(MultiblockState state) {
        if (indexedPositions.get(state) == state.cache) return;
        removeMapping(state);
        this.mapping.put(StructureMappingKey.from(state), state);
        LongOpenHashSet positions = state.cache;
        positions.add(state.controllerPos.asLong());
        indexedPositions.put(state, positions);
        Long2ObjectOpenHashMap<IntOpenHashSet> chunks = new Long2ObjectOpenHashMap<>();
        indexedChunks.put(state, chunks);
        var iterator = positions.iterator();
        while (iterator.hasNext()) indexPosition(chunks, iterator.nextLong());
        state.forEachReadPosition(position -> indexPosition(chunks, position));
        for (var entry : chunks.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            ChunkPos chunkPos = new ChunkPos(key);
            chunkPosMapping.computeIfAbsent(chunkPos, ignored -> new ReferenceOpenHashSet<>()).add(state);
            var chunk = state.world.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null) {
                ChunkStructureIndex index = ((ChunkStructureAccess) chunk).gtceu$createStructureIndex();
                var localPositions = entry.getValue().iterator();
                while (localPositions.hasNext()) index.add(localPositions.nextInt(), state);
            }
        }
    }

    private static void indexPosition(Long2ObjectOpenHashMap<IntOpenHashSet> chunks, long position) {
        long key = ChunkPos.asLong(BlockPos.getX(position) >> 4, BlockPos.getZ(position) >> 4);
        chunks.computeIfAbsent(key, ignored -> new IntOpenHashSet()).add(ChunkStructureIndex.localPosition(position));
    }

    public void removeMapping(MultiblockState state) {
        this.mapping.remove(StructureMappingKey.from(state), state);
        searchRegions.remove(state);
        indexedPositions.remove(state);
        Long2ObjectOpenHashMap<IntOpenHashSet> chunks = indexedChunks.remove(state);
        if (chunks == null) return;
        for (var entry : chunks.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            var chunk = state.world.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null) {
                var index = ((ChunkStructureAccess) chunk).gtceu$getStructureIndex();
                if (index != null) {
                    var localPositions = entry.getValue().iterator();
                    while (localPositions.hasNext()) index.remove(localPositions.nextInt(), state);
                }
            }
            ChunkPos chunkPos = new ChunkPos(key);
            ReferenceSet<MultiblockState> structures = chunkPosMapping.get(chunkPos);
            if (structures != null) {
                structures.remove(state);
                if (structures.isEmpty()) chunkPosMapping.remove(chunkPos);
            }
        }
    }

    public void queueChangedPosition(MultiblockState state, long position) {
        LongOpenHashSet positions = changedPositions.computeIfAbsent(state, k -> new LongOpenHashSet());
        if (positions.add(position)) state.recordChange();
    }

    public void onChunkPositionChanged(BlockPos position) {
        searchRegions.changed(position, this);
    }

    public void queueSearchPosition(MultiblockState state, long position) {
        if (position == state.controllerPos.asLong()) {
            queueChangedPosition(state, position);
            return;
        }
        PendingPatternCheck pending = scheduledChecks.get(state);
        // A pending full search will run if construction is interrupted. The search radius can be much
        // larger than the selected layout. Its unrelated changes must not invalidate the exact check.
        // The chunk index still notifies all read positions and previously confirmed blocks directly.
        if (pending != null && state.lastController != null &&
                ConstructionQueue.isBuilding(state.lastController, state.getStructureName()) &&
                !state.lastController.isStructureFormed(state.getStructureName()))
            return;
        if (pending != null && pending.session != null && state.getMatchCache() == null &&
                !pending.session.getState().hasReadPosition(position))
            return;
        queueChangedPosition(state, position);
    }

    public void onStructureInvalidated(MultiblockState state, MultiblockControllerMachine controller) {
        removeMapping(state);
        if (state != invalidatingCheck && state.world.getBlockEntity(state.controllerPos) == controller &&
                !controller.isRemoved()) {
            registerController(controller);
            requestPatternCheck(state);
        }
    }

    /** Synchronous construction and automatic checks publish through the same registration boundary. */
    public void onStructureFormed(MultiblockState state, MultiblockControllerMachine controller) {
        if (state.getStructureName().equals(MultiblockControllerMachine.DEFAULT_STRUCTURE))
            controller.setStructureCheckStatus(StructureCheckStatus.IDLE);
        clearPendingCheck(state);
        addMapping(state);
        searchRegions.remove(state);
        if (!hasPendingStructureSearch(controller)) controllers.remove(controller);
        if (!controller.getPattern(state.getStructureName()).isEventDriven())
            schedulePatternCheck(state, state.world.getGameTime() + 200);
    }

    /**
     * Called on the level thread after an exact terminal check published only missing hatch diagnostics.
     * The indexed shell remains unformed and responds to subsequent edits. Only searches for the old
     * contents are obsolete. Patterns that depend on polling retain their normal retry.
     */
    public void onShellBuilt(MultiblockState state, MultiblockControllerMachine controller) {
        clearPendingCheck(state);
        var pattern = controller.getPattern(state.getStructureName());
        if (!pattern.isEventDriven()) {
            searchRegions.add(state, pattern.getSearchRadius());
            schedulePatternCheck(state, state.world.getGameTime() + 20);
        }
    }

    private void clearPendingCheck(MultiblockState state) {
        PendingPatternCheck pending = scheduledChecks.remove(state);
        if (pending != null) {
            pendingChecks.remove(pending);
            pending.cancel();
        }
        changedPositions.remove(state);
        retryDelays.removeInt(state);
    }

    public void queuePatternCheck(MultiblockState state) {
        if (!scheduledChecks.containsKey(state)) {
            PendingPatternCheck pending = new PendingPatternCheck(state, retryDelays.getOrDefault(state, 20));
            schedulePatternCheck(pending, state.world.getGameTime());
        }
    }

    public void requestPatternCheck(MultiblockState state) {
        schedulePatternCheck(preparePatternCheck(state, LongSets.EMPTY_SET), state.world.getGameTime());
    }

    /** Replaces any in-flight work with a complete fresh check at the front of both scheduling lanes. */
    public void recheckPatternFirst(MultiblockState state) {
        PendingPatternCheck pending = preparePatternCheck(state, LongSets.EMPTY_SET);
        pending.executor = FormationExecutors.get(state.world.getServer()).getFormation().firstExecutor();
        pendingChecks.registerFirst(pending, state.world.getGameTime());
        scheduledChecks.put(state, pending);
    }

    private PendingPatternCheck preparePatternCheck(MultiblockState state, LongSet positions) {
        PendingPatternCheck pending = scheduledChecks.get(state);
        if (pending == null) pending = new PendingPatternCheck(state, 20);
        pending.cancel();
        pending.delay = 20;
        pending.changes.addAll(positions);
        if (positions.isEmpty()) pending.fullCheck = true;
        retryDelays.removeInt(state);
        return pending;
    }

    public void rebuildChunkIndex(LevelChunk chunk) {
        ReferenceSet<MultiblockState> structures = chunkPosMapping.get(chunk.getPos());
        if (structures == null) return;
        ChunkStructureIndex index = ((ChunkStructureAccess) chunk).gtceu$createStructureIndex();
        for (MultiblockState state : structures) {
            IntOpenHashSet positions = indexedChunks.get(state).get(chunk.getPos().toLong());
            var iterator = positions.iterator();
            while (iterator.hasNext()) index.add(iterator.nextInt(), state);
            requestPatternCheck(state);
        }
    }

    public void clearChunkIndex(LevelChunk chunk) {
        ChunkStructureIndex index = ((ChunkStructureAccess) chunk).gtceu$getStructureIndex();
        if (index != null) index.clear();
        for (MultiblockState state : getControllersInChunk(chunk.getPos())) {
            state.setError(MultiblockState.UNLOAD_ERROR);
            requestPatternCheck(state);
        }
    }

    /**
     * Background executors only prepare candidates. All live state and controller commits belong to the level thread.
     */
    public void tickFormationChecks(ServerLevel level) {
        if (!level.getServer().isSameThread())
            throw new IllegalStateException("Formation checks require the server thread");
        long generation = StructurePatternRegistry.generation();
        if (generation != patternGeneration) {
            patternGeneration = generation;
            for (MultiblockState state : mapping.values()) requestPatternCheck(state);
            for (MultiblockControllerMachine controller : controllers) {
                for (String structureName : controller.getDefinition().getStructureNames()) {
                    MultiblockState state = controller.getMultiblockState(structureName);
                    if (!controller.isStructureFormed(structureName)) {
                        searchRegions.add(state, controller.getPattern(structureName).getSearchRadius());
                    }
                    requestPatternCheck(state);
                }
            }
        }

        int changes = changedPositions.size();
        for (int index = 0; index < changes && !changedPositions.isEmpty(); index++) {
            MultiblockState state = changedPositions.firstKey();
            LongOpenHashSet positions = changedPositions.remove(state);
            if (!indexedPositions.containsKey(state) && !searchRegions.contains(state)) continue;
            MultiblockControllerMachine controller = state.lastController;
            if (controller != null && positions.contains(state.controllerPos.asLong()) &&
                    level.getBlockEntity(state.controllerPos) != controller) {
                controller.invalidateAllStructures();
                unregisterController(controller);
                continue;
            }
            if (state.getController() != null)
                schedulePatternCheck(preparePatternCheck(state, positions), level.getGameTime());
        }
        for (PendingPatternCheck pending : pendingChecks.pollDue(level.getGameTime())) {
            if (scheduledChecks.get(pending.getState()) != pending) continue;
            scheduledChecks.remove(pending.getState());
            checkPattern(pending, level);
        }
    }

    private void checkPattern(PendingPatternCheck pending, ServerLevel level) {
        MultiblockState state = pending.getState();
        LongOpenHashSet queuedChanges = changedPositions.remove(state);
        if (queuedChanges != null) {
            pending.changes.addAll(queuedChanges);
            pending.cancel();
        }
        MultiblockControllerMachine controller = state.getController();
        if (controller == null) {
            pending.cancel();
            return;
        }
        try {
            String structureName = state.getStructureName();
            // The terminal performs an exact check after placement. Keep one pending search for
            // interruptions and partial builds, without repeatedly matching an unfinished shell.
            if (ConstructionQueue.isBuilding(controller, structureName) &&
                    !controller.isStructureFormed(structureName)) {
                pending.cancel();
                pending.fullCheck = true;
                pending.changes.clear();
                schedulePatternCheck(pending, level.getGameTime() + 1);
                return;
            }
            MultiBlockPattern pattern = controller.getPattern(structureName);
            long generation = StructurePatternRegistry.generation();
            if (pending.session != null && !pending.session.isSourceCurrent()) {
                pending.fullCheck = true;
                pending.cancel();
            }
            if (pending.session == null || pending.pattern != pattern || pending.generation != generation) {
                if (pending.session != null) pending.cancel();
                pending.pattern = pattern;
                pending.generation = generation;
                if (structureName.equals(MultiblockControllerMachine.DEFAULT_STRUCTURE))
                    controller.setStructureCheckStatus(StructureCheckStatus.CHECKING);
                if (pending.executor == null)
                    pending.executor = FormationExecutors.get(level.getServer()).getFormation().executor();
                pending.session = pending.fullCheck ? pattern.beginCheck(state) :
                        pattern.beginCheck(state, pending.changes);
            }
            PatternCheckSession session = pending.session;
            if (!session.advance(pending.executor)) {
                schedulePatternCheck(pending, level.getGameTime() + 1);
                return;
            }
            if (generation != StructurePatternRegistry.generation() ||
                    controller.getPattern(structureName) != pattern ||
                    session.getState().lastController != state.getController() ||
                    !session.isSourceCurrent()) {
                requestPatternCheck(state);
                return;
            }
            boolean accepted;
            invalidatingCheck = state;
            try {
                accepted = controller.commitStructure(session.getState(), session.matched());
            } finally {
                invalidatingCheck = null;
            }
            if (!accepted) {
                if (!pattern.isEventDriven() || session.matched()) {
                    searchRegions.add(state, pattern.getSearchRadius());
                    scheduleRetry(pending, level.getGameTime());
                }
                return;
            }
            searchRegions.remove(state);
            retryDelays.removeInt(state);
            if (!hasPendingStructureSearch(controller)) {
                controllers.remove(controller);
            }
            if (!pattern.isEventDriven()) schedulePatternCheck(state, level.getGameTime() + 200);
        } catch (RuntimeException exception) {
            if (state.getStructureName().equals(MultiblockControllerMachine.DEFAULT_STRUCTURE))
                controller.setStructureCheckStatus(StructureCheckStatus.IDLE);
            GTPM.LOGGER.error("Error while assembling multiblock {} at {}", controller, state.controllerPos,
                    exception);
            scheduleRetry(pending, level.getGameTime());
        } finally {
            if (scheduledChecks.get(state) != pending) pending.cancel();
        }
    }

    private void scheduleRetry(PendingPatternCheck pending, long currentTick) {
        MultiblockState state = pending.getState();
        int delay = pending.getDelay();
        pending.delay = Math.min(200, delay * 2);
        pending.cancel();
        pending.fullCheck = true;
        pending.changes.clear();
        retryDelays.put(state, pending.delay);
        schedulePatternCheck(pending, currentTick + delay);
    }

    private void schedulePatternCheck(PendingPatternCheck pending, long dueTick) {
        PendingPatternCheck current = scheduledChecks.get(pending.getState());
        if (current != null && current != pending && current.dueTick() <= dueTick) return;
        if (current != null && current != pending) {
            pendingChecks.remove(current);
            pending.changes.addAll(current.changes);
            current.cancel();
        }
        pendingChecks.register(pending, dueTick);
        scheduledChecks.put(pending.getState(), pending);
    }

    private void schedulePatternCheck(MultiblockState state, long dueTick) {
        PendingPatternCheck pending = scheduledChecks.get(state);
        if (pending != null && pending.dueTick() <= dueTick) return;
        if (pending == null) pending = new PendingPatternCheck(state, retryDelays.getOrDefault(state, 20));
        pending.fullCheck = true;
        schedulePatternCheck(pending, dueTick);
    }

    private static boolean hasPendingStructureSearch(MultiblockControllerMachine controller) {
        for (String structureName : controller.getDefinition().getStructureNames()) {
            MultiblockState state = controller.getMultiblockState(structureName);
            if (state.hasError() || !controller.isStructureFormed(structureName)) return true;
        }
        return false;
    }

    @NotNull
    @Override
    public CompoundTag save(@NotNull CompoundTag compound, HolderLookup.Provider provider) {
        return compound;
    }

    /** Registers a loaded controller's named structures for changes and pending searches. */
    public void registerController(MultiblockControllerMachine controller) {
        controllers.add(controller);
        for (String structureName : controller.getDefinition().getStructureNames()) {
            MultiblockState state = controller.getMultiblockState(structureName);
            state.lastController = controller;
            if (state.hasError() || !controller.isStructureFormed(structureName)) {
                searchRegions.add(state, controller.getPattern(structureName).getSearchRadius());
                queuePatternCheck(state);
            }
        }
    }

    /** Cancels a controller's checks and releases all its subscriptions before unload or replacement. */
    public void unregisterController(MultiblockControllerMachine controller) {
        controllers.remove(controller);
        for (String structureName : controller.getDefinition().getStructureNames()) {
            MultiblockState state = controller.getMultiblockState(structureName);
            clearPendingCheck(state);
            searchRegions.remove(state);
            removeMapping(state);
        }
    }

    public void clear() {
        controllers.clear();
        changedPositions.clear();
        for (PendingPatternCheck pending : scheduledChecks.values()) pending.cancel();
        scheduledChecks.clear();
        pendingChecks.clear();
        retryDelays.clear();
        searchRegions.clear();
        mapping.clear();
        chunkPosMapping.clear();
        indexedPositions.clear();
        indexedChunks.clear();
    }

    public record StructureMappingKey(BlockPos controllerPos, String structureName) {

        public static StructureMappingKey from(MultiblockState state) {
            return new StructureMappingKey(state.controllerPos, state.getStructureName());
        }
    }

    private static final class PendingPatternCheck extends FormationCheckQueue.Entry {

        @Getter
        private final MultiblockState state;
        @Getter
        private int delay;
        private boolean fullCheck;
        private PatternCheckSession session;
        private Executor executor;
        private MultiBlockPattern pattern;
        private long generation;
        private final LongOpenHashSet changes = new LongOpenHashSet();

        private PendingPatternCheck(MultiblockState state, int delay) {
            this.state = state;
            this.delay = delay;
        }

        private void cancel() {
            if (session != null) session.close();
            session = null;
        }
    }
}
