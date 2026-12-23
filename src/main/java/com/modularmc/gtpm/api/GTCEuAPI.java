package com.modularmc.gtpm.api;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.block.IFilterType;
import com.modularmc.gtpm.api.machine.multiblock.IBatteryData;
import com.modularmc.gtpm.common.block.BatteryBlock;
import com.modularmc.gtpm.common.block.CoilBlock;

import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class GTCEuAPI {

    public static final int GT_DATA_VERSION = 5;
    public static final String NETWORK_VERSION = "26.12.24.2";

    /** Will always be available */
    public static GTPM instance;

    public static final Map<ICoilType, Supplier<CoilBlock>> HEATING_COILS = new HashMap<>();
    public static final Map<IFilterType, Supplier<Block>> CLEANROOM_FILTERS = new HashMap<>();
    public static final Map<IBatteryData, Supplier<BatteryBlock>> PSS_BATTERIES = new HashMap<>();
}
