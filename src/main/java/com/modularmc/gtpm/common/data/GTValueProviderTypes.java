package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.common.valueprovider.AddedFloat;
import com.modularmc.gtpm.common.valueprovider.CastedFloat;
import com.modularmc.gtpm.common.valueprovider.FlooredInt;
import com.modularmc.gtpm.common.valueprovider.MultipliedFloat;

import net.minecraft.core.registries.Registries;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.util.valueproviders.IntProvider;
import net.neoforged.neoforge.registries.DeferredHolder;

import com.mojang.serialization.MapCodec;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GTValueProviderTypes {

    public static final DeferredHolder<MapCodec<? extends IntProvider>, MapCodec<FlooredInt>> FLOORED = REGISTRATE
            .generic("floored", Registries.INT_PROVIDER_TYPE,
                    () -> FlooredInt.CODEC)
            .register();

    public static final DeferredHolder<MapCodec<? extends FloatProvider>, MapCodec<MultipliedFloat>> MULTIPLIED = REGISTRATE
            .generic("multiplied",
                    Registries.FLOAT_PROVIDER_TYPE,
                    () -> MultipliedFloat.CODEC)
            .register();
    public static final DeferredHolder<MapCodec<? extends FloatProvider>, MapCodec<AddedFloat>> ADDED = REGISTRATE
            .generic("added", Registries.FLOAT_PROVIDER_TYPE,
                    () -> AddedFloat.CODEC)
            .register();
    public static final DeferredHolder<MapCodec<? extends FloatProvider>, MapCodec<CastedFloat>> CASTED = REGISTRATE
            .generic("casted", Registries.FLOAT_PROVIDER_TYPE,
                    () -> CastedFloat.CODEC)
            .register();

    public static void init() {}
}
