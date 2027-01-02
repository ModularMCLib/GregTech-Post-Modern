package com.modularmc.gtpm.api.cosmetics;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.cosmetics.event.RegisterGTCapesEvent;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSavedData;
import com.modularmc.gtpm.common.network.packets.SPacketNotifyCapeChange;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.SneakyThrows;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static com.modularmc.gtpm.common.commands.GTCommands.ERROR_NO_SUCH_CAPE;

public class CapeRegistry extends ManagedSavedData {

    /**
     * pseudo-registry lookup map of ID->texture.
     */
    public static final Map<Identifier, Identifier> ALL_CAPES = new HashMap<>();
    /**
     * Set of all the free capes' IDs
     */
    private static final Set<Identifier> FREE_CAPES = new HashSet<>();

    private static final CapeRegistry INSTANCE = new CapeRegistry();
    private static final SavedDataType<CapeRegistry> TYPE = savedType(GTPM.id("gtceu_capes"), INSTANCE::init);

    @SaveField
    private final Map<UUID, ObjectOpenHashSet<Identifier>> unlockedCapes = new Object2ObjectOpenHashMap<>();
    @SaveField
    private final Map<UUID, Identifier> currentCapes = new Object2ObjectOpenHashMap<>();

    private CapeRegistry() {}

    private static void initCapes() {
        RegisterGTCapesEvent event = new RegisterGTCapesEvent();
        NeoForge.EVENT_BUS.post(event);
        save();
    }

    public static void registerToServer(ServerLevel level) {
        level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    private CapeRegistry init() {
        unlockedCapes.clear();
        currentCapes.clear();
        initCapes();
        return this;
    }

    public static void save() {
        INSTANCE.setDirty();
    }

    @Nullable
    public static Identifier getPlayerCapeId(UUID uuid) {
        return INSTANCE.currentCapes.get(uuid);
    }

    @Nullable
    public static Identifier getPlayerCapeTexture(UUID uuid) {
        return ALL_CAPES.getOrDefault(getPlayerCapeId(uuid), null);
    }

    /**
     * Allows one to check what capes a specific player has unlocked through CapesRegistry.
     *
     * @param uuid The player data used to get what capes the player has through internal maps.
     * @return A list of ResourceLocations containing the cape textures that the player has unlocked.
     */
    public static Set<Identifier> getUnlockedCapes(UUID uuid) {
        var owned = INSTANCE.unlockedCapes.get(uuid);
        if (owned == null) return Collections.emptySet();
        var sorted = new TreeSet<>(SET_COMPARATOR);
        sorted.addAll(owned);
        return sorted;
    }

    /**
     * Registers a cape.<br>
     * use {@link RegisterGTCapesEvent#registerCape(Identifier, Identifier)} instead of calling this
     * directly.
     *
     * @param id      An identifier for the cape
     * @param texture The full path to the cape's texture in a resource pack
     *
     * @see RegisterGTCapesEvent#registerCape(Identifier, Identifier)
     */
    @ApiStatus.Internal
    public static void registerCape(Identifier id, Identifier texture) {
        ALL_CAPES.put(id, texture);
    }

    /**
     * Registers a cape that will always be unlocked for all players.<br>
     * use {@link RegisterGTCapesEvent#registerCape(Identifier, Identifier)} instead of calling this
     * directly.
     *
     * @param id      An identifier for the cape
     * @param texture The full path to the cape's texture in a resource pack
     *
     * @see RegisterGTCapesEvent#registerFreeCape(Identifier, Identifier)
     */
    @ApiStatus.Internal
    public static void registerFreeCape(Identifier id, Identifier texture) {
        registerCape(id, texture);
        FREE_CAPES.add(id);
    }

    /**
     * Automatically makes a cape available to a player.<br>
     * <strong>DOES NOT SAVE AUTOMATICALLY;
     * PLEASE CALL SAVE AFTER THIS FUNCTION IS USED IF THIS DATA IS MEANT TO PERSIST.</strong>
     *
     * @param owner The UUID of the player to give the cape to
     * @param cape  The cape to give
     * @see #removeCape(UUID, Identifier)
     */
    @SneakyThrows(CommandSyntaxException.class)
    public static boolean unlockCape(UUID owner, @NotNull Identifier cape) {
        if (!CapeRegistry.ALL_CAPES.containsKey(cape)) {
            throw ERROR_NO_SUCH_CAPE.create(cape.toString());
        }
        return INSTANCE.unlockedCapes.computeIfAbsent(owner, ignored -> new ObjectOpenHashSet<>()).add(cape);
    }

    /**
     * Automatically removes a cape from a player.<br>
     * <strong>DOES NOT SAVE AUTOMATICALLY;
     * PLEASE CALL SAVE AFTER THIS FUNCTION IS USED IF THIS DATA IS MEANT TO PERSIST.</strong>
     *
     * @param owner The UUID of the player to take the cape from
     * @param cape  The cape to take
     * @see #unlockCape(UUID, Identifier)
     */
    @SneakyThrows(CommandSyntaxException.class)
    public static boolean removeCape(UUID owner, @NotNull Identifier cape) {
        if (!CapeRegistry.ALL_CAPES.containsKey(cape)) {
            throw ERROR_NO_SUCH_CAPE.create(cape.toString());
        }
        if (FREE_CAPES.contains(cape)) {
            return false;
        }
        Set<Identifier> capes = INSTANCE.unlockedCapes.get(owner);
        if (capes == null || !capes.remove(cape)) return false;
        if (cape.equals(getPlayerCapeId(owner))) {
            setActiveCape(owner, null);
        }
        return true;
    }

    @SneakyThrows(CommandSyntaxException.class)
    public static void giveRawCape(UUID uuid, @Nullable Identifier cape) {
        if (cape != null && !CapeRegistry.ALL_CAPES.containsKey(cape)) {
            throw ERROR_NO_SUCH_CAPE.create(cape.toString());
        }
        if (cape == null) INSTANCE.currentCapes.remove(uuid);
        else INSTANCE.currentCapes.put(uuid, cape);
    }

    /**
     * Sets a player's current cape.
     *
     * @param player The UUID of the player
     * @param cape   The cape to set, or {@code null} to remove the current cape.
     */
    @SneakyThrows(CommandSyntaxException.class)
    public static boolean setActiveCape(UUID player, @Nullable Identifier cape) {
        if (cape != null && !CapeRegistry.ALL_CAPES.containsKey(cape)) {
            throw ERROR_NO_SUCH_CAPE.create(cape.toString());
        }
        Set<Identifier> capes = INSTANCE.unlockedCapes.get(player);
        if (capes == null || cape != null && !capes.contains(cape)) {
            return false;
        }
        if (cape == null) INSTANCE.currentCapes.remove(player);
        else INSTANCE.currentCapes.put(player, cape);
        PacketDistributor.sendToAllPlayers(new SPacketNotifyCapeChange(player, cape));
        save();
        return true;
    }

    // For loading capes when the player logs in, so that it's synced to the clients.
    public static void loadCurrentCapesOnLogin(ServerPlayer player) {
        UUID uuid = player.getUUID();
        // sync to others
        PacketDistributor.sendToAllPlayers(new SPacketNotifyCapeChange(uuid, INSTANCE.currentCapes.get(uuid)));
        // sync to the one who's logging in
        for (ServerPlayer otherPlayer : player.level().getServer().getPlayerList().getPlayers()) {
            uuid = otherPlayer.getUUID();
            PacketDistributor.sendToPlayer(player, new SPacketNotifyCapeChange(uuid, INSTANCE.currentCapes.get(uuid)));
        }
    }

    // Runs on login and gives the player all free capes & capes they've already unlocked.
    public static void detectNewCapes(ServerPlayer player) {
        var playerCapes = INSTANCE.unlockedCapes.get(player.getUUID());
        if (playerCapes == null || !playerCapes.containsAll(FREE_CAPES)) {
            for (Identifier cape : FREE_CAPES) {
                unlockCape(player.getUUID(), cape);
            }
            save();
        }
    }

    private static final Comparator<Identifier> SET_COMPARATOR = (o1, o2) -> {
        int result = o1.compareTo(o2);
        boolean isFirstFree = FREE_CAPES.contains(o1);
        if (isFirstFree ^ FREE_CAPES.contains(o2)) {
            if (isFirstFree) {
                return -1;
            } else {
                return 1;
            }
        } else {
            return result;
        }
    };
}
