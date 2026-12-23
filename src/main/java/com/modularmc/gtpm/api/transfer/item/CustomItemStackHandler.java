package com.modularmc.gtpm.api.transfer.item;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.managed.ManagedStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.ItemStackHandler;

import com.mojang.serialization.Codec;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Predicate;

public class CustomItemStackHandler extends ItemStackHandler implements NonMutatingItemCapacity, ManagedStorage {

    static {
        FieldCodecs.registerContextual(CustomItemStackHandler.class, context -> context.currentValue().codec(),
                context -> ItemStack.OPTIONAL_LIST_STREAM_CODEC.map(
                        items -> context.currentValue().replaceContents(items),
                        handler -> handler.stacks),
                handler -> handler.isEmpty() ? handler.stacks.size() : null);
    }

    @Getter
    @Setter
    protected @NotNull Runnable onContentsChanged = () -> {};
    @Setter
    private Runnable changeListener = () -> {};
    @Getter
    @Setter
    protected Predicate<ItemStack> filter = stack -> true;

    /**
     * Enables the non-mutating capacity query only for handlers whose validation and insertion limits do not depend
     * on the current occupant.
     */
    @Getter
    @Setter
    private boolean nonMutatingEmptySlotCapacityQueryEnabled;

    public CustomItemStackHandler() {
        super();
    }

    public CustomItemStackHandler(int size) {
        super(size);
    }

    public CustomItemStackHandler(ItemStack itemStack) {
        this(NonNullList.of(ItemStack.EMPTY, itemStack));
    }

    public CustomItemStackHandler(NonNullList<ItemStack> stacks) {
        super(stacks);
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return filter.test(stack);
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < stacks.size(); i++) {
            if (!stacks.get(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public void onContentsChanged(int slot) {
        notifyChange();
    }

    private void notifyChange() {
        changeListener.run();
        onContentsChanged.run();
    }

    /**
     * Returns the amount this handler would accept into an empty slot without mutating the current occupant.
     */
    @Override
    public int getMaxStackSizeForEmptySlot(int slot, ItemStack stack) {
        if (!isNonMutatingEmptySlotCapacityQueryEnabled()) {
            GTPM.LOGGER.error("Handler {} does not support the default non-mutating empty-slot capacity query",
                    getClass().getSimpleName());
            throw new UnsupportedOperationException(
                    "Handler does not support the default non-mutating empty-slot capacity query");
        }
        validateSlotIndex(slot);
        if (stack.isEmpty()) {
            return stack.getMaxStackSize();
        }
        if (!isItemValid(slot, stack)) {
            return 0;
        }
        return getStackLimit(slot, stack);
    }

    /**
     * Don't use unless necessary.<br>
     * (A good use case is loading/saving this container's items from/to a {@link ItemContainerContents} component)
     *
     * @return the internal list of items in this handler
     */
    @ApiStatus.Internal
    public NonNullList<ItemStack> getStacks() {
        return this.stacks;
    }

    public void clear() {
        stacks.clear();
        notifyChange();
    }

    public void dropInventoryInWorld(Level world, BlockPos pos) {
        for (ItemStack stack : stacks) {
            Block.popResource(world, pos, stack);
        }
        clear();
    }

    public Codec<CustomItemStackHandler> codec() {
        return ItemStack.OPTIONAL_CODEC.listOf().xmap(this::replaceContents,
                handler -> handler.stacks.stream().map(ItemStack::copy).toList());
    }

    private CustomItemStackHandler replaceContents(List<ItemStack> items) {
        if (items.size() != stacks.size()) throw new IllegalArgumentException("Unexpected item slot count");
        for (int i = 0; i < stacks.size(); i++) stacks.set(i, items.get(i));
        notifyChange();
        return this;
    }
}
