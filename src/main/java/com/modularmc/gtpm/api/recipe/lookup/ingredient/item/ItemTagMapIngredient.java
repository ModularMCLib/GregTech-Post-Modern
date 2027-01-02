package com.modularmc.gtpm.api.recipe.lookup.ingredient.item;

import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class ItemTagMapIngredient extends AbstractMapIngredient {

    protected TagKey<Item> tag;

    public ItemTagMapIngredient(TagKey<Item> tag) {
        this.tag = tag;
    }

    @NotNull
    public static List<AbstractMapIngredient> from(Ingredient ingredient) {
        return ingredient.getValues().unwrapKey().stream().<AbstractMapIngredient>map(ItemTagMapIngredient::new).toList();
    }

    @NotNull
    public static List<AbstractMapIngredient> from(ItemStack stack) {
        List<AbstractMapIngredient> ingredients = new ObjectArrayList<>();
        stack.tags().forEach(tag -> ingredients.add(new ItemTagMapIngredient(tag)));
        return ingredients;
    }

    @Override
    protected int hash() {
        return tag.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (super.equals(obj)) {
            return tag == ((ItemTagMapIngredient) obj).tag;
        }
        return false;
    }

    @Override
    public String toString() {
        return "ItemTagMapIngredient{" + "tag=" + tag.location() + "}";
    }
}
