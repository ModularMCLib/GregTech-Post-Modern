package com.modularmc.gtpm.integration.map.cache.server;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData;
import com.modularmc.gtpm.integration.map.cache.DimensionCache;

import net.minecraft.server.level.ServerLevel;

public class ServerCacheSavedData extends ManagedSavedData {

    public static final String DATA_NAME = "gtceu_ore_vein_cache";

    @SaveField
    private final DimensionCache backingCache;

    public static ServerCacheSavedData init(ServerLevel world, DimensionCache backingCache) {
        var type = savedType(GTPM.id(DATA_NAME), () -> new ServerCacheSavedData(backingCache));
        var instance = world.getDataStorage().computeIfAbsent(type);
        if (backingCache.dirty) {
            instance.setDirty();
        }
        return instance;
    }

    private ServerCacheSavedData(DimensionCache backingCache) {
        this.backingCache = backingCache;
    }
}
