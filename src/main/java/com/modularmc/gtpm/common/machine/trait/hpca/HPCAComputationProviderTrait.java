package com.modularmc.gtpm.common.machine.trait.hpca;

import lombok.Setter;

public class HPCAComputationProviderTrait extends HPCAComponentTrait {

    @Setter
    private long CWUPerTick;
    @Setter
    private int coolingPerTick;

    public HPCAComputationProviderTrait(int upkeepEUt, int maxEUt, boolean canBeDamaged,
                                        boolean allowBridging, long CWUPerTick, int coolingPerTick) {
        super(upkeepEUt, maxEUt, canBeDamaged, allowBridging);
        this.CWUPerTick = CWUPerTick;
        this.coolingPerTick = coolingPerTick;
    }

    public int getCoolingPerTick() {
        if (isDamaged()) return 0;
        return coolingPerTick;
    }

    public long getCWUPerTick() {
        if (isDamaged()) return 0;
        return CWUPerTick;
    }
}
