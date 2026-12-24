package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;

public final class MEBufferedTagInputPartMachine extends METagInputPartMachine {

    public MEBufferedTagInputPartMachine(BlockEntityCreationInfo info, boolean fluid) {
        super(info, fluid, false);
    }
}
