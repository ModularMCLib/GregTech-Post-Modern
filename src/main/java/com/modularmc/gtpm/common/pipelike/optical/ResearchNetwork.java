package com.modularmc.gtpm.common.pipelike.optical;

import com.modularmc.gtpm.api.capability.IDataAccessMachine;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.blockentity.OpticalPipeBlockEntity;
import com.modularmc.gtpm.common.machine.multiblock.electric.research.DataBankMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.OpticalDataHatchMachine;

import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Server-side research routes, owned by the level's optical network. Resolve each interested machine once,
 * retaining live source hatches rather than copies of their recipes. Never follow another bank's query callback.
 */
@NullMarked
public final class ResearchNetwork {

    private final Reference2ObjectOpenHashMap<MetaMachine, Sources> routes = new Reference2ObjectOpenHashMap<>();

    public static boolean available(MetaMachine target, GTRecipeType type, ResourceLocation id) {
        if (!(target.getLevel() instanceof ServerLevel level)) return false;
        var network = LevelOpticalPipeNet.getOrCreate(level).research();
        var sources = network.routes.get(target);
        if (sources == null) {
            sources = new Sources(target);
            network.routes.put(target, sources);
        }
        return sources.contains(type, id);
    }

    /** Changes are visible immediately. Wake the affected recipe searches outside the bank's update callback. */
    public void invalidate(@Nullable DataBankMachine bank) {
        var it = routes.reference2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (bank != null && !entry.getValue().banks.contains(bank)) continue;
            var target = entry.getKey();
            it.remove();
            if (target instanceof IRecipeLogicMachine machine && !(target instanceof DataBankMachine)) {
                machine.getRecipeLogic().requestRecipeSearch();
            }
        }
    }

    private static final class Sources {

        private final ReferenceOpenHashSet<DataBankMachine> banks = new ReferenceOpenHashSet<>();
        private final ObjectArrayList<Source> hatches = new ObjectArrayList<>();

        private record Path(DataBankMachine bank, @Nullable OpticalPipeNet cable, @Nullable Path downstream) {}

        private record Source(IDataAccessMachine hatch, Path path) {}

        private Sources(MetaMachine target) {
            var queue = new ObjectArrayList<Path>();
            var seen = new ReferenceOpenHashSet<IDataAccessMachine>();
            if (target instanceof DataBankMachine bank) {
                banks.add(bank);
                queue.add(new Path(bank, null, null));
            } else if (target instanceof OpticalDataHatchMachine receiver) {
                upstream(receiver, queue, null);
            } else if (target instanceof MultiblockControllerMachine controller) {
                for (var part : controller.getParts()) {
                    if (part instanceof OpticalDataHatchMachine receiver && !receiver.isTransmitter()) {
                        upstream(receiver, queue, null);
                    }
                }
            }
            for (int i = 0; i < queue.size(); i++) {
                var path = queue.get(i);
                var bank = path.bank;
                // A stopped bank stays in the dependency set so restoring power wakes waiting machines.
                if (!bank.isFormed() || !bank.getWorkLogic().isWorking() || bank.isRemoved()) continue;
                for (var part : bank.getParts()) {
                    if (part instanceof OpticalDataHatchMachine optical) {
                        if (!optical.isTransmitter()) upstream(optical, queue, path);
                    } else if (part instanceof IDataAccessMachine source && seen.add(source)) {
                        hatches.add(new Source(source, path));
                    }
                }
            }
        }

        private void upstream(OpticalDataHatchMachine receiver, ObjectArrayList<Path> queue,
                              @Nullable Path downstream) {
            var level = (ServerLevel) receiver.getLevel();
            var side = receiver.getFrontFacing();
            var pos = receiver.getBlockPos().relative(side);
            if (!level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())))
                return;
            var neighbor = level.getBlockEntity(pos);
            OpticalPipeNet cable = null;
            OpticalDataHatchMachine sender;
            if (neighbor instanceof OpticalPipeBlockEntity pipe) {
                var route = OpticalPipeNet.route(level, pos, side.getOpposite());
                if (route == null || !(route.getDataHatch() instanceof OpticalDataHatchMachine hatch)) return;
                sender = hatch;
                cable = pipe.getOpticalPipeNet();
            } else
                if (neighbor instanceof OpticalDataHatchMachine hatch && hatch.getFrontFacing() == side.getOpposite()) {
                    sender = hatch;
                } else {
                    return;
                }
            var bank = sender.transmittingBank();
            if (bank != null && banks.add(bank)) queue.add(new Path(bank, cable, downstream));
        }

        private boolean contains(GTRecipeType type, ResourceLocation id) {
            for (int i = 0; i < hatches.size(); i++) {
                var source = hatches.get(i);
                if (!source.hatch.isRecipeAvailable(type, id)) continue;
                for (var path = source.path; path != null; path = path.downstream) {
                    if (path.cable != null) path.cable.indicateActivity();
                }
                return true;
            }
            return false;
        }
    }
}
