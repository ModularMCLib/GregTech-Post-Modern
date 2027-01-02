package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.common.data.GTRecipeSerializers;

import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.NullMarked;

@NullMarked
public class StrictShapedRecipe extends PatternCraftingRecipe {

    public static final RecipeSerializer<StrictShapedRecipe> SERIALIZER = serializer(StrictShapedRecipe::new);

    public StrictShapedRecipe(CommonInfo commonInfo, CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
                              ItemStackTemplate result) {
        super(commonInfo, bookInfo, pattern, result);
    }

    @Override
    public boolean matches(CraftingInput inv, Level level) {
        if (inv.width() != pattern.width() || inv.height() != pattern.height()) return false;
        // Strict recipes do not accept the mirrored layout.
        for (int slot = 0; slot < inv.size(); slot++) {
            if (!Ingredient.testOptionalIngredient(pattern.ingredients().get(slot), inv.getItem(slot))) return false;
        }
        return true;
    }

    @Override
    public RecipeSerializer<StrictShapedRecipe> getSerializer() {
        return GTRecipeSerializers.CRAFTING_SHAPED_STRICT.get();
    }
}
