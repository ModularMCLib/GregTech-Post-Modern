package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.BulkRecipeOutput;
import com.modularmc.gtpm.api.recipe.handler.BulkRecipeInput;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;

public class NotifiableItemStackHandler extends NotifiableRecipeHandlerTrait<SizedIngredient>
                                        implements BulkRecipeInput, BulkRecipeOutput, ICapabilityTrait.Items {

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
        try (var transaction = Transaction.openRoot()) {
            ObjectArrayList<Content> left = null;
            for (var entry : entries) {
                var item = ((SizedIngredient) entry.content).ingredient();
                if (item.isEmpty()) continue;
                long amount = entry.amount();
                long remaining = transfer(recipeStorage(), io, item, amount, transaction);
                if (remaining == 0) continue;
                if (left == null) left = new ObjectArrayList<>(entries.size());
                left.add(remaining == amount ? entry : entry.withAmount(remaining));
            }
            if (!simulate) transaction.commit();
            return left == null ? List.of() : left;
        } finally {
            if (!simulate) endTransfer();
        }
    }

    private static long transfer(ResourceHandler<ItemResource> storage, IO io, Ingredient ingredient, long remaining,
                                 TransactionContext transaction) {
        if (io == IO.IN) {
            for (int slot = 0; slot < storage.size() && remaining > 0; slot++) {
                var resource = storage.getResource(slot);
                if (!resource.isEmpty() && resource.test(ingredient)) {
                    remaining -= GTTransferUtils.extract(storage, slot, resource, remaining, transaction);
                }
            }
        } else {
            var output = RecipeHelper.itemStacks(ingredient).findFirst().orElse(ItemStack.EMPTY);
            if (output.isEmpty()) return remaining;
            remaining -= GTTransferUtils.insertStacking(storage, ItemResource.of(output), remaining, transaction);
        }
        return remaining;
    }

    @Override
    public List<SizedIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedIngredient> left,
                                                   boolean simulate) {
        if (!simulate) beginTransfer();
        try {
            return handleRecipe(io, recipe, left, simulate, handlerIO, recipeStorage());
        } finally {
            if (!simulate) endTransfer();
        }
    }

    // TODO: See if implementable in outside callers and unstatic; or move to different common class if not
    // Notable caller is ItemRecipeHandler, used for MinerLogic
    public static List<SizedIngredient> handleRecipe(IO io, GTRecipe recipe, List<SizedIngredient> left,
                                                     boolean simulate,
                                                     IO handlerIO, ResourceHandler<ItemResource> storage) {
        if (!handlerIO.support(io)) return left;
        if (io != IO.IN && io != IO.OUT) return left;

        try (var transaction = Transaction.openRoot()) {
            for (var it = left.listIterator(); it.hasNext();) {
                var ingredient = it.next();
                var item = ingredient.ingredient();
                int amount = ingredient.count();
                if (item.getCustomIngredient() instanceof IntProviderIngredient provider) {
                    item = provider.getInner();
                    amount = simulate ? provider.getCountProvider().maxInclusive() :
                            provider.getCountProvider().sample(GTValues.RNG);
                }
                if (amount <= 0 || item.isEmpty()) {
                    it.remove();
                    continue;
                }
                int remaining = (int) transfer(storage, io, item, amount, transaction);
                if (remaining == 0) it.remove();
                else if (remaining != ingredient.count() || item != ingredient.ingredient()) {
                    it.set(new SizedIngredient(item, remaining));
                }
            }
            if (!simulate) transaction.commit();
        }
        return left;
    }

    @Override
    public RecipeCapability<SizedIngredient> getCapability() {
        return ItemRecipeCapability.CAP;
    }

    protected ResourceHandler<ItemResource> recipeStorage() {
        return storage;
    }

    @Override
    public int size() {
        return recipeStorage().size();
    }

    @Override
    public int getSize() {
        return size();
    }

    @Override
    public List<Object> getContents() {
        var stacks = new ObjectArrayList<Object>(size());
        for (int i = 0; i < size(); i++) {
            var stack = ItemUtil.getStack(this, i);
            if (!stack.isEmpty()) stacks.add(stack);
        }
        return stacks;
    }

    @Override
    public double getTotalContentAmount() {
        long amount = 0;
        for (int i = 0; i < size(); i++) amount += getAmountAsLong(i);
        return amount;
    }

    public boolean isEmpty() {
        return ResourceHandlerUtil.isEmpty(this);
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
    public ItemResource getResource(int index) {
        return recipeStorage().getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return recipeStorage().getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return recipeStorage().getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return recipeStorage().isValid(index, resource);
    }

    @Override
    public long insert(int index, ItemResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? storage.insert(index, resource, amount, transaction) : 0;
    }

    @Override
    public long extract(int index, ItemResource resource, long amount, TransactionContext transaction) {
        return canCapOutput() ? storage.extract(index, resource, amount, transaction) : 0;
    }

    public void dropInventoryInWorld() {
        storage.dropInventoryInWorld(getLevel(), getMachine().getBlockPos());
    }

    @Override
    public void onMachineDestroyed() {
        if (shouldDropInventoryInWorld) dropInventoryInWorld();
    }
}
