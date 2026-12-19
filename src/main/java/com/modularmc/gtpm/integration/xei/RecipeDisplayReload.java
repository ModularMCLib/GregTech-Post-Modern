package com.modularmc.gtpm.integration.xei;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jetbrains.annotations.ApiStatus;

/** Replaces recipe-viewer data only after the complete, accepted recipe generation is available. */
@ApiStatus.Internal
public final class RecipeDisplayReload {

    private RecipeDisplayReload() {}

    public static void replaceRecipes(RecipeManager manager, Iterable<? extends RecipeType<?>> types) {
        var byType = new Reference2ObjectOpenHashMap<RecipeType<?>, ObjectList<RecipeHolder<?>>>();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            byType.computeIfAbsent(holder.value().getType(), type -> new ObjectArrayList<>()).add(holder);
        }
        for (RecipeType<?> type : types) {
            if (type instanceof GTRecipeType gtType) {
                var registered = byType.getOrDefault(type, ObjectList.of());
                var recipes = new ObjectArrayList<GTRecipeDefinition>(registered.size());
                for (var holder : registered) {
                    GTRecipeDefinition definition = (GTRecipeDefinition) holder.value();
                    definition.setId(holder.id());
                    recipes.add(definition);
                }
                // Proxy displays are not themselves entries in the synchronized RecipeManager.
                for (RecipeType<?> proxy : gtType.getProxyRecipes().keySet()) {
                    for (RecipeHolder<?> holder : byType.getOrDefault(proxy, ObjectList.of())) {
                        GTRecipeDefinition display = GTRecipeDefinition.fromRuntime(gtType.toGTRecipe(holder).value());
                        display.setId(display.getId().withPrefix("/"));
                        recipes.add(display);
                    }
                }
                if (GTPM.MODS.isAnyRecipeViewerLoaded() && gtType.getCategory().shouldRegisterDisplays()) {
                    for (var logic : gtType.getCustomRecipeLogicRunners()) {
                        logic.buildRepresentativeRecipes(recipes::add);
                    }
                }
                // Include empty types so removals and server switches cannot retain the previous generation.
                gtType.replaceClientRecipes(recipes);
            }
        }
    }
}
