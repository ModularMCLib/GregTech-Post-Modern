package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart;

public final class MEStockingTagInputPartMachine extends METagInputPartMachine implements IMEStockingPart {

    public MEStockingTagInputPartMachine(BlockEntityCreationInfo info, boolean fluid) {
        super(info, fluid, true);
    }
}
