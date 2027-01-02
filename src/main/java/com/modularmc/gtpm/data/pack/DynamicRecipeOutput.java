package com.modularmc.gtpm.data.pack;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.criterion.ImpossibleTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.WithConditions;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.BiConsumer;

/** Encodes one dynamic recipe generation with a shared, reload-scoped registry serialization context. */
@NullMarked
public class DynamicRecipeOutput implements RecipeOutput {

    private static final FileToIdConverter RECIPES = FileToIdConverter.json("recipe");
    private static final FileToIdConverter ADVANCEMENTS = FileToIdConverter.json("advancement");
    private static final AdvancementHolder ROOT = Advancement.Builder.recipeAdvancement()
            .addCriterion("impossible", CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()))
            .build(RecipeBuilder.ROOT_RECIPE_ADVANCEMENT);

    private final RegistryOps<JsonElement> ops;
    private final BiConsumer<Identifier, JsonElement> resources;
    @Getter
    private int recipeCount;

    public DynamicRecipeOutput(HolderLookup.Provider registries) {
        this(registries, GTDynamicDataPack::addResource);
    }

    public DynamicRecipeOutput(HolderLookup.Provider registries, BiConsumer<Identifier, JsonElement> resources) {
        ops = registries.createSerializationContext(JsonOps.INSTANCE);
        this.resources = resources;
    }

    @Override
    public Advancement.Builder advancement() {
        return Advancement.Builder.recipeAdvancement().parent(ROOT);
    }

    @Override
    public void includeRootAdvancement() {
        addAdvancement(ROOT);
    }

    private void addAdvancement(AdvancementHolder advancement) {
        resources.accept(ADVANCEMENTS.idToFile(advancement.id()),
                Advancement.CODEC.encodeStart(ops, advancement.value()).getOrThrow());
    }

    @Override
    public void accept(ResourceKey<Recipe<?>> key, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                       ICondition... conditions) {
        resources.accept(RECIPES.idToFile(key.identifier()), Recipe.CONDITIONAL_CODEC.encodeStart(ops,
                Optional.of(new WithConditions<>(recipe, conditions))).getOrThrow());
        if (advancement != null) addAdvancement(advancement);
        recipeCount++;
    }
}
