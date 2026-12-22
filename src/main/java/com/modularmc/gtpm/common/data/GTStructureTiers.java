package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.block.IFilterType;
import com.modularmc.gtpm.api.multiblock.CoilTier;
import com.modularmc.gtpm.api.multiblock.StructureTier;
import com.modularmc.gtpm.common.block.CleanroomFilterType;
import com.modularmc.gtpm.common.block.CoilBlock;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class GTStructureTiers {

    public static final CoilTier COIL = REGISTRATE.<ICoilType>structureTier("CoilType", CoilBlock.CoilType.CUPRONICKEL)
            .register(CoilTier::new);
    public static final StructureTier<IFilterType> FILTER = REGISTRATE
            .<IFilterType>structureTier("FilterType", CleanroomFilterType.FILTER_CASING)
            .register();

    public static void init() {}
}
