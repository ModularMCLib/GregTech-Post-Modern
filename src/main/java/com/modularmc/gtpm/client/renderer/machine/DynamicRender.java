package com.modularmc.gtpm.client.renderer.machine;

import com.modularmc.gtpm.api.machine.feature.IMachineFeature;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;

import com.mojang.serialization.Codec;

public abstract class DynamicRender<T extends IMachineFeature, S extends DynamicRender<T, S>>
                                   implements Comparable<DynamicRender<T, S>> {

    public static final Codec<DynamicRender<?, ?>> CODEC = DynamicRenderManager.TYPE_CODEC
            .dispatchStable(DynamicRender::getType, DynamicRenderType::codec);

    static {
        FieldCodecs.register(DynamicRender.class, CODEC);
    }

    public abstract DynamicRenderType<T, S> getType();

    @Override
    public int compareTo(DynamicRender<T, S> other) {
        return getType().compareTo(other.getType());
    }
}
