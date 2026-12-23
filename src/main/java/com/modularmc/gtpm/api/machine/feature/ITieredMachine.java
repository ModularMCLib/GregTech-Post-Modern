package com.modularmc.gtpm.api.machine.feature;

import com.modularmc.gtpm.api.GTValues;

public interface ITieredMachine extends IMachineFeature {

    /** The machine rating. Override only when it depends on more than the registered definition. */
    default int getTier() {
        return self().getDefinition().getTier();
    }

    /** Supply tier before recipe reservations. Multiblocks read the formed energy inputs. */
    default int getVoltageTier() {
        return getTier();
    }

    default long getTierVoltage() {
        return GTValues.V[getTier()];
    }
}
