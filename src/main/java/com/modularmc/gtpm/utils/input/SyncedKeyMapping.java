package com.modularmc.gtpm.utils.input;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.network.packets.CPacketKeyDown;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.ints.Int2BooleanMap;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

public final class SyncedKeyMapping {

    @TransKey("key.category.gtpm.gtpm")
    @EnUS("GTPM")
    @ZhCN("GTPM")
    private static final Identifier CATEGORY = GTPM.id("gtpm");

    private static final Int2ObjectMap<SyncedKeyMapping> KEYMAPPINGS = new Int2ObjectOpenHashMap<>();
    private static int syncIndex = 0;

    private final int syncId;
    private @Nullable KeyMapping keyMapping;
    private @Nullable Supplier<Supplier<KeyMapping>> keyMappingGetter;
    private final boolean needsRegister;
    private int keyCode;
    private boolean isKeyDown;

    private static final Int2BooleanMap updatingKeyDown = new Int2BooleanOpenHashMap();

    private final WeakHashMap<ServerPlayer, Boolean> serverMapping = new WeakHashMap<>();
    private final WeakHashMap<ServerPlayer, Set<IKeyPressedListener>> playerListeners = new WeakHashMap<>();
    private final Set<IKeyPressedListener> globalListeners = Collections.newSetFromMap(new WeakHashMap<>());

    private SyncedKeyMapping(Supplier<Supplier<KeyMapping>> mcKeyMapping) {
        if (GTPM.isClientSide()) {
            this.keyMappingGetter = mcKeyMapping;
        }
        // Does not need to be registered, will be registered by MC
        this.needsRegister = false;

        this.syncId = syncIndex++;
        KEYMAPPINGS.put(syncId, this);
    }

    private SyncedKeyMapping(int keyCode) {
        if (GTPM.isClientSide() && !GTPM.isDataGen()) {
            this.keyCode = keyCode;
        }
        // Does not need to be registered, is not a configurable key mapping
        this.needsRegister = false;

        this.syncId = syncIndex++;
        KEYMAPPINGS.put(syncId, this);
    }

    private SyncedKeyMapping(String nameKey, IKeyConflictContext ctx, int keyCode, Identifier category) {
        if (GTPM.isClientSide() && !GTPM.isDataGen()) {
            createKeyMapping(nameKey, ctx, keyCode, category);
        }
        this.needsRegister = true;
        this.syncId = syncIndex++;
        KEYMAPPINGS.put(syncId, this);
    }

    /**
     * Create a SyncedKeyMapping wrapper around a Minecraft {@link KeyMapping}.
     *
     * @param mcKeyMapping Doubly-wrapped supplier around a keymapping from
     *                     {@link Options Minecraft.getInstance().options}.
     */
    public static SyncedKeyMapping createFromMC(Supplier<Supplier<KeyMapping>> mcKeyMapping) {
        return new SyncedKeyMapping(mcKeyMapping);
    }

    /**
     * Create a new SyncedKeyMapping for a specified key code.
     *
     * @param keyCode The key code.
     */
    public static SyncedKeyMapping create(int keyCode) {
        return new SyncedKeyMapping(keyCode);
    }

    /**
     * Create a new SyncedKeyMapping with server held and pressed syncing to server.<br>
     * Will automatically create a keymapping entry in the MC options page under the GregTechCEu category.
     *
     * @param nameKey Translation key for the keymapping name.
     * @param ctx     Conflict context for the keymapping options category.
     * @param keyCode The key code, from {@link InputConstants}.
     */
    public static SyncedKeyMapping createConfigurable(String nameKey,
                                                      IKeyConflictContext ctx,
                                                      int keyCode) {
        return createConfigurable(nameKey, ctx, keyCode, CATEGORY);
    }

    /**
     * Create a new SyncedKeyMapping with server held and pressed syncing to server.<br>
     * Will automatically create a keymapping entry in the MC options page under the specified category.
     *
     * @param nameKey  Translation key for the keymapping name.
     * @param ctx      Conflict context for the keymapping options category.
     * @param keyCode  The key code, from {@link InputConstants}.
     * @param category The category in the MC options page.
     */
    public static SyncedKeyMapping createConfigurable(String nameKey,
                                                      IKeyConflictContext ctx,
                                                      int keyCode, Identifier category) {
        return new SyncedKeyMapping(nameKey, ctx, keyCode, category);
    }

    private void createKeyMapping(String nameKey, IKeyConflictContext ctx, int keyCode, Identifier category) {
        var group = ClientCategories.BY_ID.computeIfAbsent(category, KeyMapping.Category::new);
        keyMapping = new KeyMapping(nameKey, ctx, InputConstants.Type.KEYSYM, keyCode, group);
    }

    /**
     * Check if the current client-side player is holding down this key.
     *
     * @return If the key is held. Always returns false on the server.
     */
    public boolean isKeyDown() {
        if (GTPM.isClientSide()) {
            return isKeyDownClient();
        }
        return false;
    }

    /**
     * Check if a player is currently holding down this key.
     *
     * @param player The player to check.
     *
     * @return If the key is held.
     */
    public boolean isKeyDown(Player player) {
        if (player.level().isClientSide()) {
            return isKeyDownClient();
        }
        Boolean isKeyDown = serverMapping.get((ServerPlayer) player);
        return isKeyDown != null && isKeyDown;
    }

    /**
     * Is only safe to call on the client side
     *
     * @return if the key is down
     */
    private boolean isKeyDownClient() {
        // The registration event runs inside Options' constructor, before Minecraft.options is assigned.
        if (keyMappingGetter != null) {
            keyMapping = keyMappingGetter.get().get();
            keyMappingGetter = null;
        }
        if (keyMapping != null) {
            return keyMapping.isDown();
        }
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), keyCode);
    }

    /**
     * Registers an {@link IKeyPressedListener} to this key, which will have its {@link IKeyPressedListener#onKeyPressed
     * onKeyPressed} method called when the provided player presses this key.
     *
     * @param player   The player who owns this listener.
     * @param listener The handler for the key clicked event.
     */
    public SyncedKeyMapping registerPlayerListener(ServerPlayer player,
                                                   IKeyPressedListener listener) {
        Set<IKeyPressedListener> listenerSet = playerListeners
                .computeIfAbsent(player, $ -> Collections.newSetFromMap(new WeakHashMap<>()));
        listenerSet.add(listener);
        return this;
    }

    @ApiStatus.Internal
    public static void onRegisterKeyBinds(RegisterKeyMappingsEvent event) {
        ClientCategories.BY_ID.values().forEach(event::registerCategory);
        for (SyncedKeyMapping value : KEYMAPPINGS.values()) {
            if (value.keyMapping != null && value.needsRegister) {
                event.register(value.keyMapping);
            }
        }
    }

    /**
     * Remove a player's listener on this keymapping for a provided player.
     *
     * @param player   The player who owns this listener.
     * @param listener The handler for the key clicked event.
     */
    public void removePlayerListener(ServerPlayer player, IKeyPressedListener listener) {
        Set<IKeyPressedListener> listenerSet = playerListeners.get(player);
        if (listenerSet != null) {
            listenerSet.remove(listener);
        }
    }

    /**
     * Registers an {@link IKeyPressedListener} to this key, which will have its {@link IKeyPressedListener#onKeyPressed
     * onKeyPressed} method called when any player presses this key.
     *
     * @param listener The handler for the key clicked event.
     */
    public SyncedKeyMapping registerGlobalListener(IKeyPressedListener listener) {
        globalListeners.add(listener);
        return this;
    }

    /**
     * Remove a global listener on this keybinding.
     *
     * @param listener The handler for the key clicked event.
     */
    public void removeGlobalListener(IKeyPressedListener listener) {
        globalListeners.remove(listener);
    }

    @ApiStatus.Internal
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        if (Minecraft.getInstance().getConnection() == null) return;
        updatingKeyDown.clear();
        for (var entry : KEYMAPPINGS.int2ObjectEntrySet()) {
            SyncedKeyMapping keyMapping = entry.getValue();
            boolean previousKeyDown = keyMapping.isKeyDown;

            keyMapping.isKeyDown = keyMapping.isKeyDownClient();

            if (previousKeyDown != keyMapping.isKeyDown) {
                updatingKeyDown.put(entry.getIntKey(), keyMapping.isKeyDown);
            }
        }
        if (!updatingKeyDown.isEmpty()) {
            ClientPacketDistributor.sendToServer(new CPacketKeyDown(updatingKeyDown));
        }
    }

    @ApiStatus.Internal
    public void serverActivate(boolean keyDown, ServerPlayer player) {
        this.serverMapping.put(player, keyDown);

        // Player listeners
        Set<IKeyPressedListener> listenerSet = playerListeners.get(player);
        if (listenerSet != null && !listenerSet.isEmpty()) {
            for (IKeyPressedListener listener : listenerSet) {
                listener.onKeyPressed(player, this, keyDown);
            }
        }
        // Global listeners
        for (IKeyPressedListener listener : globalListeners) {
            listener.onKeyPressed(player, this, keyDown);
        }
    }

    @ApiStatus.Internal
    public static @Nullable SyncedKeyMapping getFromSyncId(int id) {
        return KEYMAPPINGS.get(id);
    }

    @ApiStatus.Internal
    public int getSyncId() {
        return syncId;
    }

    // Vanilla compares categories by identity when sorting and grouping key bindings.
    private static final class ClientCategories {

        private static final Object2ObjectOpenHashMap<Identifier, KeyMapping.Category> BY_ID =
                new Object2ObjectOpenHashMap<>();
    }
}
