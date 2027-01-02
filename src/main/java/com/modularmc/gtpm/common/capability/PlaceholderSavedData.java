package com.modularmc.gtpm.common.capability;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.placeholder.Placeholder;
import com.modularmc.gtpm.api.placeholder.PlaceholderData;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

@NullMarked
public class PlaceholderSavedData extends ManagedSavedData {

    private static final SavedDataType<PlaceholderSavedData> TYPE = savedType(
            GTPM.id("gtceu_placeholder_data"), PlaceholderSavedData::new);

    @SaveField
    private final Object2ObjectOpenHashMap<String, Object2ObjectOpenHashMap<UUID, SyncFieldData>> data = new Object2ObjectOpenHashMap<>();

    public static PlaceholderSavedData getOrCreate(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public PlaceholderData getPlaceholderData(Placeholder placeholder, UUID uuid) {
        String placeholderName = placeholder.getName();
        Object2ObjectOpenHashMap<UUID, SyncFieldData> entries = data.get(placeholderName);
        SyncFieldData fields = entries == null ? SyncFieldData.EMPTY : entries.getOrDefault(uuid, SyncFieldData.EMPTY);
        return new PlaceholderData(fields, updated -> {
            if (updated.isEmpty()) {
                Object2ObjectOpenHashMap<UUID, SyncFieldData> currentEntries = data.get(placeholderName);
                if (currentEntries != null) {
                    currentEntries.remove(uuid);
                    if (currentEntries.isEmpty()) {
                        data.remove(placeholderName);
                    }
                }
            } else {
                data.computeIfAbsent(placeholderName, ignored -> new Object2ObjectOpenHashMap<>()).put(uuid, updated);
            }
            setDirty();
        });
    }
}
