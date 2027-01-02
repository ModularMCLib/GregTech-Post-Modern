package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.addon.AddonFinder;
import com.modularmc.gtpm.api.data.chemical.material.ItemMaterialData;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialFlags;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.data.pack.DynamicRecipeOutput;
import com.modularmc.gtpm.data.recipe.GTCraftingComponents;
import com.modularmc.gtpm.data.recipe.MaterialInfoLoader;
import com.modularmc.gtpm.data.recipe.builder.GTRecipeBuilder;
import com.modularmc.gtpm.data.recipe.configurable.RecipeAddition;
import com.modularmc.gtpm.data.recipe.configurable.RecipeRemoval;
import com.modularmc.gtpm.data.recipe.generated.*;
import com.modularmc.gtpm.data.recipe.misc.*;
import com.modularmc.gtpm.data.recipe.serialized.chemistry.ChemistryRecipes;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.neoforge.common.conditions.ICondition;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Consumer;

public class GTRecipes {

    public static final Set<Identifier> RECIPE_FILTERS = new ObjectOpenHashSet<>();

    /*
     * Called on resource reload in-game.
     *
     * These methods are meant for recipes that cannot be reasonably changed by a Datapack,
     * such as "X Ingot -> 2 X Rods" types of recipes, that follow a pattern for many recipes.
     *
     * This should also be used for recipes that need
     * to respond to a config option in GTPMConfigHolder.
     */
    public static void recipeAddition(RecipeOutput originalConsumer) {
        recipeAddition(originalConsumer, RECIPE_FILTERS);
    }

    public static void recipeAddition(RecipeOutput originalConsumer, Set<Identifier> removals) {
        RecipeOutput consumer = new RecipeOutput() {

            private final Set<Identifier> macerations = new ObjectOpenHashSet<>();

            @Override
            public Advancement.@NotNull Builder advancement() {
                return originalConsumer.advancement();
            }

            @Override
            public void includeRootAdvancement() {
                originalConsumer.includeRootAdvancement();
            }

            @Override
            public void accept(@NotNull ResourceKey<Recipe<?>> key, @NotNull Recipe<?> recipe,
                               @Nullable AdvancementHolder advancement, ICondition @NotNull... conditions) {
                Identifier id = key.identifier();
                if (removals.contains(id)) return;
                // Explicit recipes own their byproducts. Recycling only fills missing macerator recipes.
                if (recipe instanceof GTRecipeDefinition gt && gt.recipeType == GTRecipeTypes.MACERATOR_RECIPES &&
                        !macerations.add(id) && gt.recipeCategory == GTRecipeCategories.MACERATOR_RECYCLING) {
                    return;
                }
                originalConsumer.accept(key, recipe, advancement, conditions);
            }
        };

        ItemMaterialData.withRecipeMaterialInfo(() -> generateRecipes(consumer));
    }

    /** Generate the low-priority built-in recipes, then apply higher-priority data pack entries. */
    public static RecipeMap prepareMachineRecipes(RecipeMap loaded, HolderLookup.Provider lookup,
                                                  ICondition.IContext context) {
        long start = System.nanoTime();
        GTCraftingComponents.init();
        var removals = collectRecipeRemovals();
        var recipes = new Object2ObjectLinkedOpenHashMap<ResourceKey<Recipe<?>>, RecipeHolder<?>>();
        var additions = new DynamicRecipeOutput(lookup) {

            @Override
            public void accept(ResourceKey<Recipe<?>> key, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                               ICondition... conditions) {
                if (removals.contains(key.identifier())) return;
                for (var condition : conditions) {
                    if (!condition.test(context)) return;
                }
                recipes.put(key, new RecipeHolder<>(key, recipe));
            }
        };
        recipeAddition(additions, removals);
        long generated = System.nanoTime();
        for (var holder : loaded.values()) {
            if (removals.contains(holder.id().identifier())) continue;
            recipes.put(holder.id(), holder);
            if (holder.value() instanceof GTRecipeDefinition definition) {
                var id = holder.id().identifier();
                definition.setId(id);
                new GTRecipeBuilder(definition.toRuntime(), definition.recipeType)
                        .id(id.withPath(path -> path.substring(path.indexOf('/') + 1)))
                        .onSave(definition.recipeType.getRecipeBuilder().onSave)
                        .save(additions);
            }
        }

        var result = RecipeMap.create(recipes.values());
        long cloned = System.nanoTime();
        for (var type : BuiltInRegistries.RECIPE_TYPE) {
            if (!(type instanceof GTRecipeType machineType)) continue;
            machineType.beginStagingRecipes();
            var index = machineType.getAdditionHandler();
            for (var holder : result.byType(machineType)) {
                var definition = holder.value();
                definition.setId(holder.id().identifier());
                index.addStaging(definition);
            }
            for (var proxy : machineType.getProxyRecipes()) {
                for (var holder : result.byType(proxy)) {
                    index.addRuntimeStaging(machineType.toGTRecipe(holder));
                }
            }
            machineType.completeStagingRecipes();
        }
        GTPM.LOGGER.info("GregTech prepared {} recipes in {}ms (generation {}ms, indexing {}ms)", recipes.size(),
                (System.nanoTime() - start) / 1_000_000, (generated - start) / 1_000_000,
                (System.nanoTime() - cloned) / 1_000_000);
        return result;
    }

    private static void generateRecipes(RecipeOutput consumer) {
        // Decomposition info loading
        ItemMaterialData.reinitializeMaterialData();
        MaterialInfoLoader.init();

        // com.modularmc.gtpm.data.recipe.generated.*
        for (Material material : GTRegistries.MATERIALS) {
            if (material.hasFlag(MaterialFlags.DISABLE_MATERIAL_RECIPES)) {
                continue;
            }

            DecompositionRecipeHandler.run(consumer, material);
            MaterialRecipeHandler.run(consumer, material);
            OreRecipeHandler.run(consumer, material);
            PartsRecipeHandler.run(consumer, material);
            PipeRecipeHandler.run(consumer, material);
            PolarizingRecipeHandler.run(consumer, material);
            ToolRecipeHandler.run(consumer, material);
            WireCombiningHandler.run(consumer, material);
            WireRecipeHandler.run(consumer, material);
        }

        CustomToolRecipes.init(consumer);
        AirScrubberRecipes.init(consumer);
        ChemistryRecipes.init(consumer);
        MetaTileEntityMachineRecipeLoader.init(consumer);
        MiscRecipeLoader.init(consumer);
        VanillaStandardRecipes.init(consumer);
        WoodMachineRecipes.init(consumer);
        StoneMachineRecipes.init(consumer);
        CraftingRecipeLoader.init(consumer);
        FuelRecipes.init(consumer);
        FusionLoader.init(consumer);
        MachineRecipeLoader.init(consumer);
        AssemblerRecipeLoader.init(consumer);
        AssemblyLineLoader.init(consumer);
        BatteryRecipes.init(consumer);
        DecorationRecipes.init(consumer);

        CircuitRecipes.init(consumer);
        ComponentRecipes.init(consumer);
        MetaTileEntityLoader.init(consumer);

        // GCYM
        GCYMRecipes.init(consumer);

        // Config-dependent recipes
        RecipeAddition.init(consumer);

        AddonFinder.getAddonList().forEach(addon -> addon.addRecipes(consumer));

        // Resolve item compositions before falling back to the generic prefix recipes.
        ItemMaterialData.resolveItemMaterialInfos();
        RecyclingRecipes.init(consumer);
        for (Material material : GTRegistries.MATERIALS) {
            if (!material.hasFlag(MaterialFlags.DISABLE_MATERIAL_RECIPES)) {
                RecyclingRecipeHandler.run(consumer, material);
            }
        }
    }

    /*
     * Called on resource reload in-game, just before the above method.
     *
     * This is also where any recipe removals should happen.
     */
    public static void recipeRemoval(Consumer<Identifier> registry) {
        Set<Identifier> removals = collectRecipeRemovals();
        RECIPE_FILTERS.clear();
        RECIPE_FILTERS.addAll(removals);
        removals.forEach(registry);
    }

    /** Collects the built-in and addon removal rules for one reload. */
    public static Set<Identifier> collectRecipeRemovals() {
        Set<Identifier> removals = new ObjectOpenHashSet<>();
        RecipeRemoval.init(removals::add);
        AddonFinder.getAddonList().forEach(addon -> addon.removeRecipes(removals::add));
        return removals;
    }
}
