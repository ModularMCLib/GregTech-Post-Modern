package com.modularmc.gtpm.api.recipe.ingredient;

import com.modularmc.gtpm.data.recipe.GTIngredientTypes;

import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.stream.Stream;

@NullMarked
public record FluidContainerIngredient(SizedFluidIngredient fluid) implements ICustomIngredient {

    public static final MapCodec<FluidContainerIngredient> CODEC = SizedFluidIngredient.CODEC.fieldOf("fluid")
            .xmap(FluidContainerIngredient::new, FluidContainerIngredient::fluid);

    public FluidContainerIngredient(TagKey<Fluid> tag, int amount) {
        this(new SizedFluidIngredient(FluidIngredient.of(BuiltInRegistries.FLUID.getOrThrow(tag)), amount));
    }

    @Override
    public Stream<Holder<Item>> items() {
        return fluid.ingredient().fluids().stream()
                .map(holder -> holder.value().getBucket())
                .filter(bucket -> bucket != Items.AIR)
                .map(BuiltInRegistries.ITEM::wrapAsHolder)
                .distinct();
    }

    @Override
    public boolean test(ItemStack stack) {
        return !stack.isEmpty() && drain(stack, false) != null;
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return GTIngredientTypes.FLUID_CONTAINER_INGREDIENT.get();
    }

    /** Return the crafting remainder for one matched container without changing the input stack. */
    public ItemStack getExtractedStack(ItemStack input) {
        var remainder = drain(input, true);
        return remainder == null ? input : remainder;
    }

    private @Nullable ItemStack drain(ItemStack input, boolean commit) {
        var slot = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, input.copyWithCount(1)));
        var handler = ItemAccess.forHandlerIndexStrict(slot, 0).getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) return null;
        for (int tank = 0; tank < handler.size(); tank++) {
            var resource = handler.getResource(tank);
            if (resource.isEmpty() || !resource.test(fluid.ingredient())) continue;
            try (var transaction = Transaction.openRoot()) {
                if (handler.extract(tank, resource, fluid.amount(), transaction) != fluid.amount()) continue;
                if (commit) transaction.commit();
            }
            return ItemUtil.getStack(slot, 0);
        }
        return null;
    }
}
