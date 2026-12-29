package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTPhantomItemSlotElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.item.datacomponents.CreativeMachineInfo;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.gui.creative.CreativeMachinePage;
import com.modularmc.gtpm.utils.ExtendedUseOnContext;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import lombok.Getter;

import java.util.List;

@TransVariants(keyPrefix = "gtpm.creative.chest",
               value = {
                       @Variant(id = "ipc",
                                source = "Items per Cycle",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "每次输出物品数")),
                       @Variant(id = "tpc",
                                source = "Ticks per Cycle",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "输出间隔（tick）")),
                       @Variant(id = "item",
                                source = "Item",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "物品")),
               })
public class CreativeChestMachine extends QuantumChestMachine {

    @Getter
    @SaveField
    @SyncBoth
    private int itemsPerCycle;
    @Getter
    @SaveField
    @SyncBoth
    private int ticksPerCycle = 1;

    public CreativeChestMachine(BlockEntityCreationInfo info) {
        super(info, -1);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) autoOutput.setTicksPerCycle(ticksPerCycle);
    }

    @Override
    protected ItemCache createCacheItemHandler() {
        return new InfiniteCache();
    }

    @RPCMethod
    public void setCreativeChestItem(ItemStack item) {
        stored = item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
        onItemChanged();
    }

    @ServerFieldChangeListener(fieldName = "ticksPerCycle")
    private void onTicksPerCycleChanged(int oldValue, int newValue) {
        autoOutput.setTicksPerCycle(newValue);
    }

    @Override
    public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        var heldItem = context.getItemInHand();
        var player = context.getPlayer();

        if (context.getClickedFace() != getFrontFacing() || isRemote()) {
            return InteractionResult.PASS;
        }
        // Clear item if empty hand + shift-rclick
        if (player.getItemInHand(context.getHand()).isEmpty() && player.isShiftKeyDown() && !stored.isEmpty()) {
            setCreativeChestItem(ItemStack.EMPTY);
            return InteractionResult.SUCCESS;
        }
        return super.onUseWithItem(context);
    }

    private GTPhantomItemSlotElement createStoredItemSlot(Player player, MachineUIHolder holder) {
        GTPhantomItemSlotElement slot = new GTPhantomItemSlotElement(this::getStored,
                stack -> setStoredItem(player, holder, stack), () -> 1);
        slot.setBackgroundTexture(GuiTextures.SLOT);
        slot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (!player.level().isClientSide()) {
                return;
            }
            if (event.button == 0) {
                ItemStack carried = player.containerMenu.getCarried();
                if (!carried.isEmpty()) {
                    slot.setItem(carried.copyWithCount(1));
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                }
            } else if (event.button == 1 && !stored.isEmpty()) {
                slot.setItem(ItemStack.EMPTY);
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        });
        return slot;
    }

    IFancyConfiguratorButton.Toggle createWorkingEnabledConfigurator() {
        return new IFancyConfiguratorButton.Toggle(
                GuiTextures.BUTTON_POWER.getSubTexture(0, 0, 1, 0.5),
                GuiTextures.BUTTON_POWER.getSubTexture(0, 0.5, 1, 0.5),
                this::isWorkingEnabled,
                (event, pressed) -> {
                    setWorkingEnabled(pressed);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                })
                .setTooltipsSupplier(pressed -> List.of(Component.translatable(
                        pressed ? "behaviour.soft_hammer.enabled" : "behaviour.soft_hammer.disabled")));
    }

    private void setStoredItem(Player player, MachineUIHolder holder, ItemStack item) {
        setCreativeChestItem(item);
        if (player.level().isClientSide()) {
            ItemStack storedItem = item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
            holder.getMachine().rpcToServer("setCreativeChestItem", storedItem);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput componentInput) {
        super.applyImplicitComponents(componentInput);
        CreativeMachineInfo info = componentInput.get(GTDataComponents.CREATIVE_MACHINE_INFO);
        if (info != null) {
            itemsPerCycle = info.outputPerCycle();
            ticksPerCycle = info.ticksPerCycle();
        }
    }

    @Override
    public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(GTDataComponents.CREATIVE_MACHINE_INFO, new CreativeMachineInfo(itemsPerCycle, ticksPerCycle));
    }

    private class InfiniteCache extends ItemCache {

        public InfiniteCache() {
            super();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return stored;
        }

        @Override
        public void setStackInSlot(int index, ItemStack stack) {
            setCreativeChestItem(stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!stored.isEmpty() && ItemStack.isSameItemSameComponents(stored, stack)) return ItemStack.EMPTY;
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!stored.isEmpty()) return stored.copyWithCount(itemsPerCycle);
            return ItemStack.EMPTY;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        var slot = createStoredItemSlot(shell.getOpeningPlayer(), shell.getHolder(this));
        var page = CreativeMachinePage.storage(slot, "gtpm.creative.chest.item",
                this::isWorkingEnabled, this::setWorkingEnabled);
        page.output("gtpm.creative.chest.ipc", () -> itemsPerCycle, value -> itemsPerCycle = value);
        page.interval("gtpm.creative.chest.tpc", this::getTicksPerCycle, value -> ticksPerCycle = value);
        return page;
    }

    @Override
    public int getPageWidth() {
        return CreativeMachinePage.STORAGE_WIDTH;
    }

    @Override
    public int getPageHeight() {
        return CreativeMachinePage.STORAGE_HEIGHT;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        configuratorPanel.attachConfigurators(createWorkingEnabledConfigurator());
    }
}
