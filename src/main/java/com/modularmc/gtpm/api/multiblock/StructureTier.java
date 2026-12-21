package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.block.IFilterType;
import com.modularmc.gtpm.common.block.CleanroomFilterType;
import com.modularmc.gtpm.common.block.CoilBlock;

import org.jspecify.annotations.NullMarked;

/** Shared by the matching predicate and the controller. The fallback is never stored in the match. */
@NullMarked
public record StructureTier<T>(String key, T fallback) {

    public static final StructureTier<ICoilType> COIL = new StructureTier<>("CoilType", CoilBlock.CoilType.CUPRONICKEL);
    public static final StructureTier<IFilterType> FILTER = new StructureTier<>("FilterType",
            CleanroomFilterType.FILTER_CASING);
}
