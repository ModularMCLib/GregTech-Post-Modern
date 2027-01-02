package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.recipe.ingredient.FluidContainerIngredient;
import com.modularmc.gtpm.common.data.GTRecipeSerializers;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;

import it.unimi.dsi.fastutil.ints.IntObjectPair;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

// TODO shapeless fluid container recipes
@NullMarked
public class ShapedFluidContainerRecipe extends PatternCraftingRecipe {

    public static final RecipeSerializer<ShapedFluidContainerRecipe> SERIALIZER = serializer(ShapedFluidContainerRecipe::new);

    public ShapedFluidContainerRecipe(CommonInfo commonInfo, CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
                              ItemStackTemplate result) {
        super(commonInfo, bookInfo, pattern, result);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput inv) {
        var items = CraftingRecipe.defaultCraftingReminder(inv);
        var replacement = findFluidReplacement(inv, false);
        if (replacement == null) replacement = findFluidReplacement(inv, true);
        if (replacement != null) items.set(replacement.firstInt(), replacement.second());
        return items;
    }

    private @Nullable IntObjectPair<ItemStack> findFluidReplacement(CraftingInput inv, boolean mirrored) {
        IntObjectPair<ItemStack> replacement = null;
        for (int y = 0; y < pattern.height(); y++) {
            for (int x = 0; x < pattern.width(); x++) {
                int column = mirrored ? pattern.width() - x - 1 : x;
                var ingredient = pattern.ingredients().get(column + y * pattern.width());
                var stack = inv.getItem(x, y);
                if (!Ingredient.testOptionalIngredient(ingredient, stack)) return null;
                if (replacement == null && ingredient.isPresent() &&
                        ingredient.get().getCustomIngredient() instanceof FluidContainerIngredient fluid) {
                    replacement = IntObjectPair.of(x + y * inv.width(), fluid.getExtractedStack(stack));
                }
            }
        }
        return replacement;
    }

    @Override
    public RecipeSerializer<ShapedFluidContainerRecipe> getSerializer() {
        return GTRecipeSerializers.CRAFTING_SHAPED_FLUID_CONTAINER.get();
    }
}
