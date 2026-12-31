package com.modularmc.gtpm.common.cover.ender;

import com.modularmc.gtpm.api.blockentity.ConfigCopyHelper;
import com.modularmc.gtpm.api.capability.IControllable;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.cover.CoverDefinition;
import com.modularmc.gtpm.api.cover.filter.FilterHandler;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.SelectableEnum;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTEnumSelectorElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.element.GTToggleButtonElement;
import com.modularmc.gtpm.api.gui.element.MachineWidgets;
import com.modularmc.gtpm.api.gui.factory.CoverUIProvider;
import com.modularmc.gtpm.api.gui.factory.UICoverHolder;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.ConditionalSubscriptionHandler;
import com.modularmc.gtpm.api.machine.MachineCoverContainer;
import com.modularmc.gtpm.api.misc.virtualregistry.EntryTypes;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEnderRegistry;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEntry;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualRegistryMap;
import com.modularmc.gtpm.api.sync_system.SyncDataHolder;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.annotations.ClientFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.common.cover.data.ManualIOMode;
import com.modularmc.gtpm.common.team.MachineAssets;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import lombok.Getter;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.regex.Pattern;

@TransVariants(keyPrefix = "cover.ender_fluid_link",
               value = {
                       @Variant(id = "private.tooltip.disabled.0",
                                source = "Switch to private tank mode",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "切换至私有储罐模式")),
                       @Variant(id = "private.tooltip.disabled.1",
                                source = "Private mode uses the player who originally placed the cover",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "私有权归最初加装该覆盖板的玩家所有")),
                       @Variant(id = "private.tooltip.enabled",
                                source = "Switch to public tank mode",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "切换至公共储罐模式")),
                       @Variant(id = "tooltip.channel_description",
                                source = "Set channel description with input text",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "把输入文本设为频道描述")),
                       @Variant(id = "tooltip.channel_name",
                                source = "Set channel name with input text",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "把输入文本设为频道名")),
                       @Variant(id = "tooltip.clear_button",
                                source = "Clear channel description",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "清除频道描述")),
                       @Variant(id = "tooltip.list_button",
                                source = "Show channel list",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "显示频道列表")),
               })
@SuppressWarnings("SameParameterValue")
public abstract class AbstractEnderLinkCover<T extends VirtualEntry> extends CoverBehavior
                                            implements CoverUIProvider, IControllable {

    public static final Pattern COLOR_INPUT_PATTERN = Pattern.compile("^[0-9a-fA-F]{0,8}$");

    private static final int WIDGET_BOARD = 20;
    private static final int GROUP_WIDTH = 176;
    private static final int TOTAL_WIDTH = 156;
    protected static final int SLOT_SIZE = 18;
    private static final int BUTTON_SIZE = SLOT_SIZE;
    private static final int CHANNEL_HEIGHT = BUTTON_SIZE + 4;

    protected final ConditionalSubscriptionHandler subscriptionHandler;

    @SaveField
    @SyncToClient
    protected String colorStr = VirtualEntry.DEFAULT_COLOR;
    @Getter
    @SaveField
    @SyncToClient
    protected Permissions permission = Permissions.PUBLIC;
    @SaveField
    @Getter
    protected boolean isWorkingEnabled = true;
    @Getter
    @SaveField
    @SyncToClient
    protected ManualIOMode manualIOMode = ManualIOMode.DISABLED;
    @Getter
    @SaveField
    @SyncToClient
    @RerenderOnChanged
    protected IO io = IO.OUT;
    private @Nullable VirtualRegistryMap boundChannels;
    private @Nullable String boundChannelName;

    public AbstractEnderLinkCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide) {
        super(definition, coverHolder, attachedSide);
        subscriptionHandler = new ConditionalSubscriptionHandler(coverHolder, this::update, this::isSubscriptionActive);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!coverHolder.isRemote()) setVirtualEntry();
        subscriptionHandler.initialize(coverHolder.getLevel());
    }

    @Override
    public abstract boolean canAttach();

    @Override
    public void onAttached(@NotNull ItemStack itemStack, @Nullable ServerPlayer player) {
        super.onAttached(itemStack, player);
    }

    @Override
    public void onRemoved() {
        super.onRemoved();
        subscriptionHandler.unsubscribe();
        if (!coverHolder.isRemote()) {
            releaseBoundChannel();
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        subscriptionHandler.unsubscribe();
        if (!coverHolder.isRemote()) {
            releaseBoundChannel();
        }
    }

    @Override
    public void setWorkingEnabled(boolean isWorkingAllowed) {
        if (this.isWorkingEnabled != isWorkingAllowed) {
            this.isWorkingEnabled = isWorkingAllowed;
            subscriptionHandler.updateSubscription();
        }
    }

    @Override
    public boolean canCreateUI(Player player, UICoverHolder holder) {
        return holder.getCover() == this && MachineInteractions.canUseLink(player, this, MachineAction.VIEW);
    }

    @Override
    public UI createUI(Player player, UICoverHolder holder) {
        return UI.of(new EnderLinkRootElement(player, holder, this));
    }

    public void setIo(@NotNull IO io) {
        if (io == IO.IN || io == IO.OUT) {
            this.io = io;
            syncDataHolder.markClientSyncFieldDirty("io");
            subscriptionHandler.updateSubscription();
        }
    }

    private @Nullable VirtualRegistryMap channels() {
        if (coverHolder instanceof MachineCoverContainer holder) {
            if (!MachineAssets.canStart(holder.getMachine(), permission == Permissions.PRIVATE)) return null;
            return VirtualEnderRegistry.getInstance().channels(permission == Permissions.PUBLIC,
                    holder.getMachine().getOwnerRef());
        }
        return VirtualEnderRegistry.getInstance().channels(permission == Permissions.PUBLIC, null);
    }

    private void releaseEmpty(@Nullable VirtualRegistryMap channels, String name) {
        if (channels == null) return;
        var entry = channels.getEntry(getEntryType(), name);
        if (entry != null && entry.canRemove()) channels.deleteEntry(getEntryType(), name);
    }

    private void releaseBoundChannel() {
        var previousChannels = boundChannels != null ? boundChannels : channels();
        var previousName = boundChannelName != null ? boundChannelName : getChannelName();
        boundChannels = null;
        boundChannelName = null;
        releaseEmpty(previousChannels, previousName);
    }

    protected void onChannelUnavailable() {}

    public final void refreshPartition() {
        if (!coverHolder.isRemote()) setVirtualEntry();
    }

    protected boolean isSubscriptionActive() {
        return isWorkingEnabled();
    }

    protected abstract String identifier();

    protected abstract VirtualEntry getEntry();

    protected abstract void setEntry(VirtualEntry entry);

    protected final String getChannelName() {
        return identifier() + this.colorStr;
    }

    public void setChannelName(@NotNull String name) {
        setChannel(name, permission);
    }

    protected final String getChannelName(VirtualEntry entry) {
        return identifier() + entry.getColorStr();
    }

    public void setPermission(@NotNull Permissions permission) {
        setChannel(colorStr, permission);
    }

    private void setChannel(String name, Permissions permission) {
        if (coverHolder.isRemote()) return;
        String normalized = normalizeColorInput(name);
        if (colorStr.equals(normalized) && this.permission == permission) return;
        var previousOwner = channels();
        String previousChannel = getChannelName();
        this.colorStr = normalized;
        this.permission = permission;
        setVirtualEntry();
        if (!previousChannel.equals(getChannelName()) || previousOwner != channels()) {
            releaseEmpty(previousOwner, previousChannel);
        }
        markAsChanged();
        subscriptionHandler.updateSubscription();
    }

    protected void setVirtualEntry() {
        var channels = channels();
        var channelName = getChannelName();
        var previousChannels = boundChannels;
        var previousName = boundChannelName;
        if (channels == null) {
            boundChannels = null;
            boundChannelName = null;
            onChannelUnavailable();
            setEntry(getEntryType().createInstance());
            if (previousChannels != null && previousName != null) {
                releaseEmpty(previousChannels, previousName);
            }
            return;
        }
        var entry = channels.getEntry(getEntryType(), channelName);
        if (entry == null) {
            entry = getEntryType().createInstance();
            channels.addEntry(channelName, entry);
        }
        if (!entry.getColorStr().equals(colorStr)) entry.setColor(colorStr);
        if (getEntry() != entry) setEntry(entry);
        boundChannels = channels;
        boundChannelName = channelName;
        if (previousChannels != null && previousName != null &&
                (previousChannels != channels || !previousName.equals(channelName))) {
            releaseEmpty(previousChannels, previousName);
        }
    }

    protected abstract EntryTypes<T> getEntryType();

    protected void update() {
        long timer = coverHolder.getOffsetTimer();
        if (timer % 5 != 0) return;

        if (isWorkingEnabled() && !coverHolder.isRemote() && channels() != null) {
            setVirtualEntry();
            transfer();
        }
        subscriptionHandler.updateSubscription();
    }

    protected abstract void transfer();

    public void setManualIOMode(@NotNull ManualIOMode manualIOMode) {
        this.manualIOMode = manualIOMode;
        syncDataHolder.markClientSyncFieldDirty("manualIOMode");
        subscriptionHandler.updateSubscription();
    }

    @Nullable
    protected FilterHandler<?, ?> getFilterHandler() {
        return null;
    }

    protected abstract UIElement addVirtualEntryElement(VirtualEntry entry, int x, int y, int width, int height,
                                                        boolean canClick);

    protected abstract String getUITitle();

    protected int getColor() {
        return VirtualEntry.parseColor(this.colorStr);
    }

    @Override
    public SyncFieldData copyConfig(HolderLookup.Provider registries) {
        return ConfigCopyHelper.withFields(super.copyConfig(registries), fields -> fields
                .put(SyncFieldData.key("colorStr"),
                        colorStr)
                .put(SyncFieldData.key("permission"),
                        getPermission().ordinal())
                .put(SyncFieldData.key("io"),
                        getIo().ordinal())
                .put(SyncFieldData.key("manualIO"),
                        getManualIOMode().ordinal()));
    }

    protected boolean canPasteConfig(ServerPlayer player, SyncFieldData config) {
        int permissionIndex = ConfigCopyHelper.getInt(config, "permission");
        if (permissionIndex < 0 || permissionIndex >= Permissions.values().length) return false;
        var requested = Permissions.values()[permissionIndex];
        return MachineInteractions.canUseLink(player, this, MachineAction.CONFIGURE, requested);
    }

    @Override
    public void pasteConfig(ServerPlayer player, HolderLookup.Provider registries, SyncFieldData config) {
        if (!canPasteConfig(player, config)) return;
        var requested = Permissions.values()[ConfigCopyHelper.getInt(config, "permission")];
        setChannel(ConfigCopyHelper.getString(config, "colorStr"), requested);
        setIo(IO.values()[ConfigCopyHelper.getInt(config, "io")]);
        setManualIOMode(ManualIOMode.values()[ConfigCopyHelper.getInt(config, "manualIO")]);
        super.pasteConfig(player, registries, config);
    }

    @RPCMethod
    public void configureAbstractEnderLink(RPCSender sender, String channelColor, Permissions permission, IO io,
                                           ManualIOMode manualIOMode, boolean workingEnabled) {
        var player = sender.asPlayer();
        if (player == null || !MachineInteractions.canUseLink(player, this, MachineAction.CONFIGURE, permission))
            return;
        setChannel(channelColor, permission);
        setIo(io);
        setManualIOMode(manualIOMode);
        setWorkingEnabled(workingEnabled);
    }

    @RPCMethod
    public void setChannelDescription(RPCSender sender, String channelName, String description) {
        var player = sender.asPlayer();
        if (player == null || !MachineInteractions.canUseLink(player, this, MachineAction.CONFIGURE)) return;
        VirtualEntry entry = findEnderLinkActionChannel(channelName);
        if (entry != null) setEnderLinkActionChannelDescription(entry, description);
    }

    @RPCMethod
    public void requestChannels(RPCSender sender) {
        sendChannelList(sender);
    }

    @RPCMethod
    public void clearChannelDescription(RPCSender sender, String channelName) {
        setChannelDescription(sender, channelName, "");
        sendChannelList(sender);
    }

    private void sendChannelList(RPCSender sender) {
        ServerPlayer player = sender.asPlayer();
        if (player == null || !MachineInteractions.canUseLink(player, this, MachineAction.VIEW)) return;
        BlockPos pos = coverHolder.getBlockPos();
        Direction side = attachedSide;
        List<VirtualEntry> entries = getEnderLinkActionChannelNames().stream()
                .map(name -> {
                    VirtualEntry entry = findEnderLinkActionChannel(name);
                    if (entry == null) {
                        throw new IllegalStateException("Ender link channel is missing: " + name);
                    }
                    return entry;
                })
                .sorted(Comparator.comparing(this::getEnderLinkActionChannelColor))
                .toList();
        sendEnderLinkActionChannelList(player, pos, side, entries);
    }

    private void setChannelColor(Player player, UICoverHolder holder, String channelColor) {
        String normalized = normalizeColorInput(channelColor);
        if (player.level().isClientSide()) {
            colorStr = normalized;
            holder.getCover().rpcToServer("configureAbstractEnderLink", colorStr, permission, io, manualIOMode,
                    isWorkingEnabled);
        } else {
            setChannelName(normalized);
        }
    }

    private void setPermission(Player player, UICoverHolder holder, Permissions permission) {
        if (player.level().isClientSide()) {
            holder.getCover().rpcToServer("configureAbstractEnderLink", colorStr, permission, io, manualIOMode,
                    isWorkingEnabled);
        } else {
            setPermission(permission);
        }
    }

    private void setIo(Player player, UICoverHolder holder, IO io) {
        if (player.level().isClientSide()) {
            this.io = io;
            holder.getCover().rpcToServer("configureAbstractEnderLink", colorStr, permission, io, manualIOMode,
                    isWorkingEnabled);
        } else {
            setIo(io);
        }
    }

    private void setManualIOMode(Player player, UICoverHolder holder, ManualIOMode manualIOMode) {
        if (player.level().isClientSide()) {
            this.manualIOMode = manualIOMode;
            holder.getCover().rpcToServer("configureAbstractEnderLink", colorStr, permission, io, manualIOMode,
                    isWorkingEnabled);
        } else {
            setManualIOMode(manualIOMode);
        }
    }

    private void setWorkingEnabled(Player player, UICoverHolder holder, boolean workingEnabled) {
        if (player.level().isClientSide()) {
            isWorkingEnabled = workingEnabled;
            holder.getCover().rpcToServer("configureAbstractEnderLink", colorStr, permission, io, manualIOMode,
                    isWorkingEnabled);
        } else {
            setWorkingEnabled(workingEnabled);
        }
    }

    private void setDescription(Player player, UICoverHolder holder, String description) {
        VirtualEntry entry = getEntry();
        if (entry != null) {
            entry.setDescription(description);
        }
        if (player.level().isClientSide()) {
            holder.getCover().rpcToServer("setChannelDescription", getChannelName(), description);
        }
    }

    private void requestChannels(Player player, UICoverHolder holder) {
        if (player.level().isClientSide()) {
            holder.getCover().rpcToServer("requestChannels");
        }
    }

    private void clearDescription(Player player, UICoverHolder holder, VirtualEntry entry) {
        entry.setDescription("");
        if (player.level().isClientSide()) {
            holder.getCover().rpcToServer("clearChannelDescription", getChannelName(entry));
            requestChannels(player, holder);
        }
    }

    public @NotNull List<String> getEnderLinkActionChannelNames() {
        var channels = channels();
        return channels == null ? List.of() : List.copyOf(channels.getEntryNames(getEntryType()));
    }

    @Nullable
    public VirtualEntry findEnderLinkActionChannel(@NotNull String channelName) {
        var channels = channels();
        return channels == null ? null : channels.getEntry(getEntryType(), channelName);
    }

    public void setEnderLinkActionChannelDescription(@NotNull VirtualEntry entry, @NotNull String description) {
        entry.setDescription(description);
    }

    public @NotNull String getEnderLinkActionChannelColor(@NotNull VirtualEntry entry) {
        return entry.getColorStr();
    }

    public void sendEnderLinkActionChannelList(@NotNull ServerPlayer player, @NotNull BlockPos pos,
                                               @NotNull Direction side,
                                               @NotNull List<? extends VirtualEntry> entries) {
        if (!(player.containerMenu instanceof ModularUIContainerMenu menu)) return;
        List<VirtualEntry> channelCopies = entries.stream().map(VirtualEntry::copy).toList();
        menu.getModularUI().ui.rootElement.selfAndAllChildren()
                .filter(EnderLinkChannelListReceiver.class::isInstance)
                .map(EnderLinkChannelListReceiver.class::cast)
                .filter(receiver -> receiver.acceptsEnderLinkChannelList(pos, side, coverDefinition.getId()))
                .forEach(receiver -> receiver.receiveEnderLinkChannelList(channelCopies, player.registryAccess()));
    }

    private static String normalizeColorInput(String color) {
        String normalized = color;
        if (normalized == null || !COLOR_INPUT_PATTERN.matcher(normalized).matches()) {
            normalized = VirtualEntry.DEFAULT_COLOR;
        }
        if (normalized.length() < 8) {
            normalized += "F".repeat(8 - normalized.length());
        }
        return normalized.toUpperCase(Locale.ROOT);
    }

    public enum Permissions implements SelectableEnum {

        PUBLIC("cover.ender_fluid_link.private.tooltip.disabled", GuiTextures.BUTTON_UNLOCK),

        PRIVATE("cover.ender_fluid_link.private.tooltip.enabled", GuiTextures.BUTTON_LOCK);

        @Getter
        private final String tooltip;
        @Getter
        private final IGuiTexture icon;

        Permissions(String tooltip, IGuiTexture icon) {
            this.tooltip = tooltip;
            this.icon = icon;
        }
    }

    private static final class EnderLinkRootElement extends UIElement
                                                    implements EnderLinkChannelListReceiver, ISyncManaged {

        private final Player player;
        private final UICoverHolder holder;
        private final AbstractEnderLinkCover<?> cover;
        private final UIElement mainGroup;
        private final UIElement mainChannelGroup;
        private final GTScrollerViewElement channelsGroup;
        private final SyncDataHolder syncDataHolder = new SyncDataHolder(this);
        // Channel contents belong to this authorized editor, never the block's tracking audience.
        @SyncToClient
        private VirtualEntry currentEntry;
        @SyncToClient
        private VirtualEntry[] channelEntries = new VirtualEntry[0];
        private VirtualEntry[] displayedChannels = channelEntries;
        private boolean showChannels;

        EnderLinkRootElement(Player player, UICoverHolder holder, AbstractEnderLinkCover<?> cover) {
            this.player = player;
            this.holder = holder;
            this.cover = cover;
            this.currentEntry = cover.getEntry();
            this.mainGroup = UITemplate.setBounds(new UIElement(), 0, 0, GROUP_WIDTH, 137);
            // This group overlaps the title bar. Only its controls should intercept title clicks.
            this.mainGroup.setAllowHitTest(false);
            this.channelsGroup = new GTScrollerViewElement(7, 20, 162, 5 * CHANNEL_HEIGHT);
            GTScrollerViewElement.scrollByRow(channelsGroup, CHANNEL_HEIGHT);
            UITemplate.setBackgroundTexture(channelsGroup, GuiTextures.BACKGROUND_INVERSE);
            this.mainChannelGroup = UITemplate.setBounds(new UIElement(), 10, 20, 156, 20);
            setId("ender_link_root");
            UITemplate.setBounds(this, 0, 0, GROUP_WIDTH, 137 + 82);
            style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
            initWidgets();
        }

        @Override
        public SyncDataHolder getSyncDataHolder() {
            if (!player.level().isClientSide()) currentEntry = cover.getEntry();
            return syncDataHolder;
        }

        @ClientFieldChangeListener(fieldName = "currentEntry")
        private void updateEntry() {
            cover.setEntry(currentEntry);
        }

        @Override
        public @Nullable ISyncManaged getParentSyncObject() {
            return null;
        }

        @Override
        public boolean acceptsEnderLinkChannelList(BlockPos pos, Direction side, ResourceLocation coverDefinitionId) {
            return holder.getPos().equals(pos) &&
                    holder.getSide() == side &&
                    holder.getCoverDefinitionId().equals(coverDefinitionId);
        }

        @Override
        public void receiveEnderLinkChannelList(List<VirtualEntry> entries, HolderLookup.Provider registries) {
            channelEntries = entries.toArray(VirtualEntry[]::new);
        }

        private void initWidgets() {
            int currentX = 0;
            UIElement titleGroup = UITemplate.setBounds(new UIElement(), 10, 5, GROUP_WIDTH, 20);

            addChild(titleGroup);
            addChild(mainGroup);
            addChild(channelsGroup);
            addChild(UITemplate.bindPlayerInventory(player.getInventory(), GuiTextures.SLOT, 7, 137, true));

            channelsGroup.setVisible(false);
            titleGroup.addChild(createToggleButton());
            titleGroup.addChild(createLabel(15, 3, GROUP_WIDTH - 15, 10, cover.getUITitle(), true));

            mainChannelGroup.addChild(createToggleButtonForPrivacy(currentX));
            currentX += WIDGET_BOARD + 2;
            mainChannelGroup.addChild(createColorBlockElement(currentX, cover::getColor));
            currentX += WIDGET_BOARD + 2;
            MachineWidgets.addConfirmedInput(mainChannelGroup, currentX, 0, TOTAL_WIDTH - currentX - WIDGET_BOARD - 2,
                    WIDGET_BOARD, "cover.ender_fluid_link.tooltip.channel_name", () -> cover.colorStr,
                    AbstractEnderLinkCover::normalizeColorInput, value -> cover.setChannelColor(player, holder, value));
            MachineWidgets.addConfirmedInput(mainChannelGroup, 0, WIDGET_BOARD + 2, TOTAL_WIDTH, WIDGET_BOARD,
                    "cover.ender_fluid_link.tooltip.channel_description", this::getEntryDescription,
                    value -> value, value -> cover.setDescription(player, holder, value));

            mainGroup.addChild(mainChannelGroup);
            mainGroup.addChild(createWorkingEnabledButton());
            addEnumSelectorElements();
            mainGroup.addChild(
                    cover.addVirtualEntryElement(cover.getEntry(), 146, WIDGET_BOARD, WIDGET_BOARD,
                            WIDGET_BOARD, true));

            FilterHandler<?, ?> filterHandler = cover.getFilterHandler();
            if (filterHandler != null) {
                mainGroup.addChild(filterHandler.createFilterSlotUI(117, 108));
                mainGroup.addChild(filterHandler.createFilterConfigUI(10, 72, 156, 60));
            }
        }

        @Override
        public void screenTick() {
            if (channelEntries != displayedChannels) {
                displayedChannels = channelEntries;
                addChannelWidgets(Arrays.asList(channelEntries));
            }
            updateVisibility();
            super.screenTick();
        }

        private GTToggleButtonElement createToggleButton() {
            GTToggleButtonElement button = new GTToggleButtonElement(0, 0, 12, 12, GuiTextures.BUTTON_LIST,
                    () -> showChannels, this::setShowChannels)
                    .setShouldUseBaseBackground();
            button.style(style -> style.tooltips("cover.ender_fluid_link.tooltip.list_button"));
            return button;
        }

        @Contract("_ -> new")
        private @NotNull UIElement createToggleButtonForPrivacy(int currentX) {
            return GTEnumSelectorElement.selectable(currentX, 0, WIDGET_BOARD, WIDGET_BOARD, Permissions.values(),
                    cover::getPermission, value -> cover.setPermission(player, holder, value));
        }

        private ColorBlockElement createColorBlockElement(int currentX, IntSupplier colorSupplier) {
            return new ColorBlockElement(currentX, 0, WIDGET_BOARD, WIDGET_BOARD, colorSupplier);
        }

        @Contract(" -> new")
        private @NotNull GTToggleButtonElement createWorkingEnabledButton() {
            return new GTToggleButtonElement(116, 82, WIDGET_BOARD, WIDGET_BOARD, GuiTextures.BUTTON_POWER,
                    cover::isWorkingEnabled, value -> cover.setWorkingEnabled(player, holder, value));
        }

        private void addEnumSelectorElements() {
            mainGroup.addChild(GTEnumSelectorElement.selectable(146, 82, WIDGET_BOARD, WIDGET_BOARD,
                    List.of(IO.IN, IO.OUT), cover::getIo, value -> cover.setIo(player, holder, value)));
            mainGroup.addChild(GTEnumSelectorElement.selectable(146, 107, WIDGET_BOARD, WIDGET_BOARD,
                    ManualIOMode.VALUES, cover::getManualIOMode,
                    value -> cover.setManualIOMode(player, holder, value)));
        }

        private void addChannelWidgets(List<? extends VirtualEntry> entries) {
            channelsGroup.clearAllScrollViewChildren();
            channelsGroup.viewContainer.getLayout().height(entries.size() * CHANNEL_HEIGHT).flexShrink(0);
            int y = (CHANNEL_HEIGHT - BUTTON_SIZE) / 2;
            for (var entry : entries) {
                channelsGroup.addScrollViewChild(createChannelElement(entry, 3, y));
                y += CHANNEL_HEIGHT;
            }
        }

        private @NotNull UIElement createChannelElement(@NotNull VirtualEntry entry, int x, int y) {
            int currentX = 0;
            int margin = 2;
            int availableWidth = TOTAL_WIDTH - (BUTTON_SIZE + margin) * 3;
            String description = entry.getDescription();
            ChannelElement channel = new ChannelElement(x, y, TOTAL_WIDTH, BUTTON_SIZE,
                    () -> cover.getChannelName().equals(cover.getChannelName(entry)),
                    () -> cover.setChannelColor(player, holder, entry.getColorStr()));

            channel.addChild(new ColorBlockElement(currentX, 0, BUTTON_SIZE, BUTTON_SIZE,
                    () -> VirtualEntry.parseColor(entry.getColorStr())));
            currentX += BUTTON_SIZE + margin;

            GTLabelElement channelName = createLabel(BUTTON_SIZE + margin, !description.isEmpty() ? 1 : 5,
                    availableWidth, 8, Component.literal(entry.getColorStr()));
            channelName.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER));
            channel.addChild(channelName);
            currentX += availableWidth + margin;

            if (!description.isEmpty()) {
                GTLabelElement descriptionLabel = createLabel(BUTTON_SIZE + margin, 10, availableWidth, 8,
                        Component.literal(description));
                descriptionLabel.setFontSize(6.0f);
                descriptionLabel.setTextAlignHorizontal(Horizontal.CENTER);
                channel.addChild(descriptionLabel);
            }

            channel.addChild(cover.addVirtualEntryElement(entry, currentX, 0, BUTTON_SIZE, BUTTON_SIZE, false));
            currentX += BUTTON_SIZE + margin;

            GTButtonElement clearButton = new GTButtonElement(currentX, 0, BUTTON_SIZE, BUTTON_SIZE)
                    .setButtonIcon(GuiTextures.CLOSE_ICON, false).noText();
            clearButton.setOnClick(event -> cover.clearDescription(player, holder, entry));
            clearButton.style(style -> style.tooltips("cover.ender_fluid_link.tooltip.clear_button"));
            channel.addChild(clearButton);

            return channel;
        }

        private void setShowChannels(boolean showChannels) {
            this.showChannels = showChannels;
            updateVisibility();
            if (showChannels) {
                cover.requestChannels(player, holder);
            }
        }

        private void updateVisibility() {
            mainGroup.setVisible(!showChannels);
            channelsGroup.setVisible(showChannels);
        }

        private String getEntryDescription() {
            VirtualEntry entry = cover.getEntry();
            return entry == null ? "" : entry.getDescription();
        }
    }

    private static class ColorBlockElement extends UIElement {

        private static boolean showAlpha;

        private final IntSupplier colorSupplier;

        ColorBlockElement(int x, int y, int width, int height, IntSupplier colorSupplier) {
            this.colorSupplier = colorSupplier;
            UITemplate.setBounds(this, x, y, width, height);
            addEventListener(UIEvents.MOUSE_DOWN, event -> {
                showAlpha = !showAlpha;
                event.stopPropagation();
            });
        }

        @Override
        public void drawBackgroundAdditional(GUIContext guiContext) {
            super.drawBackgroundAdditional(guiContext);
            int x = Math.round(getPositionX()) + 1;
            int y = Math.round(getPositionY()) + 1;
            int width = Math.round(getSizeWidth()) - 2;
            int height = Math.round(getSizeHeight()) - 2;
            int color = colorSupplier.getAsInt();
            int displayedColor = showAlpha ? color : color | 0xFF000000;
            guiContext.graphics.fill(x, y, x + width, y + height, displayedColor);
            DrawerHelper.drawBorder(guiContext.graphics, x, y, width, height, 0xFF000000, 1);
        }
    }

    private static final class ChannelElement extends UIElement {

        private final BooleanSupplier selectedSupplier;
        private final Runnable onSelected;

        ChannelElement(int x, int y, int width, int height, BooleanSupplier selectedSupplier,
                       Runnable onSelected) {
            this.selectedSupplier = selectedSupplier;
            this.onSelected = onSelected;
            UITemplate.setBounds(this, x, y, width, height);
            addEventListener(UIEvents.MOUSE_DOWN, event -> {
                this.onSelected.run();
                event.stopPropagation();
            });
        }

        @Override
        public void drawBackgroundAdditional(GUIContext guiContext) {
            super.drawBackgroundAdditional(guiContext);
            if (selectedSupplier.getAsBoolean()) {
                DrawerHelper.drawBorder(guiContext.graphics, Math.round(getPositionX()) - 1,
                        Math.round(getPositionY()) - 1, Math.round(getSizeWidth()) + 2,
                        Math.round(getSizeHeight()) + 2, MachineUIStyles.palette().selectionBorder(), 1);
            }
        }
    }

    private static GTLabelElement createLabel(int x, int y, int width, int height, String text,
                                              boolean translate) {
        GTLabelElement label = new GTLabelElement(x, y, width, height, text, translate);
        styleLabel(label);
        return label;
    }

    private static GTLabelElement createLabel(int x, int y, int width, int height, Component text) {
        GTLabelElement label = new GTLabelElement(x, y, width, height, text);
        styleLabel(label);
        return label;
    }

    private static void styleLabel(GTLabelElement label) {
        label.usePaletteTextColor().textStyle(style -> style
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
    }
}
