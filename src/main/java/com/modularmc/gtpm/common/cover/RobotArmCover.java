package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.api.blockentity.ConfigCopyHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.cover.CoverDefinition;
import com.modularmc.gtpm.api.cover.filter.ItemFilter;
import com.modularmc.gtpm.api.cover.filter.SimpleItemFilter;
import com.modularmc.gtpm.api.gui.element.GTEnumSelectorElement;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.factory.UICoverHolder;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.annotations.ClientFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.common.cover.data.TransferMode;
import com.modularmc.gtpm.common.pipelike.item.ItemNetHandler;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;

@TransKey("cover.robotic_arm.title")
@EnUS("Robotic Arm Settings (%s)")
@ZhCN("机械臂设置（%s）")
@TransPrefix(valuePrefix = "cover.robotic_arm.transfer_mode.description")
@VariantEnUS(id = "0",
             value = "§eTransfer Any§r - in this mode, cover will transfer as many items matching its filter as possible.")
@VariantZhCN(id = "0", value = "§e任意传输§r-在此模式下，覆盖板将尽可能传输一切符合过滤设置的物品。")
@VariantEnUS(id = "1",
             value = "§eSupply Exact§r - in this mode, cover will supply items in portions specified in item filter slots (or variable under this button for tag filter). If amount of items is less than portion size, items won't be moved.")
@VariantZhCN(id = "1", value = "§e精确补给§r-在此模式下，覆盖板每次都会输入在物品过滤卡的过滤槽中指定（或者在标签过滤卡的按钮里指定）数量的物品。若物品的数量小于指定数量，则不会被输入。")
@VariantEnUS(id = "2",
             value = "§eKeep Exact§r - in this mode, cover will keep specified amount of items in the destination inventory, supplying additional amount of items if required.")
@VariantZhCN(id = "2", value = "§e保持补给§r-在此模式下，覆盖板将保持目标容器中指定物品的数量，需要物品时则供应相应量的物品。")
@VariantEnUS(id = "3",
             value = "§7Tip: left/right click on filter slots to change item amount,  use shift clicking to change amount faster.")
@VariantZhCN(id = "3", value = "§7小提示：左/右击过滤槽可以调整物品数量，同时按住Shift可以更快地调整。")
public class RobotArmCover extends ConveyorCover {

    @SaveField
    @SyncToClient
    @Getter
    protected TransferMode transferMode;

    @SaveField
    @SyncToClient
    @Getter
    protected int globalTransferLimit;
    private int itemsTransferBuffered;
    private final SnapshotJournal<Integer> quota = new SnapshotJournal<>() {

        @Override
        protected Integer createSnapshot() {
            return itemsTransferBuffered;
        }

        @Override
        protected void revertToSnapshot(Integer previous) {
            itemsTransferBuffered = previous;
        }
    };

    private @Nullable GTIntInputElement stackSizeInput;

    public RobotArmCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide, int tier,
                         int maxTransferRate) {
        super(definition, coverHolder, attachedSide, tier, maxTransferRate);
        setTransferMode(TransferMode.TRANSFER_ANY);
    }

    public RobotArmCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide, int tier) {
        this(definition, coverHolder, attachedSide, tier, CONVEYOR_SCALING.applyAsInt(tier));
    }

    @Override
    protected int doTransferItems(ResourceHandler<ItemResource> itemHandler, ResourceHandler<ItemResource> myItemHandler, int maxTransferAmount) {
        if (io == IO.OUT && itemHandler instanceof ItemNetHandler && transferMode == TransferMode.KEEP_EXACT) {
            return 0;
        }
        if (io == IO.IN && myItemHandler instanceof ItemNetHandler && transferMode == TransferMode.KEEP_EXACT) {
            return 0;
        }
        return switch (transferMode) {
            case TRANSFER_ANY -> moveInventoryItems(itemHandler, myItemHandler, maxTransferAmount);
            case TRANSFER_EXACT -> doTransferExact(itemHandler, myItemHandler, maxTransferAmount);
            case KEEP_EXACT -> doKeepExact(itemHandler, myItemHandler, maxTransferAmount);
        };
    }

    protected int doTransferExact(ResourceHandler<ItemResource> sourceInventory, ResourceHandler<ItemResource> targetInventory, int maxTransferAmount) {
        int remaining = maxTransferAmount;
        for (var item : countInventoryItemsByType(sourceInventory).values()) {
            int batch = getFilteredItemAmount(item.itemStack);
            if (batch <= 0 || item.totalCount < batch) continue;

            // Banking consumes this second's quota, even when the batch cannot move yet.
            int buffered = Math.min(batch, itemsTransferBuffered);
            int needed = batch - buffered;
            if (needed > remaining) {
                itemsTransferBuffered += remaining;
                return maxTransferAmount;
            }

            if (!moveInventoryItemsExact(sourceInventory, targetInventory, item, batch)) continue;
            itemsTransferBuffered -= buffered;
            remaining -= needed;
            if (remaining == 0) break;
        }
        return maxTransferAmount - remaining;
    }

    protected int doKeepExact(ResourceHandler<ItemResource> sourceInventory, ResourceHandler<ItemResource> targetInventory, int maxTransferAmount) {
        Map<ItemStack, GroupItemInfo> targetItemAmounts = countInventoryItemsByMatchSlot(targetInventory);
        Map<ItemStack, GroupItemInfo> sourceItemAmounts = countInventoryItemsByMatchSlot(sourceInventory);

        Iterator<ItemStack> iterator = sourceItemAmounts.keySet().iterator();
        while (iterator.hasNext()) {
            ItemStack filteredItem = iterator.next();
            GroupItemInfo sourceInfo = sourceItemAmounts.get(filteredItem);
            int itemToKeepAmount = getFilteredItemAmount(sourceInfo.itemStack);

            long itemAmount = 0;
            if (targetItemAmounts.containsKey(filteredItem)) {
                GroupItemInfo destItemInfo = targetItemAmounts.get(filteredItem);
                itemAmount = destItemInfo.totalCount;
            }
            if (itemAmount < itemToKeepAmount) {
                sourceInfo.totalCount = itemToKeepAmount - itemAmount;
            } else {
                iterator.remove();
            }
        }

        return moveInventoryItems(sourceInventory, targetInventory, sourceItemAmounts, maxTransferAmount);
    }

    private int getFilteredItemAmount(ItemStack itemStack) {
        if (!filterHandler.isFilterPresent())
            return globalTransferLimit;

        ItemFilter filter = filterHandler.getFilter();
        return filter.supportsAmounts() ? filter.testItemCount(itemStack) : globalTransferLimit;
    }

    /** Apply this endpoint's quota to one routed offer, including any previously banked allowance. */
    public int insertFromPipe(ResourceHandler<ItemResource> handler, ItemResource resource, int amount,
                              int allowance, TransactionContext transaction) {
        int batch = getFilteredItemAmount(resource.toStack(amount));
        return switch (transferMode) {
            case TRANSFER_ANY -> ResourceHandlerUtil.insertStacking(handler, resource, allowance, transaction);
            case KEEP_EXACT -> {
                var filter = filterHandler.getFilter();
                boolean ignoreComponents = filter instanceof SimpleItemFilter simple && simple.isIgnoreNbt();
                long remaining = batch;
                for (int i = 0; i < handler.size() && remaining > 0; i++) {
                    var stored = handler.getResource(i);
                    if (stored.isEmpty() || !(ignoreComponents ? stored.is(resource.getItem()) : stored.equals(resource))) continue;
                    if (stored.test(filter)) remaining -= handler.getAmountAsLong(i);
                }
                yield remaining > 0 ? ResourceHandlerUtil.insertStacking(handler, resource,
                        (int) Math.min(remaining, allowance), transaction) : 0;
            }
            case TRANSFER_EXACT -> {
                if (batch <= 0 || amount < batch) yield 0;
                int needed = batch - Math.min(batch, itemsTransferBuffered);
                if (allowance < needed) {
                    quota.updateSnapshots(transaction);
                    itemsTransferBuffered += allowance;
                    yield 0;
                }
                try (var offer = Transaction.open(transaction)) {
                    if (ResourceHandlerUtil.insertStacking(handler, resource, batch, offer) != batch) yield 0;
                    quota.updateSnapshots(offer);
                    itemsTransferBuffered -= batch - needed;
                    offer.commit();
                    yield batch;
                }
            }
        };
    }

    public void setGlobalTransferLimit(int globalTransferLimit) {
        int clamped = Math.min(Math.max(globalTransferLimit, 1), TransferMode.TRANSFER_EXACT.maxStackSize);
        if (this.globalTransferLimit != clamped) {
            this.globalTransferLimit = clamped;
            if (!coverHolder.isRemote()) markAsChanged();
        }
        configureStackSizeInput();
    }

    //////////////////////////////////////
    // *********** GUI ***********//
    //////////////////////////////////////

    @Override
    @NotNull
    protected String getUITitle() {
        return "cover.robotic_arm.title";
    }

    @Override
    protected void buildAdditionalUI(UIElement root, Player player, UICoverHolder holder) {
        root.addChild(GTEnumSelectorElement.selectable(146, 45, 20, 20, TransferMode.values(),
                this::getTransferMode, mode -> setTransferMode(player, holder, mode)));

        this.stackSizeInput = new GTIntInputElement(64, 45, 80, 20,
                this::getGlobalTransferLimit, value -> setGlobalTransferLimit(player, holder, value));
        configureStackSizeInput();
        root.addChild(this.stackSizeInput);
    }

    public void setTransferMode(TransferMode transferMode) {
        if (this.transferMode == transferMode) {
            configureStackSizeInput();
            return;
        }
        this.transferMode = transferMode;

        if (!coverHolder.isRemote()) markAsChanged();
        configureFilter();
    }

    @Override
    @ClientFieldChangeListener(fieldName = "transferMode")
    protected void configureFilter() {
        if (filterHandler.getFilter() instanceof SimpleItemFilter filter) {
            filter.setMaxStackSize(filter.isBlackList() ? 1 : transferMode.maxStackSize);
        }

        configureStackSizeInput();
    }

    private void configureStackSizeInput() {
        if (this.stackSizeInput == null)
            return;

        this.stackSizeInput.setVisible(shouldShowStackSize());
        if (transferMode == TransferMode.TRANSFER_ANY) return;
        this.stackSizeInput.setMin(1);
        this.stackSizeInput.setMax(this.transferMode.maxStackSize);
    }

    private boolean shouldShowStackSize() {
        if (this.transferMode == TransferMode.TRANSFER_ANY)
            return false;

        if (!this.filterHandler.isFilterPresent())
            return true;

        return !this.filterHandler.getFilter().supportsAmounts();
    }

    private void setTransferMode(Player player, UICoverHolder holder, TransferMode mode) {
        setTransferMode(mode);
        sendConfigAction(player, holder);
    }

    private void setGlobalTransferLimit(Player player, UICoverHolder holder, int value) {
        setGlobalTransferLimit(value);
        sendConfigAction(player, holder);
    }

    @RPCMethod
    public void configureRobotArm(TransferMode transferMode, int transferLimit) {
        setTransferMode(transferMode);
        setGlobalTransferLimit(transferLimit);
    }

    private void sendConfigAction(Player player, UICoverHolder holder) {
        if (player.level().isClientSide()) {
            holder.getCover().rpcToServer("configureRobotArm", getTransferMode(), getGlobalTransferLimit());
        }
    }

    @Override
    public SyncFieldData copyConfig(HolderLookup.Provider registries) {
        return ConfigCopyHelper.withFields(super.copyConfig(registries), fields -> fields
                .put(SyncFieldData.key("transferMode"),
                        transferMode.ordinal())
                .put(SyncFieldData.key("transferLimit"),
                        globalTransferLimit));
    }

    @Override
    public void pasteConfig(ServerPlayer player, HolderLookup.Provider registries, SyncFieldData config) {
        setTransferMode(TransferMode.values()[ConfigCopyHelper.getInt(config, "transferMode")]);
        setGlobalTransferLimit(ConfigCopyHelper.getInt(config, "transferLimit"));
        super.pasteConfig(player, registries, config);
    }
}
