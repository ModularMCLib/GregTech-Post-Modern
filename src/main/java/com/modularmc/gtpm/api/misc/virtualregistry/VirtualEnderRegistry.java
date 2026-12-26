package com.modularmc.gtpm.api.misc.virtualregistry;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData;
import com.modularmc.gtpm.api.team.OwnerRef;
import com.modularmc.gtpm.api.team.TeamId;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public class VirtualEnderRegistry extends ManagedSavedData {

    static {
        FieldCodecs.registerFactory(VirtualRegistryMap.class, VirtualRegistryMap::new);
    }

    private static final String DATA_ID = GTPM.MOD_ID + ".virtual_entry_data";
    private static volatile VirtualEnderRegistry data;
    @SaveField
    private final VirtualRegistryMap publicEntries = new VirtualRegistryMap();
    @SaveField
    private final Map<UUID, VirtualRegistryMap> privateEntries = new Object2ObjectOpenHashMap<>();

    @SaveField
    private final Map<TeamId, VirtualRegistryMap> teamEntries = new Object2ObjectOpenHashMap<>();

    public VirtualEnderRegistry() {}

    /** Only an explicitly public channel may resolve to the public store. */
    public @Nullable VirtualRegistryMap channels(boolean publicChannel, @Nullable OwnerRef owner) {
        if (publicChannel) return publicEntries;
        if (owner instanceof OwnerRef.Player player) return getRegistry(player.getPlayerId());
        if (owner instanceof OwnerRef.Team team) {
            return teamEntries.computeIfAbsent(team.getTeamId(), ignored -> new VirtualRegistryMap());
        }
        return null;
    }

    public VirtualEnderRegistry(CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        loadFields(tag, registries);
    }

    public static VirtualEnderRegistry getInstance() {
        if (data == null) {
            var server = GTPM.getMinecraftServer();
            if (server != null) {
                data = server.overworld().getDataStorage().computeIfAbsent(
                        new SavedData.Factory<>(VirtualEnderRegistry::new, VirtualEnderRegistry::new), DATA_ID);
            }
        }

        return data;
    }

    /**
     * To be called on server stopped event
     */
    public static void release() {
        if (data != null) {
            data = null;
            GTPM.LOGGER.debug("VirtualEnderRegistry has been unloaded");
        }
    }

    public <T extends VirtualEntry> T getEntry(@Nullable UUID owner, EntryTypes<T> type, String name) {
        return getRegistry(owner).getEntry(type, name);
    }

    public void addEntry(@Nullable UUID owner, String name, VirtualEntry entry) {
        getRegistry(owner).addEntry(name, entry);
    }

    public boolean hasEntry(@Nullable UUID owner, EntryTypes<?> type, String name) {
        return getRegistry(owner).contains(type, name);
    }

    public @NotNull <T extends VirtualEntry> T getOrCreateEntry(@Nullable UUID owner, EntryTypes<T> type, String name) {
        if (!hasEntry(owner, type, name)) addEntry(owner, name, type.createInstance());
        return getEntry(owner, type, name);
    }

    /**
     * Removes an entry from the registry. Use with caution!
     *
     * @param owner The uuid of the player the entry is private to, or null if the entry is public
     * @param type  Type of the registry to remove from
     * @param name  The name of the entry
     */
    public void deleteEntry(@Nullable UUID owner, EntryTypes<?> type, String name) {
        var registry = getRegistry(owner);
        if (registry.contains(type, name)) {
            registry.deleteEntry(type, name);
            return;
        }
        GTPM.LOGGER.warn("Attempted to delete {} entry {} of type {}, which does not exist",
                owner == null ? "public" : String.format("private [%s]", owner), name, type);
    }

    public <T extends VirtualEntry> void deleteEntryIf(@Nullable UUID owner, EntryTypes<T> type, String name,
                                                       Predicate<T> shouldDelete) {
        T entry = getEntry(owner, type, name);
        if (entry != null && shouldDelete.test(entry)) deleteEntry(owner, type, name);
    }

    public Set<String> getEntryNames(UUID owner, EntryTypes<?> type) {
        return getRegistry(owner).getEntryNames(type);
    }

    private VirtualRegistryMap getRegistry(UUID owner) {
        return owner == null ? publicEntries : privateEntries.computeIfAbsent(owner, key -> new VirtualRegistryMap());
    }
}
