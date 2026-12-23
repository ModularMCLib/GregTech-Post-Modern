package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.computation.ComputationConsumer;
import com.modularmc.gtpm.api.computation.ComputationProducer;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.common.computation.ComputationNetworkManager;

import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.server.level.ServerLevel;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** One controller endpoint. Each running job owns its grant until the next level tick. */
@NullMarked
@RequiredArgsConstructor
public class NetworkedComputationContainer extends NotifiableRecipeHandlerTrait<Long>
                                           implements ComputationProducer, ComputationConsumer {

    public static final MachineTraitType<NetworkedComputationContainer> TYPE = new MachineTraitType<>(
            NetworkedComputationContainer.class);

    @Getter
    private final IO handlerIO;
    @Getter
    private long receivedCWUt;
    private long producedCWUt;

    private RecipeLogic logic() {
        return ((IRecipeLogicMachine) getMachine()).getRecipeLogic();
    }

    @Override
    public MachineTraitType<?> getTraitType() {
        return TYPE;
    }

    @Override
    public List<Long> handleRecipeInner(IO io, GTRecipe recipe, List<Long> left, boolean simulate) {
        long amount = 0;
        for (int i = 0; i < left.size(); i++) amount = MathUtils.saturatedAddNonNegative(amount, left.get(i));
        if (io == IO.OUT) {
            if (!simulate) producedCWUt = MathUtils.saturatedAddNonNegative(producedCWUt, amount);
            return List.of();
        }
        var job = logic().currentJob();
        if (job.getLastRecipe() == recipe && job.getProgress() < job.getDuration()) {
            return job.useComputation(amount, simulate) ? List.of() : left;
        }
        // Candidate checks are read-only, including repeated checks by parallel and route selection.
        if (!(getLevel() instanceof ServerLevel server)) return left;
        return ComputationNetworkManager.get(server).canStart(this, amount, simulate) ? List.of() : left;
    }

    /** Reserve the next tick's minimum only when a job has actually started. */
    public void admit(GTRecipe recipe) {
        if (getLevel() instanceof ServerLevel server) {
            ComputationNetworkManager.get(server).canStart(this,
                    CWURecipeCapability.sum(recipe.getTickInputContents(CWURecipeCapability.CAP)), false);
        }
    }

    @Override
    public long allocateMinimum(long available) {
        var logic = logic();
        long remaining = available;
        for (long i = 0, count = logic.allocatedThreads(); i < count; i++) {
            remaining -= logic.thread(i).allocateMinimum(remaining);
        }
        return receivedCWUt = available - remaining;
    }

    @Override
    public long allocateExtra(long available) {
        var logic = logic();
        long remaining = available;
        for (long i = 0, count = logic.allocatedThreads(); i < count && remaining > 0; i++) {
            remaining -= logic.thread(i).allocateExtra(remaining);
        }
        receivedCWUt += available - remaining;
        return available - remaining;
    }

    @Override
    public List<Object> getContents() {
        return List.of(handlerIO == IO.OUT ? producedCWUt : receivedCWUt);
    }

    @Override
    public double getTotalContentAmount() {
        return handlerIO == IO.OUT ? producedCWUt : receivedCWUt;
    }

    @Override
    public RecipeCapability<Long> getCapability() {
        return CWURecipeCapability.CAP;
    }

    @Override
    public long getOfferedCWUt() {
        return producedCWUt;
    }

    @Override
    public void applyProducedCWUt(long allocatedCWUt) {
        producedCWUt = 0;
    }

    @Override
    public void onComputationChanged() {
        notifyListeners();
    }
}
