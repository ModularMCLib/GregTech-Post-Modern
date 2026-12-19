package com.modularmc.gtpm.api.machine.trait.multiblock;

import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.recipe.modifier.BuiltInParallel;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

import static com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

/** Per-controller request. Zero follows hardware changes. A manual request survives a temporary downgrade. */
@NullMarked
@RequiredArgsConstructor
public final class ParallelSetting extends MultiblockMachineTrait {

    public static final MachineTraitType<ParallelSetting> TYPE = new MachineTraitType<>(ParallelSetting.class, false);

    private final BuiltInParallel<?> parallel;
    @Getter
    @SyncToClient
    private long capacity;
    @Getter
    @SaveField
    @SyncBoth
    private long requested;

    @Override
    public MachineTraitType<ParallelSetting> getTraitType() {
        return TYPE;
    }

    @Override
    public WorkableMultiblockMachine getMachine() {
        return (WorkableMultiblockMachine) super.getMachine();
    }

    @Override
    public void onStructureFormed(String structureName) {
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        capacity = parallel.capacityOf(getMachine());
        if (requested < 0) requested = 0;
        getMachine().getRecipeLogic().markLastRecipeDirty();
    }

    @Override
    public void onStructureInvalid(String structureName) {
        if (DEFAULT_STRUCTURE.equals(structureName)) capacity = 0;
    }

    /** The next job's limit. A missing structure has no available hardware. */
    public long limit() {
        return requested == 0 ? capacity : Math.min(requested, capacity);
    }

    /** Accepts an explicit UI or server change for the next start, leaving the current job untouched. */
    public void request(long value) {
        long normalized = normalize(value);
        if (normalized == requested) return;
        requested = normalized;
        if (!isRemote()) requestChanged();
    }

    @ServerFieldNormalizer(fieldName = "requested")
    private long normalize(long value) {
        return capacity > 0 && value >= 0 && value <= capacity ? value : requested;
    }

    @ServerFieldChangeListener(fieldName = "requested")
    private void requestChanged() {
        var logic = getMachine().getRecipeLogic();
        logic.markLastRecipeDirty();
        logic.onRecipeHandlerChanged();
        markAsChanged();
    }
}
