package com.modularmc.gtpm.api.transfer.item;

import com.modularmc.gtpm.api.item.datacomponents.LargeItemContent;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.transfer.item.ItemResource;

import com.modularmc.gtpm.api.transfer.ResourceStorage;
import com.mojang.serialization.Codec;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.function.Predicate;

@NullMarked
public class CustomItemStackHandler extends ResourceStorage<ItemResource> {

    static {
        FieldCodecs.registerContextual(CustomItemStackHandler.class, context -> context.currentValue().codec(),
                context -> LargeItemContent.STREAM_CODEC.apply(ByteBufCodecs.list(context.currentValue().size()))
                        .map(context.currentValue()::replaceContents, CustomItemStackHandler::contents),
                handler -> handler.isEmpty() ? handler.size() : null);
    }

    @Getter
    @Setter
    protected Predicate<ItemStack> filter = stack -> true;

    public CustomItemStackHandler() {
        this(1);
    }

    public CustomItemStackHandler(int size) {
        super(size, ItemResource.EMPTY);
    }

    public CustomItemStackHandler(ItemStack itemStack) {
        this(NonNullList.of(ItemStack.EMPTY, itemStack));
    }

    public CustomItemStackHandler(NonNullList<ItemStack> stacks) {
        this(stacks.size());
        for (int slot = 0; slot < stacks.size(); slot++) {
            var stack = stacks.get(slot);
            replace(slot, ItemResource.of(stack), stack.getCount());
        }
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return resource.test(filter);
    }

    public void set(int index, ItemStack stack) {
        set(index, ItemResource.of(stack), stack.getCount());
    }

    /** Updates an existing stack in place. The owner tracks the edit separately from physical slot changes. */
    public <T> void setComponent(int index, DataComponentType<T> component, T value) {
        replace(index, getResource(index).with(component, value), getAmountAsLong(index));
    }

    /** Write back the complete patch from an edited slot copy without treating it as a different occupant. */
    public void setComponents(int index, DataComponentPatch patch) {
        var item = getResource(index);
        if (!item.getComponentsPatch().equals(patch)) {
            replace(index, ItemResource.of(item.typeHolder(), patch), getAmountAsLong(index));
        }
    }

    @Override
    protected long getCapacity(int index, ItemResource resource) {
        return resource.isEmpty() ? Item.ABSOLUTE_MAX_STACK_SIZE : resource.getMaxStackSize();
    }

    public void copyFrom(CustomItemStackHandler source) {
        for (int i = 0; i < size(); i++) replace(i, source.getResource(i), source.getAmountAsLong(i));
        notifyChange();
    }

    public void load(ItemContainerContents contents) {
        var items = NonNullList.withSize(size(), ItemStack.EMPTY);
        contents.copyInto(items);
        for (int slot = 0; slot < size(); slot++) {
            var stack = items.get(slot);
            replace(slot, ItemResource.of(stack), stack.getCount());
        }
        notifyChange();
    }

    /** Vanilla container components are only used by inventories with ordinary item slots. */
    public NonNullList<ItemStack> copyToList() {
        var items = NonNullList.withSize(size(), ItemStack.EMPTY);
        for (int slot = 0; slot < size(); slot++) {
            items.set(slot, getResource(slot).toStack(Math.toIntExact(getAmountAsLong(slot))));
        }
        return items;
    }

    public void dropInventoryInWorld(Level world, BlockPos pos) {
        for (int slot = 0; slot < size(); slot++) {
            var resource = getResource(slot);
            long remaining = getAmountAsLong(slot);
            while (remaining > 0) {
                int count = (int) Math.min(remaining, resource.getMaxStackSize());
                Block.popResource(world, pos, resource.toStack(count));
                remaining -= count;
            }
        }
        clear();
    }

    public Codec<CustomItemStackHandler> codec() {
        return LargeItemContent.CODEC.listOf(size(), size()).xmap(this::replaceContents, CustomItemStackHandler::contents);
    }

    private List<LargeItemContent> contents() {
        var items = new ObjectArrayList<LargeItemContent>(size());
        for (int slot = 0; slot < size(); slot++) {
            items.add(new LargeItemContent(getResource(slot).toStack(), getAmountAsLong(slot)));
        }
        return items;
    }

    private CustomItemStackHandler replaceContents(List<LargeItemContent> items) {
        if (items.size() != size()) throw new IllegalArgumentException("Unexpected item slot count");
        for (int slot = 0; slot < size(); slot++) {
            var item = items.get(slot);
            replace(slot, ItemResource.of(item.stored()), item.amount());
        }
        notifyChange();
        return this;
    }
}
