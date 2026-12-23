package com.modularmc.gtpm.api.recipe.lookup;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.recipe.handler.InputRoute.Materials;
import com.modularmc.gtpm.api.recipe.lookup.RecipeDB.RecipeIterator;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * One server-side search over a machine's input index. It produces route-bound, modified recipes without
 * selecting a thread or consuming inputs. Discard the search when the current dispatch ends.
 */
@NullMarked
public final class RecipeSearch {

    private final IRecipeLogicMachine machine;
    private final RecipeLogic logic;
    private final @Nullable RecipeIterator recipes;
    private final ObjectList<InputRoute> routes;
    private final List<GTRecipeType.ICustomRecipeLogic> custom;
    private @Nullable Materials materials;
    private @Nullable GTRecipe template;
    private int route;
    private int runner;
    @Getter
    private @Nullable GTRecipe original;
    @Getter
    private boolean retry;

    private RecipeSearch(IRecipeLogicMachine machine, @Nullable RecipeIterator recipes,
                         @Nullable GTRecipe template, List<GTRecipeType.ICustomRecipeLogic> custom) {
        this.machine = machine;
        this.logic = machine.getRecipeLogic();
        this.recipes = recipes;
        this.template = template;
        this.routes = InputRoute.candidates(machine);
        this.custom = custom;
    }

    /** Opens the input index once, even when a machine can admit many jobs. */
    public static @Nullable RecipeSearch open(IRecipeLogicMachine machine) {
        if (!machine.hasCapabilityProxies()) return null;
        var type = machine.getRecipeType();
        var recipes = type.db().iterator(machine, recipe -> true);
        var custom = type.getCustomRecipeLogicRunners();
        if (recipes == null || !recipes.hasNext() && custom.isEmpty()) return null;
        return new RecipeSearch(machine, recipes, null, custom);
    }

    /** A caller-supplied recipe still needs a matching route and the machine's modifiers. */
    public static RecipeSearch of(IRecipeLogicMachine machine, GTRecipe recipe) {
        return new RecipeSearch(machine, null, recipe, List.of());
    }

    /**
     * Returns the next complete match, or null when exhausted. Reuse the last route only after a successful
     * debit. Re-evaluate its inputs, parallelism and remaining power against the live machine on every call.
     */
    public @Nullable GTRecipe next(boolean repeat) {
        if (repeat && original != null) {
            if (template != null) route--;
            else runner--;
        }
        original = null;
        while (template != null || recipes != null && recipes.hasNext()) {
            if (template == null) {
                template = recipes.next();
                route = 0;
            }
            if (logic.acceptsRecipe(template)) {
                while (route < routes.size()) {
                    var match = prepare(template.copyFor(routes.get(route++)));
                    if (match != null) return match;
                }
            }
            template = null;
            route = 0;
        }
        if (custom.isEmpty()) return null;
        if (materials == null) materials = new Materials(machine);
        while (route < routes.size()) {
            var input = routes.get(route);
            materials.select(input);
            while (runner < custom.size()) {
                var recipe = custom.get(runner++).createCustomRecipe(materials);
                if (recipe == null || !logic.acceptsRecipe(recipe)) continue;
                recipe.bindInput(input);
                var match = prepare(recipe);
                if (match != null) return match;
            }
            runner = 0;
            route++;
        }
        return null;
    }

    private @Nullable GTRecipe prepare(GTRecipe candidate) {
        var modified = machine.fullModifyRecipe(candidate);
        if (modified == null) {
            RecipeLogic.putFailureReason(logic, candidate, ModifierFunction.DEFAULT_FAILURE);
            retry = true;
            return null;
        }
        var result = check(logic, modified);
        if (!result.isSuccess()) {
            RecipeLogic.putFailureReason(logic, candidate, result.reason());
            retry |= result.capability() == null;
            return null;
        }
        original = candidate;
        retry = false;
        return modified;
    }

    /** Recheck already prepared jobs without applying a second modifier or touching inventory. */
    public static ActionResult check(RecipeLogic logic, GTRecipe recipe) {
        if (logic.hasMultipleThreads() && recipe.getInputEUt() > logic.availableEUt()) {
            return ActionResult.fail(Component.translatable("gtpm.recipe_logic.insufficient_in"),
                    EURecipeCapability.CAP, IO.IN);
        }
        var result = RecipeHelper.checkConditions(recipe, logic);
        return result.isSuccess() ? RecipeHelper.matchContents(logic.getRLMachine(), recipe) : result;
    }
}
