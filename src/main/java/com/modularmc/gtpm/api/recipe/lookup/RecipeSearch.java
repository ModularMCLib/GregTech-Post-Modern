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

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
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
    private @Nullable RecipeSearch following;
    private boolean exhausted;
    @Getter
    private @Nullable GTRecipe original;
    @Getter
    private boolean retry;

    private RecipeSearch(IRecipeLogicMachine machine, @Nullable RecipeIterator recipes,
                         @Nullable GTRecipe template, List<GTRecipeType.ICustomRecipeLogic> custom,
                         ObjectList<InputRoute> routes) {
        this.machine = machine;
        this.logic = machine.getRecipeLogic();
        this.recipes = recipes;
        this.template = template;
        this.routes = routes;
        this.custom = custom;
    }

    /** Opens each required recipe index once, keeping each route with its own type. */
    public static @Nullable RecipeSearch open(IRecipeLogicMachine machine) {
        if (!machine.hasCapabilityProxies()) return null;
        var base = machine.getRecipeType();
        var routes = InputRoute.candidates(machine);
        Object2ObjectLinkedOpenHashMap<GTRecipeType, ObjectList<InputRoute>> groups = null;
        for (int i = 0; i < routes.size(); i++) {
            var input = routes.get(i);
            var type = input.typeOr(base);
            if (type == base && groups == null) continue;
            if (groups == null) {
                groups = new Object2ObjectLinkedOpenHashMap<>();
                if (i > 0) groups.put(base, new ObjectArrayList<>(routes.subList(0, i)));
            }
            groups.computeIfAbsent(type, ignored -> new ObjectArrayList<>()).add(input);
        }
        if (groups == null) return openType(machine, base, routes, base.db().iterator(machine, r -> true));
        // All modes use the same input keys. Each index still needs its own cursor and route checks.
        var firstType = groups.firstKey();
        var inputs = firstType.db().iterator(machine, r -> true);
        RecipeSearch first = null;
        RecipeSearch last = null;
        for (var group : groups.object2ObjectEntrySet()) {
            var type = group.getKey();
            var recipes = inputs == null || type == firstType ? inputs : inputs.forDatabase(type.db());
            RecipeSearch search = openType(machine, type, group.getValue(), recipes);
            if (search == null) continue;
            if (last == null) first = search;
            else last.following = search;
            last = search;
        }
        return first;
    }

    private static @Nullable RecipeSearch openType(IRecipeLogicMachine machine, GTRecipeType type,
                                                   ObjectList<InputRoute> routes, @Nullable RecipeIterator recipes) {
        var custom = type.getCustomRecipeLogicRunners();
        if ((recipes == null || !recipes.hasNext()) && custom.isEmpty()) return null;
        return new RecipeSearch(machine, recipes, null, custom, routes);
    }

    /** A caller-supplied recipe still needs a matching route and the machine's modifiers. */
    public static RecipeSearch of(IRecipeLogicMachine machine, GTRecipe recipe) {
        return new RecipeSearch(machine, null, recipe, List.of(), InputRoute.candidates(machine));
    }

    /**
     * Returns the next complete match, or null when exhausted. Reuse the last route only after a successful
     * debit. Re-evaluate its inputs, parallelism and remaining power against the live machine on every call.
     */
    public @Nullable GTRecipe next(boolean repeat) {
        if (!exhausted) {
            var match = nextInType(repeat);
            if (match != null) return match;
            exhausted = true;
        }
        if (following == null) return null;
        var result = following.next(repeat);
        original = following.original;
        retry = result == null && (retry || following.retry);
        return result;
    }

    private @Nullable GTRecipe nextInType(boolean repeat) {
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
                    var input = routes.get(route++);
                    if (!input.permits(template)) continue;
                    var match = prepare(template.copyFor(input));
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
                if (recipe == null || !input.permits(recipe) || !logic.acceptsRecipe(recipe)) continue;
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
