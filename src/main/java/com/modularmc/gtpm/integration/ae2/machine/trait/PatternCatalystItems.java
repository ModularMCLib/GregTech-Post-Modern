package com.modularmc.gtpm.integration.ae2.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;

/** Only non-consumable recipe inputs may draw on these slots during simulation. */
public final class PatternCatalystItems extends NotifiableItemStackHandler {

    public PatternCatalystItems() {
        super(9, IO.IN, IO.NONE);
    }

    @Override
    public boolean catalystsOnly() {
        return true;
    }
}
