package com.modularmc.gtpm.integration.xei;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;

import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.ApiStatus;

/** Replaces recipe-viewer data only after the complete, accepted recipe generation is available. */
@ApiStatus.Internal
public final class RecipeDisplayReload {

    private RecipeDisplayReload() {}

    public static void replaceRecipes(RecipeMap map, Iterable<? extends RecipeType<?>> types) {
        for (RecipeType<?> type : types) {
            if (type instanceof GTRecipeType gtType) {
                var registered = map.byType(gtType);
                var recipes = new ObjectArrayList<GTRecipeDefinition>(registered.size());
                for (var holder : registered) {
                    var definition = holder.value();
                    definition.setId(holder.id().identifier());
                    recipes.add(definition);
                }
                for (var proxy : gtType.getProxyRecipes()) {
                    for (var holder : map.byType(proxy)) {
                        var display = GTRecipeDefinition.fromRuntime(gtType.toGTRecipe(holder));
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
