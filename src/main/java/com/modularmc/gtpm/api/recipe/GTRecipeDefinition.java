package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.category.GTRecipeCategory;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentListMap;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class GTRecipeDefinition implements Recipe<RecipeInput> {

    @Getter
    @Setter
    @Nullable
    public ResourceLocation id;
    public final GTRecipeType recipeType;
    public final GTRecipeCategory recipeCategory;
    public final ContentListMap inputs;
    public final ContentListMap outputs;
    public final ContentListMap tickInputs;
    public final ContentListMap tickOutputs;
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> inputChanceLogics;
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> outputChanceLogics;
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> tickInputChanceLogics;
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> tickOutputChanceLogics;
    public final List<RecipeCondition<?>> conditions;
    @NotNull
    public final DataComponentMap data;
    public final int tier;
    public final int duration;
    public final int groupColor;

    public GTRecipeDefinition(ResourceLocation id,
                              GTRecipeType recipeType,
                              ContentListMap inputs,
                              ContentListMap outputs,
                              ContentListMap tickInputs,
                              ContentListMap tickOutputs,
                              Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> inputChanceLogics,
                              Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> outputChanceLogics,
                              Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> tickInputChanceLogics,
                              Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> tickOutputChanceLogics,
                              List<RecipeCondition<?>> conditions,
                              @NotNull DataComponentMap data,
                              int tier,
                              int duration,
                              @NotNull GTRecipeCategory recipeCategory,
                              int groupColor) {
        this.id = id;
        this.recipeType = recipeType;
        this.inputs = inputs;
        this.outputs = outputs;
        this.tickInputs = tickInputs;
        this.tickOutputs = tickOutputs;
        this.inputChanceLogics = inputChanceLogics;
        this.outputChanceLogics = outputChanceLogics;
        this.tickInputChanceLogics = tickInputChanceLogics;
        this.tickOutputChanceLogics = tickOutputChanceLogics;
        this.conditions = conditions;
        this.data = data;
        this.tier = tier;
        this.duration = duration;
        this.recipeCategory = recipeCategory != GTRecipeCategory.DEFAULT ? recipeCategory : recipeType.getCategory();
        this.groupColor = groupColor;
    }

    public static GTRecipeDefinition fromRuntime(GTRecipe recipe) {
        return new GTRecipeDefinition(recipe.id, recipe.recipeType,
                ContentListMap.copyOf(recipe.inputs), ContentListMap.copyOf(recipe.outputs),
                ContentListMap.copyOf(recipe.tickInputs), ContentListMap.copyOf(recipe.tickOutputs),
                new Reference2ObjectArrayMap<>(recipe.inputChanceLogics),
                new Reference2ObjectArrayMap<>(recipe.outputChanceLogics),
                new Reference2ObjectArrayMap<>(recipe.tickInputChanceLogics),
                new Reference2ObjectArrayMap<>(recipe.tickOutputChanceLogics),
                new ObjectArrayList<>(recipe.conditions),
                RecipeData.copy(recipe.data), recipe.tier, recipe.duration, recipe.recipeCategory, recipe.groupColor);
    }

    public GTRecipe toRuntime() {
        return new GTRecipe(recipeType, id,
                inputs.copy().asContentMap(), outputs.copy().asContentMap(),
                tickInputs.copy().asContentMap(), tickOutputs.copy().asContentMap(),
                new Reference2ObjectArrayMap<>(inputChanceLogics), new Reference2ObjectArrayMap<>(outputChanceLogics),
                new Reference2ObjectArrayMap<>(tickInputChanceLogics),
                new Reference2ObjectArrayMap<>(tickOutputChanceLogics),
                new ObjectArrayList<>(conditions), RecipeData.copy(data), tier, duration,
                recipeCategory, groupColor);
    }

    public GTRecipeDefinition withId(ResourceLocation id) {
        return new GTRecipeDefinition(id, recipeType,
                inputs.copy(), outputs.copy(), tickInputs.copy(), tickOutputs.copy(),
                new Reference2ObjectArrayMap<>(inputChanceLogics), new Reference2ObjectArrayMap<>(outputChanceLogics),
                new Reference2ObjectArrayMap<>(tickInputChanceLogics),
                new Reference2ObjectArrayMap<>(tickOutputChanceLogics),
                new ObjectArrayList<>(conditions), RecipeData.copy(data), tier, duration,
                recipeCategory, groupColor);
    }

    public List<Content> getInputContents(RecipeCapability<?> capability) {
        return inputs.getOrDefault(capability, List.of());
    }

    public List<Content> getOutputContents(RecipeCapability<?> capability) {
        return outputs.getOrDefault(capability, List.of());
    }

    public List<Content> getTickInputContents(RecipeCapability<?> capability) {
        return tickInputs.getOrDefault(capability, List.of());
    }

    public List<Content> getTickOutputContents(RecipeCapability<?> capability) {
        return tickOutputs.getOrDefault(capability, List.of());
    }

    public boolean hasTick() {
        return !tickInputs.isEmpty() || !tickOutputs.isEmpty();
    }

    public long getInputEUt() {
        return calculateEUt(tickInputs);
    }

    public long getOutputEUt() {
        return calculateEUt(tickOutputs);
    }

    public ChanceLogic getChanceLogicForCapability(RecipeCapability<?> cap, IO io, boolean isTick) {
        if (io == IO.OUT) {
            if (isTick) {
                return tickOutputChanceLogics.getOrDefault(cap, ChanceLogic.OR);
            } else {
                return outputChanceLogics.getOrDefault(cap, ChanceLogic.OR);
            }
        } else if (io == IO.IN) {
            if (isTick) {
                return tickInputChanceLogics.getOrDefault(cap, ChanceLogic.OR);
            } else {
                return inputChanceLogics.getOrDefault(cap, ChanceLogic.OR);
            }
        }
        return ChanceLogic.OR;
    }

    private long calculateEUt(ContentListMap contents) {
        var outputs = contents.get(EURecipeCapability.CAP);
        if (outputs == null) return 0;
        long eut = 0;
        for (var content : outputs) {
            eut += EURecipeCapability.CAP.of(content.content);
        }
        return eut;
    }

    public List<List<AbstractMapIngredient>> getInputMapIngredients() {
        return buildMapIngredients(inputs);
    }

    public List<List<AbstractMapIngredient>> getTickInputMapIngredients() {
        return buildMapIngredients(tickInputs);
    }

    private static List<List<AbstractMapIngredient>> buildMapIngredients(ContentListMap contents) {
        List<List<AbstractMapIngredient>> ingredients = new ObjectArrayList<>();
        contents.forEachEntry(new ContentListMap.EntryConsumer() {

            @Override
            public <T> void accept(RecipeCapability<T> capability, List<Content> contents) {
                if (!capability.isRecipeSearchFilter()) return;
                for (Content content : contents) {
                    List<AbstractMapIngredient> mapIngredients = capability.getDefaultMapIngredient(content.content);
                    if (mapIngredients != null && !mapIngredients.isEmpty()) {
                        ingredients.add(mapIngredients);
                    }
                }
            }
        });
        return ingredients;
    }

    @Override
    public boolean matches(@NotNull RecipeInput input, @NotNull Level level) {
        return false;
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull RecipeInput input, HolderLookup.@NotNull Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public @NotNull ItemStack getResultItem(HolderLookup.@NotNull Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull RecipeSerializer<?> getSerializer() {
        return recipeType.getSerializer();
    }

    @Override
    public @NotNull GTRecipeType getType() {
        return recipeType;
    }

    @Override
    public String toString() {
        return id == null ? "null id" : id.toString();
    }
}
