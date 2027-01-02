package com.modularmc.gtpm.api.recipe.lookup.ingredient.item;

import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import org.jspecify.annotations.Nullable;

import java.util.List;

public class ItemDataComponentMapIngredient extends ItemStackMapIngredient {

    private final @Nullable DataComponentIngredient predicate;

    private ItemDataComponentMapIngredient(ItemStack stack, @Nullable DataComponentIngredient predicate) {
        super(stack);
        this.predicate = predicate;
    }

    public static List<AbstractMapIngredient> from(DataComponentIngredient ingredient) {
        return ingredient.itemSet().stream()
                .<AbstractMapIngredient>map(holder -> new ItemDataComponentMapIngredient(
                        new ItemStack(holder), ingredient))
                .toList();
    }

    public static List<AbstractMapIngredient> from(ItemStack stack) {
        return List.of(new ItemDataComponentMapIngredient(stack, null));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ItemDataComponentMapIngredient other) ||
                !ItemStack.isSameItem(stack, other.stack)) return false;
        if (predicate == null) {
            return other.predicate == null ? ItemStack.isSameItemSameComponents(stack, other.stack) :
                    other.predicate.test(stack);
        }
        if (other.predicate == null) return predicate.test(other.stack);
        return predicate.componentsExhaustive() == other.predicate.componentsExhaustive() &&
                predicate.components().equals(other.predicate.components()) &&
                predicate.itemSet().equals(other.predicate.itemSet());
    }

    @Override
    public String toString() {
        return "DataComponentItemStackMapIngredient{item=" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "}";
    }

    @Override
    public boolean isSpecialIngredient() {
        return true;
    }
}
