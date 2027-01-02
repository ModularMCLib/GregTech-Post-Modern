package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.category.GTRecipeCategory;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.common.data.GTChanceLogics;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class GTRecipeDefinition implements Recipe<RecipeInput> {

    @Getter
    @Setter
    @Nullable
    public Identifier id;
    public final GTRecipeType recipeType;
    public final GTRecipeCategory recipeCategory;
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> inputs;
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> outputs;
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickInputs;
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickOutputs;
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

    public GTRecipeDefinition(Identifier id,
                              GTRecipeType recipeType,
                              Reference2ObjectMap<RecipeCapability<?>, List<Content>> inputs,
                              Reference2ObjectMap<RecipeCapability<?>, List<Content>> outputs,
                              Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickInputs,
                              Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickOutputs,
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

    /** Take ownership once at publication. Builders can continue to edit their lists and maps. */
    public static GTRecipeDefinition fromRuntime(GTRecipe recipe) {
        return new GTRecipeDefinition(recipe.id, recipe.recipeType,
                copyContents(recipe.inputs), copyContents(recipe.outputs), copyContents(recipe.tickInputs),
                copyContents(recipe.tickOutputs),
                copyChanceLogics(recipe.inputChanceLogics), copyChanceLogics(recipe.outputChanceLogics),
                copyChanceLogics(recipe.tickInputChanceLogics), copyChanceLogics(recipe.tickOutputChanceLogics),
                List.copyOf(recipe.conditions), recipe.data, recipe.tier, recipe.duration, recipe.recipeCategory,
                recipe.groupColor);
    }

    private static Reference2ObjectMap<RecipeCapability<?>, List<Content>> copyContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> source) {
        if (source.isEmpty()) return Reference2ObjectMaps.emptyMap();
        var result = new Reference2ObjectArrayMap<RecipeCapability<?>, List<Content>>(source.size());
        for (var it = Reference2ObjectMaps.fastIterator(source); it.hasNext();) {
            var entry = it.next();
            result.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return result;
    }

    private static Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> copyChanceLogics(
                                                                                          Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> source) {
        return source.isEmpty() ? Reference2ObjectMaps.emptyMap() : new Reference2ObjectArrayMap<>(source);
    }

    /** Published contents are shared read-only. Each machine gets its own routing and execution state. */
    public GTRecipe toRuntime() {
        return new GTRecipe(recipeType, id, inputs, outputs, tickInputs, tickOutputs,
                inputChanceLogics, outputChanceLogics, tickInputChanceLogics, tickOutputChanceLogics,
                conditions, data, tier, duration, recipeCategory, groupColor);
    }

    public GTRecipeDefinition withId(Identifier id) {
        return new GTRecipeDefinition(id, recipeType, inputs, outputs, tickInputs, tickOutputs,
                inputChanceLogics, outputChanceLogics, tickInputChanceLogics, tickOutputChanceLogics,
                conditions, data, tier, duration, recipeCategory, groupColor);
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
        return RecipeHelper.calculateEUt(tickInputs);
    }

    public long getOutputEUt() {
        return RecipeHelper.calculateEUt(tickOutputs);
    }

    public ChanceLogic getChanceLogicForCapability(RecipeCapability<?> cap, IO io, boolean isTick) {
        if (io == IO.OUT) {
            if (isTick) {
                return tickOutputChanceLogics.getOrDefault(cap, GTChanceLogics.OR);
            } else {
                return outputChanceLogics.getOrDefault(cap, GTChanceLogics.OR);
            }
        } else if (io == IO.IN) {
            if (isTick) {
                return tickInputChanceLogics.getOrDefault(cap, GTChanceLogics.OR);
            } else {
                return inputChanceLogics.getOrDefault(cap, GTChanceLogics.OR);
            }
        }
        return GTChanceLogics.OR;
    }

    @Override
    public boolean matches(@NotNull RecipeInput input, @NotNull Level level) {
        return false;
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull RecipeInput input) {
        return ItemStack.EMPTY;
    }

    // Machine recipes are matched by the GT recipe database, never placed by the vanilla recipe book.
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return recipeType.group;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public @NotNull RecipeSerializer<GTRecipeDefinition> getSerializer() {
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
