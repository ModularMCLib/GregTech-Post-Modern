package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.BulkRecipeOutput;
import com.modularmc.gtpm.api.recipe.handler.BulkRecipeInput;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.api.transfer.item.ItemExportSource;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;

public class NotifiableItemStackHandler extends NotifiableRecipeHandlerTrait<SizedIngredient>
                                        implements BulkRecipeInput, BulkRecipeOutput, ICapabilityTrait,
                                        IItemHandlerModifiable,
                                        ItemExportSource {

    public static final MachineTraitType<NotifiableItemStackHandler> TYPE = new MachineTraitType<>(
            NotifiableItemStackHandler.class);

    @Override
    public MachineTraitType<NotifiableItemStackHandler> getTraitType() {
        return TYPE;
    }

    @Getter
    public final IO handlerIO;
    @Getter
    public final IO capabilityIO;
    @SaveField
    @SyncToClient
    public final CustomItemStackHandler storage;
    @Accessors(fluent = true)
    @Getter
    @Setter
    private boolean shouldSearchContent = true;
    private @Nullable Boolean isEmpty;
    private boolean exporting;
    @Accessors(fluent = true)
    @Getter
    @Setter
    private boolean shouldDropInventoryInWorld = true;

    public NotifiableItemStackHandler(int slots, IO handlerIO, IO capabilityIO,
                                      IntFunction<CustomItemStackHandler> storageFactory) {
        super();
        this.handlerIO = handlerIO;
        this.storage = storageFactory.apply(slots);
        this.capabilityIO = capabilityIO;
        this.storage.setOnContentsChanged(this::onContentsChanged);
    }

    public NotifiableItemStackHandler(int slots, IO handlerIO, IO capabilityIO) {
        this(slots, handlerIO, capabilityIO, CustomItemStackHandler::new);
    }

    public NotifiableItemStackHandler(int slots, IO handlerIO) {
        this(slots, handlerIO, handlerIO);
    }

    public NotifiableItemStackHandler setFilter(Predicate<ItemStack> filter) {
        this.storage.setFilter(filter);
        return this;
    }

    public void onContentsChanged() {
        isEmpty = null;
        syncDataHolder.markClientSyncFieldDirty("storage");
        notifyListeners();
    }

    @Override
    public List<Content> insertBulk(List<Content> products, boolean simulate) {
        return transferBulk(IO.OUT, products, simulate);
    }

    @Override
    public List<Content> extractBulk(List<Content> demands, boolean simulate) {
        return transferBulk(IO.IN, demands, simulate);
    }

    private List<Content> transferBulk(IO io, List<Content> entries, boolean simulate) {
        if (!handlerIO.support(io)) return entries;
        if (!simulate) beginTransfer();
        try {
            ObjectArrayList<Content> left = null;
            ItemStack[] preview = simulate && entries.size() > 1 ? new ItemStack[storage.getSlots()] : null;
            for (var entry : entries) {
                var item = ((SizedIngredient) entry.content).ingredient();
                long amount = entry.amount();
                long remaining;
                if (io == IO.IN) {
                    if (item.hasNoItems()) continue;
                    remaining = extractInput(storage, item, amount, simulate, preview);
                } else {
                    var stacks = item.getItems();
                    if (stacks.length == 0 || stacks[0].isEmpty()) continue;
                    remaining = insertOutput(storage, stacks[0], amount, simulate, preview);
                }
                if (remaining == 0) continue;
                if (left == null) left = new ObjectArrayList<>(entries.size());
                left.add(remaining == amount ? entry : entry.withAmount(remaining));
            }
            return left == null ? List.of() : left;
        } finally {
            if (!simulate) endTransfer();
        }
    }

    private static long extractInput(CustomItemStackHandler storage, Ingredient item, long amount,
                                     boolean simulate, ItemStack @Nullable [] preview) {
        for (int slot = 0; slot < storage.getSlots() && amount > 0; slot++) {
            var current = preview != null && preview[slot] != null ? preview[slot] :
                    storage.getStackInSlot(slot);
            if (current.isEmpty() || !item.test(current)) continue;
            int taken = storage.extractItem(slot, (int) Math.min(current.getCount(), amount), simulate).getCount();
            if (preview != null && taken > 0) preview[slot] = current.copyWithCount(current.getCount() - taken);
            amount -= taken;
        }
        return amount;
    }

    @Override
    public List<SizedIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedIngredient> left,
                                                   boolean simulate) {
        if (!simulate) beginTransfer();
        try {
            return handleRecipe(io, recipe, left, simulate, handlerIO, storage);
        } finally {
            if (!simulate) endTransfer();
        }
    }

    // TODO: See if implementable in outside callers and unstatic; or move to different common class if not
    // Notable caller is ItemRecipeHandler, used for MinerLogic
    public static List<SizedIngredient> handleRecipe(IO io, GTRecipe recipe, List<SizedIngredient> left,
                                                     boolean simulate,
                                                     IO handlerIO, CustomItemStackHandler storage) {
        if (!handlerIO.support(io)) return left;
        if (io != IO.IN && io != IO.OUT) return left;

        ItemStack[] preview = simulate && left.size() > 1 ? new ItemStack[storage.getSlots()] : null;
        for (var it = left.listIterator(); it.hasNext();) {
            var ingredient = it.next();
            var item = ingredient.ingredient();
            int amount = ingredient.count();
            if (item.getCustomIngredient() instanceof IntProviderIngredient provider) {
                item = provider.getInner();
                amount = simulate ? provider.getCountProvider().getMaxValue() :
                        provider.getCountProvider().sample(GTValues.RNG);
            }
            if (amount <= 0 || item.hasNoItems()) {
                it.remove();
                continue;
            }

            if (io == IO.OUT) {
                ItemStack[] stacks = item.getItems();
                if (stacks.length == 0 || stacks[0].isEmpty()) {
                    it.remove();
                    continue;
                }
                amount = (int) insertOutput(storage, stacks[0], amount, simulate, preview);
            } else {
                amount = (int) extractInput(storage, item, amount, simulate, preview);
            }
            if (amount == 0) it.remove();
            else if (amount != ingredient.count() || item != ingredient.ingredient()) {
                it.set(new SizedIngredient(item, amount));
            }
        }
        return left;
    }

    private static long insertOutput(CustomItemStackHandler storage, ItemStack item, long remaining,
                                     boolean simulate, ItemStack @Nullable [] preview) {
        for (int pass = 0; pass < 2; pass++) {
            for (int slot = 0; slot < storage.getSlots(); slot++) {
                var current = preview != null && preview[slot] != null ? preview[slot] : storage.getStackInSlot(slot);
                if (pass == 0 ? current.isEmpty() || !ItemStack.isSameItemSameComponents(current, item) :
                        !current.isEmpty())
                    continue;
                int space = Math.min(item.getMaxStackSize(), storage.getSlotLimit(slot)) - current.getCount();
                if (space <= 0) continue;
                int offered = (int) Math.min(space, remaining);
                int inserted = offered - storage.insertItem(slot, item.copyWithCount(offered), simulate).getCount();
                if (inserted <= 0) continue;
                if (preview != null) preview[slot] = item.copyWithCount(current.getCount() + inserted);
                remaining -= inserted;
                if (remaining == 0) return 0;
            }
        }
        return remaining;
    }

    @Override
    public RecipeCapability<SizedIngredient> getCapability() {
        return ItemRecipeCapability.CAP;
    }

    public int getSlots() {
        return storage.getSlots();
    }

    @Override
    public int getSize() {
        return getSlots();
    }

    @Override
    public List<Object> getContents() {
        var stacks = new ObjectArrayList<Object>(getSlots());
        for (int i = 0; i < getSlots(); ++i) {
            ItemStack stack = getStackInSlot(i);
            if (!stack.isEmpty()) {
                stacks.add(stack);
            }
        }
        return stacks;
    }

    @Override
    public double getTotalContentAmount() {
        long amount = 0;
        for (int i = 0; i < getSlots(); ++i) {
            ItemStack stack = getStackInSlot(i);
            if (!stack.isEmpty()) {
                amount += stack.getCount();
            }
        }
        return amount;
    }

    public boolean isEmpty() {
        if (isEmpty == null) {
            isEmpty = true;
            for (int i = 0; i < storage.getSlots(); i++) {
                if (!storage.getStackInSlot(i).isEmpty()) {
                    isEmpty = false;
                    break;
                }
            }
        }
        return isEmpty;
    }

    /**
     * Offers a detached stack and debits only the receiver's actual acceptance. Called on the server thread.
     * A receiver may synchronously query our output capability again while processing the offer.
     */
    @Override
    public int exportItems(IItemHandler target, Predicate<ItemStack> allowed, int limit) {
        if (exporting || target == this || target == storage || !canCapOutput()) return 0;
        int sent = 0;
        for (int slot = 0; slot < getSlots() && sent < limit; slot++) {
            var stored = getStackInSlot(slot);
            if (stored.isEmpty() || !allowed.test(stored)) continue;
            var offer = extractItem(slot, limit - sent, true);
            if (offer.isEmpty()) continue;
            int amount = offer.getCount();
            exporting = true;
            try {
                var left = ItemHandlerHelper.insertItemStacked(target, offer == stored ? offer.copy() : offer, false);
                int accepted = amount - left.getCount();
                if (accepted < 0 || !left.isEmpty() && !ItemStack.isSameItemSameComponents(stored, left)) {
                    throw new IllegalStateException("Invalid item receipt from " + target);
                }
                if (accepted == 0) continue;
                if (storage.extractItem(slot, accepted, false).getCount() != accepted) {
                    throw new IllegalStateException("Item output changed during transfer in slot " + slot);
                }
                sent += accepted;
            } finally {
                exporting = false;
            }
        }
        return sent;
    }

    public void exportToNearby(Direction... facings) {
        if (isEmpty()) return;
        var level = getMachine().getLevel();
        var pos = getMachine().getBlockPos();
        for (Direction facing : facings) {
            var filter = getMachine().getItemCapFilter(facing, IO.OUT);
            GTTransferUtils.getAdjacentItemHandler(level, pos, facing)
                    .ifPresent(adj -> GTTransferUtils.transferItemsFiltered(this, adj, filter));
        }
    }

    public void importFromNearby(Direction... facings) {
        var level = getMachine().getLevel();
        var pos = getMachine().getBlockPos();
        for (Direction facing : facings) {
            var filter = getMachine().getItemCapFilter(facing, IO.IN);
            GTTransferUtils.getAdjacentItemHandler(level, pos, facing)
                    .ifPresent(adj -> GTTransferUtils.transferItemsFiltered(adj, this, filter));
        }
    }

    //////////////////////////////////////
    // ******* Capability ********//
    //////////////////////////////////////
    @Override
    public ItemStack getStackInSlot(int slot) {
        return storage.getStackInSlot(slot);
    }

    @Override
    public void setStackInSlot(int index, ItemStack stack) {
        storage.setStackInSlot(index, stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (canCapInput()) {
            return storage.insertItem(slot, stack, simulate);
        }
        return stack;
    }

    public ItemStack insertItemInternal(int slot, ItemStack stack, boolean simulate) {
        return storage.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!exporting && canCapOutput()) {
            return storage.extractItem(slot, amount, simulate);
        }
        return ItemStack.EMPTY;
    }

    public ItemStack extractItemInternal(int slot, int amount, boolean simulate) {
        return storage.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return storage.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return storage.isItemValid(slot, stack);
    }

    public void dropInventoryInWorld() {
        storage.dropInventoryInWorld(getLevel(), getMachine().getBlockPos());
    }

    @Override
    public void onMachineDestroyed() {
        if (shouldDropInventoryInWorld) dropInventoryInWorld();
    }
}
