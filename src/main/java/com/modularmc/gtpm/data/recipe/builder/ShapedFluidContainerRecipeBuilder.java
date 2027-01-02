package com.modularmc.gtpm.data.recipe.builder;

import com.modularmc.gtpm.api.recipe.ShapedFluidContainerRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

import org.jetbrains.annotations.Nullable;

public class ShapedFluidContainerRecipeBuilder extends ShapedRecipeBuilder {

    public ShapedFluidContainerRecipeBuilder(@Nullable Identifier id) {
        super(id);
    }

    public void save(RecipeOutput consumer) {
        var recipeId = id == null ? defaultId() : id;
        var recipe = new ShapedFluidContainerRecipe(new Recipe.CommonInfo(false),
                RecipeBuilder.createCraftingBookInfo(category, group), ShapedRecipePattern.of(key, rows),
                ItemStackTemplate.fromNonEmptyStack(output));
        consumer.accept(ResourceKey.create(Registries.RECIPE, recipeId.withPrefix("shaped/")), recipe, null);
    }
}
