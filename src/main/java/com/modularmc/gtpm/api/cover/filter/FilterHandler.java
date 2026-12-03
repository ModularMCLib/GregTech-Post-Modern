package com.modularmc.gtpm.api.cover.filter;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.sync.StreamAccessor;
import com.modularmc.gtpm.api.machine.MachineCoverContainer;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.sync_system.SyncDataHolder;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.common.data.GTDataComponents;

import com.lowdragmc.lowdraglib2.gui.sync.SyncValue;
import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEmitter;
import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.syncdata.AccessorRegistries;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public abstract class FilterHandler<T, F extends Filter<T, F>> implements ISyncManaged {

    private record FilterConfiguration(int revision, ItemStack item) {

        private static final StreamCodec<RegistryFriendlyByteBuf, FilterConfiguration> STREAM_CODEC = StreamCodec
                .composite(ByteBufCodecs.VAR_INT, FilterConfiguration::revision,
                        ItemStack.OPTIONAL_STREAM_CODEC, FilterConfiguration::item, FilterConfiguration::new);
    }

    static {
        AccessorRegistries.registerAccessor(new StreamAccessor<>(FilterConfiguration.class,
                FilterConfiguration.STREAM_CODEC));
    }

    @Getter
    private final SyncDataHolder syncDataHolder = new SyncDataHolder(this);

    private final ISyncManaged container;

    @SaveField
    @SyncToClient
    @Getter
    private ItemStack filterItem = ItemStack.EMPTY;

    private @Nullable F filter;
    private @Nullable CustomItemStackHandler filterSlot;
    private int filterRevision;
    private @Nullable FilterConfiguration publishedConfiguration;

    private Consumer<F> onFilterLoaded = (filter) -> {};
    private Consumer<F> onFilterRemoved = (filter) -> {};
    private Consumer<F> onFilterUpdated = (filter) -> {};

    public FilterHandler(ISyncManaged container) {
        this.container = container;
    }

    protected abstract F loadFilter(ItemStack filterItem);

    protected abstract F getEmptyFilter();

    protected abstract boolean canInsertFilterItem(ItemStack itemStack);

    //////////////////////////////////
    // ***** PUBLIC API ******//
    //////////////////////////////////

    public UIElement createFilterSlotUI(int xPos, int yPos) {
        GTItemSlotElement slot = new GTItemSlotElement(getFilterSlot(), 0)
                .setBackgroundTexture(GuiTextures.group(GuiTextures.SLOT, GuiTextures.FILTER_SLOT_OVERLAY));
        return UITemplate.setBounds(slot, xPos, yPos, 18, 18);
    }

    public UIElement createFilterConfigUI(int xPos, int yPos, int width, int height) {
        return UITemplate.setBounds(new FilterConfigElement(), xPos, yPos, width, height);
    }

    public boolean isFilterPresent() {
        return filter != null || !filterItem.isEmpty();
    }

    public F getFilter() {
        if (this.filter == null) {
            if (this.filterItem.isEmpty()) {
                return getEmptyFilter();
            } else {
                loadFilterFromItem();
            }
        }

        return this.filter;
    }

    public boolean test(T resource) {
        return getFilter().test(resource);
    }

    public FilterHandler<T, F> onFilterLoaded(Consumer<F> onFilterLoaded) {
        this.onFilterLoaded = onFilterLoaded;
        return this;
    }

    public FilterHandler<T, F> onFilterRemoved(Consumer<F> onFilterRemoved) {
        this.onFilterRemoved = onFilterRemoved;
        return this;
    }

    public FilterHandler<T, F> onFilterUpdated(Consumer<F> onFilterUpdated) {
        this.onFilterUpdated = onFilterUpdated;
        return this;
    }

    ///////////////////////////////////////
    // ***** FILTER HANDLING ******//
    ///////////////////////////////////////

    private CustomItemStackHandler getFilterSlot() {
        if (this.filterSlot == null) {
            this.filterSlot = new CustomItemStackHandler(this.filterItem) {

                @Override
                public int getSlotLimit(int slot) {
                    return 1;
                }
            };

            this.filterSlot.setFilter(this::canInsertFilterItem);
            this.filterSlot.setNonMutatingEmptySlotCapacityQueryEnabled(true);
            this.filterSlot.setOnContentsChanged(this::updateFilter);
        }

        return this.filterSlot;
    }

    public void setFilterItem(ItemStack item) {
        getFilterSlot().setStackInSlot(0, item);
    }

    private void updateFilter() {
        ItemStack current = getFilterSlot().getStackInSlot(0);
        if (GTPM.isClientThread() || current == filterItem) return;

        filterRevision++;
        loadFilterFromItem(current);
        markFilterItemChanged();
    }

    private void markFilterItemChanged() {
        publishedConfiguration = null;
        syncDataHolder.markClientSyncFieldDirty("filterItem");
    }

    private FilterConfiguration getPublishedConfiguration() {
        if (publishedConfiguration == null) {
            publishedConfiguration = new FilterConfiguration(filterRevision, filterItem.copy());
        }
        return publishedConfiguration;
    }

    private void loadFilterFromItem(ItemStack item) {
        this.filterItem = item;
        if (this.filter != null) {
            F removedFilter = this.filter;
            this.filter = null;
            this.onFilterRemoved.accept(removedFilter);
        }
        loadFilterFromItem();
    }

    private void loadFilterFromItem() {
        if (!this.filterItem.isEmpty()) {
            this.filter = loadFilter(this.filterItem);
            filter.setOnUpdated(updated -> {
                this.onFilterUpdated.accept(updated);
                if (!GTPM.isClientThread()) markFilterItemChanged();
            });
            if (filter instanceof SmartItemFilter smart && !filterItem.has(GTDataComponents.SMART_ITEM_FILTER) &&
                    container instanceof CoverBehavior cover &&
                    cover.coverHolder instanceof MachineCoverContainer mcc) {
                var machine = MetaMachine.getMachine(mcc.getLevel(), mcc.getBlockPos());
                if (machine != null) {
                    smart.setModeFromMachine(machine.getDefinition().getName());
                }
            }
            this.onFilterLoaded.accept(this.filter);
        }
    }

    private final class FilterConfigElement extends UIElement {

        private final SyncValue<FilterConfiguration> configuration;
        private final RPCEmitter itemMatch;
        private final RPCEmitter fluidMatch;
        private final RPCEmitter option;
        private final RPCEmitter tagEdit;
        private final RPCEmitter smartMode;
        private @Nullable FilterConfiguration appliedConfiguration;
        private ItemStack displayedItem = ItemStack.EMPTY;

        FilterConfigElement() {
            boolean remote = GTPM.isClientThread();
            configuration = new SyncValue<>("filter_configuration", FilterConfiguration.class,
                    new FilterConfiguration(-1, ItemStack.EMPTY));
            configuration.setToSync(!remote);
            configuration.setAcceptSync(remote);
            configuration.setValueProvider(FilterHandler.this::getPublishedConfiguration);
            addSyncValue(configuration);

            // Keep the RPCs on the menu's permanent element. Its editor can change when the filter slot changes.
            itemMatch = addRPCEvent(RPCEventBuilder.simple(Integer.class, Integer.class, ItemStack.class,
                    (revision, index, stack) -> {
                        if (revision == filterRevision && getFilter() instanceof SimpleItemFilter simple) {
                            simple.syncMatchSlot(index, stack);
                        }
                    }));
            fluidMatch = addRPCEvent(RPCEventBuilder.simple(Integer.class, Integer.class, FluidStack.class,
                    (revision, index, stack) -> {
                        if (revision == filterRevision && getFilter() instanceof SimpleFluidFilter simple) {
                            simple.syncMatchSlot(index, stack);
                        }
                    }));
            option = addRPCEvent(RPCEventBuilder.simple(Integer.class, Boolean.class, Boolean.class,
                    (revision, blacklist, value) -> {
                        if (revision != filterRevision) return;
                        if (getFilter() instanceof SimpleItemFilter simple) simple.setOption(blacklist, value);
                        if (getFilter() instanceof SimpleFluidFilter simple) simple.setOption(blacklist, value);
                    }));
            tagEdit = addRPCEvent(RPCEventBuilder.simple(Integer.class, String.class, (revision, expression) -> {
                if (revision == filterRevision && getFilter() instanceof TagFilter<?, ?> tag) {
                    tag.applyExpressionEdit(expression);
                }
            }));
            smartMode = addRPCEvent(RPCEventBuilder.simple(Integer.class, SmartItemFilter.SmartFilteringMode.class,
                    (revision, mode) -> {
                        if (revision == filterRevision && getFilter() instanceof SmartItemFilter smart) {
                            smart.setFilterMode(mode);
                        }
                    }));
        }

        @Override
        public void screenTick() {
            applyConfiguration(configuration.getValue());
            super.screenTick();
        }

        private void applyConfiguration(FilterConfiguration state) {
            if (state == appliedConfiguration) return;
            int revision = state.revision();
            if (appliedConfiguration != null && revision == appliedConfiguration.revision()) {
                // Acknowledge edits without replacing the editor while its text field has focus.
                if (filter instanceof TagFilter<?, ?> && isChildFocused()) return;
                if (ItemStack.matches(state.item(), displayedItem)) {
                    appliedConfiguration = state;
                    return;
                }
            }
            appliedConfiguration = state;
            displayedItem = state.item().copy();
            clearAllChildren();
            loadFilterFromItem(displayedItem);
            if (filter instanceof SimpleItemFilter simple) {
                addChild(simple.openConfigurator(0, 0,
                        (index, stack) -> itemMatch.send(revision, index, stack),
                        (blacklist, value) -> option.send(revision, blacklist, value)));
            } else if (filter instanceof SimpleFluidFilter simple) {
                addChild(simple.openConfigurator(0, 0,
                        (index, stack) -> fluidMatch.send(revision, index, stack),
                        (blacklist, value) -> option.send(revision, blacklist, value)));
            } else if (filter instanceof TagFilter<?, ?> tag) {
                addChild(tag.openConfigurator(0, 0, expression -> tagEdit.send(revision, expression)));
            } else if (filter instanceof SmartItemFilter smart) {
                addChild(smart.openConfigurator(0, 0, mode -> smartMode.send(revision, mode)));
            } else if (filter != null) {
                addChild(filter.openConfigurator(0, 0));
            }
        }
    }

    @Override
    public @Nullable ISyncManaged getParentSyncObject() {
        return container;
    }
}
