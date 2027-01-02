package com.modularmc.gtpm.data.recipe.builder;

import com.modularmc.gtpm.api.recipe.ShapedEnergyTransferRecipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

@Accessors(fluent = true, chain = true)
public class ShapedEnergyTransferRecipeBuilder {

    @Setter
    protected Ingredient chargeIngredient;
    @Setter
    protected ItemStack output = ItemStack.EMPTY;
    @Setter
    protected Identifier id;
    @Setter
    protected String group;
    @Setter
    private CraftingBookCategory category = CraftingBookCategory.MISC;
    @Setter
    protected boolean transferMaxCharge;
    @Setter
    protected boolean overrideCharge;

    private final List<String> rows = Lists.newArrayList();
    private final Map<Character, Ingredient> key = Maps.newLinkedHashMap();

    public ShapedEnergyTransferRecipeBuilder(@Nullable Identifier id) {
        this.id = id;
    }

    public ShapedEnergyTransferRecipeBuilder() {
        this(null);
    }

    public ShapedEnergyTransferRecipeBuilder pattern(String slice) {
        rows.add(slice);
        return this;
    }

    public ShapedEnergyTransferRecipeBuilder define(char cha, TagKey<Item> tag) {
        key.put(cha, Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(tag)));
        return this;
    }

    public ShapedEnergyTransferRecipeBuilder define(char cha, ItemStack itemStack) {
        if (!itemStack.isComponentsPatchEmpty()) {
            key.put(cha, DataComponentIngredient.of(true, itemStack));
        } else {
            key.put(cha, Ingredient.of(itemStack.getItem()));
        }
        return this;
    }

    public ShapedEnergyTransferRecipeBuilder define(char cha, ItemLike itemLike) {
        key.put(cha, Ingredient.of(itemLike));
        return this;
    }

    public ShapedEnergyTransferRecipeBuilder define(char cha, Ingredient ingredient) {
        key.put(cha, ingredient);
        return this;
    }

    public ShapedEnergyTransferRecipeBuilder output(ItemStack itemStack, int count) {
        this.output = itemStack.copy();
        this.output.setCount(count);
        return this;
    }

    public ShapedEnergyTransferRecipe build() {
        return new ShapedEnergyTransferRecipe(new Recipe.CommonInfo(false),
                new CraftingRecipe.CraftingBookInfo(category, group == null ? "" : group),
                ShapedRecipePattern.of(key, rows), chargeIngredient, overrideCharge, transferMaxCharge,
                ItemStackTemplate.fromNonEmptyStack(output));
    }

    protected Identifier defaultId() {
        return BuiltInRegistries.ITEM.getKey(output.getItem());
    }

    public void save(RecipeOutput consumer) {
        var recipeId = id == null ? defaultId() : id;
        consumer.accept(ResourceKey.create(Registries.RECIPE, recipeId.withPrefix("shaped/")), build(), null);
    }
}
