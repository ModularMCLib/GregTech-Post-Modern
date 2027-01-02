package com.modularmc.gtpm.common.capability;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.UUID;

public class WorldIDSaveData extends ManagedSavedData {

    private static WorldIDSaveData instance;
    private static final SavedDataType<WorldIDSaveData> TYPE = levelType(GTPM.id("gtceu_world_id"), WorldIDSaveData::new);

    @SaveField
    private String worldID;

    private WorldIDSaveData(ServerLevel level) {
        worldID = level.getServer().getWorldData().getLevelName() + "_" + UUID.randomUUID();
    }

    public static void init(ServerLevel level) {
        instance = level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static String getWorldID() {
        return instance.worldID;
    }
}
