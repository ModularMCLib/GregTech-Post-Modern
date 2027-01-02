package com.modularmc.gtpm.data.recipe.builder;

import com.modularmc.gtpm.api.recipe.RecipeHelper;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import lombok.Setter;
import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

@Accessors(chain = true, fluent = true)
public class SimpleCookingRecipeBuilder<T extends AbstractCookingRecipe> {

    private final RecipeConstructor<T> constructor;
    protected final String folder;

    protected Ingredient input;
    @Setter
    protected String group;
    @Setter
    protected CookingBookCategory category = CookingBookCategory.MISC;

    protected ItemStack output = ItemStack.EMPTY;
    @Setter
    protected float experience;
    @Setter
    protected int cookingTime;
    @Setter
    protected Identifier id;

    protected SimpleCookingRecipeBuilder(@Nullable Identifier id, String folder,
                                         RecipeConstructor<T> constructor) {
        this.id = id;
        this.folder = folder;
        this.constructor = constructor;
    }

    public static SimpleCookingRecipeBuilder<CampfireCookingRecipe> campfireCooking(@Nullable Identifier id) {
        return new SimpleCookingRecipeBuilder<>(id, "campfire_cooking", CampfireCookingRecipe::new);
    }

    public static SimpleCookingRecipeBuilder<SmeltingRecipe> smelting(@Nullable Identifier id) {
        return new SimpleCookingRecipeBuilder<>(id, "smelting", SmeltingRecipe::new);
    }

    public static SimpleCookingRecipeBuilder<BlastingRecipe> blasting(@Nullable Identifier id) {
        return new SimpleCookingRecipeBuilder<>(id, "blasting", BlastingRecipe::new);
    }

    public static SimpleCookingRecipeBuilder<SmokingRecipe> smoking(@Nullable Identifier id) {
        return new SimpleCookingRecipeBuilder<>(id, "smoking", SmokingRecipe::new);
    }

    public SimpleCookingRecipeBuilder<T> input(TagKey<Item> tag) {
        return input(Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(tag)));
    }

    public SimpleCookingRecipeBuilder<T> input(TagKey<Item> tag, DataComponentPatch components, boolean strict) {
        return input(DataComponentIngredient.of(strict, components, BuiltInRegistries.ITEM.getOrThrow(tag)));
    }

    public SimpleCookingRecipeBuilder<T> input(ItemStack itemStack) {
        return input(RecipeHelper.makeItemIngredient(itemStack));
    }

    public SimpleCookingRecipeBuilder<T> input(ItemLike itemLike) {
        return input(Ingredient.of(itemLike));
    }

    public SimpleCookingRecipeBuilder<T> input(Ingredient ingredient) {
        input = ingredient;
        return this;
    }

    public SimpleCookingRecipeBuilder<T> output(ItemStack itemStack) {
        this.output = itemStack.copy();
        return this;
    }

    public SimpleCookingRecipeBuilder<T> output(ItemStack itemStack, int count) {
        this.output = itemStack.copyWithCount(count);
        return this;
    }

    protected Identifier defaultId() {
        return BuiltInRegistries.ITEM.getKey(output.getItem());
    }

    private T create() {
        return constructor.create(new Recipe.CommonInfo(true),
                new AbstractCookingRecipe.CookingBookInfo(category, group == null ? "" : group), input,
                ItemStackTemplate.fromNonEmptyStack(output), experience, cookingTime);
    }

    public void save(RecipeOutput consumer) {
        var recipeId = id == null ? defaultId() : id;
        consumer.accept(ResourceKey.create(Registries.RECIPE, recipeId.withPrefix(folder + "/")), create(), null);
    }

    @FunctionalInterface
    public interface RecipeConstructor<T extends AbstractCookingRecipe> {

        T create(Recipe.CommonInfo common, AbstractCookingRecipe.CookingBookInfo book,
                 Ingredient ingredient, ItemStackTemplate result, float experience, int cookingTime);
    }
}
