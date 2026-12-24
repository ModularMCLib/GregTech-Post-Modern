package com.modularmc.gtpm.integration.ae2.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;

import net.neoforged.neoforge.fluids.FluidType;

/** Per-pattern tanks visible in the slot editor, excluded from ordinary consumable inputs. */
public final class PatternCatalystTanks extends NotifiableFluidTank {

    @SyncToClient
    private final CustomFluidTank[] visibleTanks;

    public PatternCatalystTanks() {
        super(9, 64 * FluidType.BUCKET_VOLUME, IO.IN, IO.NONE);
        visibleTanks = getStorages();
    }

    @Override
    public boolean catalystsOnly() {
        return true;
    }

    @Override
    public void onContentsChanged() {
        super.onContentsChanged();
        getSyncDataHolder().markClientSyncFieldDirty("visibleTanks");
    }
}
