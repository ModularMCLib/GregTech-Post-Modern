package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.recipe.category.GTRecipeCategory;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ISyncAnnotated;
import com.modularmc.gtpm.common.data.GTRecipeTypes;

import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import com.google.common.reflect.TypeToken;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class GTRecipe implements Recipe<RecipeInput>, ISyncAnnotated {

    public static final Codec<GTRecipe> CODEC = FieldCodecs.createCodec(GTRecipe::new);

    static {
        FieldCodecs.register(new TypeToken<Reference2ObjectMap<RecipeCapability<?>, List<Content>>>() {}.getType(),
                RecipeCapability.CODEC);
        FieldCodecs.register(new TypeToken<Reference2ObjectMap<RecipeCapability<?>, ChanceLogic>>() {}.getType(),
                GTRecipeSerializer.CHANCE_LOGIC_MAP_CODEC);
        FieldCodecs.register(DataComponentMap.class, DataComponentMap.CODEC);
        FieldCodecs.register(InputRoute.class, FieldCodecs.createCodec(InputRoute::new));
        FieldCodecs.register(GTRecipe.class, CODEC);
    }

    @SaveField
    public GTRecipeType recipeType;
    @SaveField
    @Getter
    @Setter
    @Nullable
    public ResourceLocation id;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> inputs;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> outputs;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickInputs;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickOutputs;

    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> inputChanceLogics;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> outputChanceLogics;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> tickInputChanceLogics;
    @SaveField
    public final Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> tickOutputChanceLogics;

    @SaveField
    public final List<RecipeCondition<?>> conditions;
    @SaveField
    @NotNull
    public DataComponentMap data;
    @SaveField
    public int tier;
    @SaveField
    public int duration;
    @SaveField
    public int parallels = 1;
    @SaveField
    public int subtickParallels = 1;
    @SaveField
    public int batchParallels = 1;
    @SaveField
    public int ocLevel = 0;
    @SaveField
    public GTRecipeCategory recipeCategory;
    @SaveField
    public int groupColor = -1;
    @Getter
    @SaveField
    private @Nullable InputRoute inputRoute;

    /** Binds a runtime recipe. The registry template must never retain a machine's input selection. */
    public void bindInput(InputRoute route) {
        this.inputRoute = route;
        this.groupColor = route.getColor();
    }

    public GTRecipe copyFor(InputRoute route) {
        var copy = copy();
        copy.bindInput(route);
        return copy;
    }

    public GTRecipe() {
        this(GTRecipeTypes.DUMMY_RECIPES, null,
                new Reference2ObjectArrayMap<>(), new Reference2ObjectArrayMap<>(),
                new Reference2ObjectArrayMap<>(), new Reference2ObjectArrayMap<>(),
                new Reference2ObjectArrayMap<>(), new Reference2ObjectArrayMap<>(),
                new Reference2ObjectArrayMap<>(), new Reference2ObjectArrayMap<>(),
                new ObjectArrayList<>(), DataComponentMap.EMPTY,
                0, 0, GTRecipeCategory.DEFAULT, -1);
    }

    public long getInputEUt() {
        return calculateEUt(tickInputs);
    }

    public long getOutputEUt() {
        return calculateEUt(tickOutputs);
    }

    public GTRecipe(GTRecipeType recipeType,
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
        this(recipeType, null, inputs, outputs, tickInputs, tickOutputs,
                inputChanceLogics, outputChanceLogics, tickInputChanceLogics, tickOutputChanceLogics,
                conditions, data, tier, duration, recipeCategory, groupColor);
    }

    public GTRecipe(GTRecipeType recipeType,
                    @Nullable ResourceLocation id,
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
                    @NotNull GTRecipeCategory recipeCategory, int groupColor) {
        this.recipeType = recipeType;
        this.id = id;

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
        this.recipeCategory = (recipeCategory != GTRecipeCategory.DEFAULT) ? recipeCategory : recipeType.getCategory();
        this.groupColor = groupColor;
    }

    public GTRecipe copy() {
        return copy(ContentModifier.IDENTITY, false);
    }

    public GTRecipe copy(ContentModifier modifier) {
        return copy(modifier, true);
    }

    public GTRecipe copy(ContentModifier modifier, boolean modifyDuration) {
        var copied = new GTRecipe(recipeType, id,
                modifier.applyContents(inputs), modifier.applyContents(outputs),
                modifier.applyContents(tickInputs), modifier.applyContents(tickOutputs),
                new Reference2ObjectArrayMap<>(inputChanceLogics),
                new Reference2ObjectArrayMap<>(outputChanceLogics),
                new Reference2ObjectArrayMap<>(tickInputChanceLogics),
                new Reference2ObjectArrayMap<>(tickOutputChanceLogics),
                new ObjectArrayList<>(conditions),
                RecipeData.copy(data), tier, duration, recipeCategory, groupColor);
        if (modifyDuration) {
            copied.duration = modifier.apply(this.duration);
        }
        copied.inputRoute = inputRoute;
        copied.ocLevel = ocLevel;
        copied.parallels = parallels;
        copied.batchParallels = batchParallels;
        copied.subtickParallels = subtickParallels;
        return copied;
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
    public boolean matches(@NotNull RecipeInput pContainer, @NotNull Level pLevel) {
        return false;
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull RecipeInput input, HolderLookup.@NotNull Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int pWidth, int pHeight) {
        return false;
    }

    @Override
    public @NotNull ItemStack getResultItem(HolderLookup.@NotNull Provider registries) {
        return ItemStack.EMPTY;
    }

    public List<Content> getInputContents(RecipeCapability<?> capability) {
        return inputs.getOrDefault(capability, Collections.emptyList());
    }

    public List<Content> getOutputContents(RecipeCapability<?> capability) {
        return outputs.getOrDefault(capability, Collections.emptyList());
    }

    public List<Content> getTickInputContents(RecipeCapability<?> capability) {
        return tickInputs.getOrDefault(capability, Collections.emptyList());
    }

    public List<Content> getTickOutputContents(RecipeCapability<?> capability) {
        return tickOutputs.getOrDefault(capability, Collections.emptyList());
    }

    public boolean hasTick() {
        return !tickInputs.isEmpty() || !tickOutputs.isEmpty();
    }

    /**
     * Get the chance logic for a recipe capability + io + tick io combination
     *
     * @param cap the recipe capability to get the chance logic for
     * @param io  the {@link IO} of the chanche per-tick logic or the normal one
     * @return the chance logic for the aforementioned combination. Defaults to {@link ChanceLogic#OR}.
     */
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

    // Technically should account for overflow but realistically not an issue.
    protected long calculateEUt(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents) {
        var outputs = contents.get(EURecipeCapability.CAP);
        if (outputs == null) return 0;
        long eut = 0;
        for (var content : outputs) {
            eut += EURecipeCapability.CAP.of(content.content);
        }
        return eut;
    }

    public int boostedChance(Content entry) {
        return recipeType.getChanceFunction().getBoostedChance(entry, tier, tier + ocLevel);
    }

    public long getTotalRuns() {
        return MathUtils.saturatedMultiplyNonNegative((long) parallels * subtickParallels, batchParallels);
    }

    // Just check id as there *should* only ever be 1 instance of a recipe with this id.
    // If this doesn't work, fix.
    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof GTRecipe recipe)) return false;
        return this.id.equals(recipe.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id != null ? id.toString() : "null id";
    }
}
