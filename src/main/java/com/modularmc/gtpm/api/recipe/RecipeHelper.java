package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.condition.RecipeConditionType;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.data.recipe.builder.GTRecipeBuilder;
import com.modularmc.gtpm.utils.TagUtil;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.display.FluidStackContentsFactory;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class RecipeHelper {

    @EnUS("Condition Fails")
    @ZhCN("条件不足")
    private static final String CONDITION_FAILS_KEY = "gtpm.recipe_logic.condition_fails";

    /** Resolves concrete recipe variants without discarding the components of non-simple ingredients. */
    public static Stream<ItemStack> itemStacks(Ingredient ingredient) {
        if (ingredient.isSimple()) return ingredient.items().map(ItemStack::new);
        return ingredient.display().resolve(ContextMap.EMPTY, SlotDisplay.ItemStackContentsFactory.INSTANCE);
    }

    public static Stream<ItemStack> itemStacks(SizedIngredient ingredient) {
        return itemStacks(ingredient.ingredient()).map(item -> item.copyWithCount(ingredient.count()));
    }

    /** Resolve fluid components independently of the amount on the sized ingredient. */
    public static Stream<FluidStack> fluidStacks(FluidIngredient ingredient) {
        if (ingredient instanceof IntProviderFluidIngredient ranged) return fluidStacks(ranged.getInner());
        if (ingredient.isSimple()) return ingredient.fluids().stream().map(fluid -> new FluidStack(fluid, 1));
        return ingredient.display().resolve(ContextMap.EMPTY, FluidStackContentsFactory.INSTANCE);
    }

    public static Stream<FluidStack> fluidStacks(SizedFluidIngredient ingredient) {
        return fluidStacks(ingredient.ingredient()).map(fluid -> fluid.copyWithAmount(ingredient.amount()));
    }

    public static long getRealEUt(@NotNull GTRecipe recipe) {
        long stack = recipe.getInputEUt();
        if (stack != 0) return stack;
        return recipe.getOutputEUt();
    }

    public static long getRealEUt(@NotNull GTRecipeDefinition recipe) {
        long stack = recipe.getInputEUt();
        if (stack != 0) return stack;
        return recipe.getOutputEUt();
    }

    /**
     * Get a pair of the absolute EU/t value this recipe inputs or outputs and if it's input or output
     *
     * @param recipe
     * @return signed EU/t. Positive values are recipe inputs, negative values are recipe outputs.
     */
    public static long getRealEUtWithIO(@NotNull GTRecipe recipe) {
        long stack = recipe.getInputEUt();
        if (stack != 0) return stack;
        return -recipe.getOutputEUt();
    }

    public static long getRealEUtWithIO(@NotNull GTRecipeDefinition recipe) {
        long stack = recipe.getInputEUt();
        if (stack != 0) return stack;
        return -recipe.getOutputEUt();
    }

    public static int getRecipeEUtTier(GTRecipe recipe) {
        return recipe.tier;
    }

    public static int getRecipeEUtTier(GTRecipeDefinition recipe) {
        return recipe.tier;
    }

    public static int getPreOCRecipeEuTier(GTRecipe recipe) {
        return recipe.tier;
    }

    public static int getPreOCRecipeEuTier(GTRecipeDefinition recipe) {
        return recipe.tier;
    }

    public static long calculateEUt(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents) {
        var outputs = contents.get(EURecipeCapability.CAP);
        if (outputs == null) return 0;
        long eut = 0;
        for (var content : outputs) {
            eut += EURecipeCapability.CAP.of(content.content);
        }
        return eut;
    }

    public static <T> List<T> getInputContents(GTRecipeBuilder builder, RecipeCapability<T> capability) {
        return builder.input.getOrDefault(capability, Collections.emptyList()).stream()
                .map(content -> capability.of(content.getContent()))
                .collect(Collectors.toList());
    }

    public static <T> List<T> getInputContents(GTRecipe recipe, RecipeCapability<T> capability) {
        return recipe.getInputContents(capability).stream()
                .map(content -> capability.of(content.getContent()))
                .collect(Collectors.toList());
    }

    public static <T> List<T> getOutputContents(GTRecipeBuilder builder, RecipeCapability<T> capability) {
        return builder.output.getOrDefault(capability, Collections.emptyList()).stream()
                .map(content -> capability.of(content.getContent()))
                .collect(Collectors.toList());
    }

    public static <T> List<T> getOutputContents(GTRecipe recipe, RecipeCapability<T> capability) {
        return recipe.getOutputContents(capability).stream()
                .map(content -> capability.of(content.getContent()))
                .collect(Collectors.toList());
    }

    /*
     * Those who use these methods should note that these methods do not guarantee that the returned values are valid,
     * because the relevant data, such as tag information, may not be loaded at the time these methods are called.
     * Methods for getting Recipe Builder input items or fluids are not provided, as these data are not yet loaded when
     * they are needed.
     */

    /**
     * get all input items from GTRecipes
     *
     * @param recipe GTRecipe
     * @return all input items
     */
    public static List<ItemStack> getInputItems(GTRecipe recipe) {
        return recipe.getInputContents(ItemRecipeCapability.CAP).stream()
                .map(content -> ItemRecipeCapability.CAP.of(content.getContent()))
                .flatMap(ingredient -> itemStacks(ingredient).limit(1))
                .collect(Collectors.toList());
    }

    /**
     * get all input fluids from GTRecipes
     *
     * @param recipe GTRecipe
     * @return all input fluids
     */
    public static List<FluidStack> getInputFluids(GTRecipe recipe) {
        return recipe.getInputContents(FluidRecipeCapability.CAP).stream()
                .map(content -> FluidRecipeCapability.CAP.of(content.getContent()))
                .flatMap(ingredient -> fluidStacks(ingredient).limit(1))
                .collect(Collectors.toList());
    }

    /**
     * get all output items from GTRecipes
     *
     * @param recipe GTRecipe
     * @return all output items
     */
    public static List<ItemStack> getOutputItems(GTRecipe recipe) {
        return recipe.getOutputContents(ItemRecipeCapability.CAP).stream()
                .map(content -> ItemRecipeCapability.CAP.of(content.getContent()))
                .flatMap(ingredient -> itemStacks(ingredient).limit(1))
                .collect(Collectors.toList());
    }

    /**
     * get all output items from GTRecipeBuilder
     *
     * @param builder GTRecipeBuilder
     * @return all output items
     */
    public static List<ItemStack> getOutputItems(GTRecipeBuilder builder) {
        return builder.output.getOrDefault(ItemRecipeCapability.CAP, Collections.emptyList()).stream()
                .map(content -> ItemRecipeCapability.CAP.of(content.getContent()))
                .flatMap(ingredient -> itemStacks(ingredient).limit(1))
                .collect(Collectors.toList());
    }

    /**
     * get all output fluids from GTRecipes
     *
     * @param recipe GTRecipe
     * @return all output fluids
     */
    public static List<FluidStack> getOutputFluids(GTRecipe recipe) {
        return recipe.getOutputContents(FluidRecipeCapability.CAP).stream()
                .map(content -> FluidRecipeCapability.CAP.of(content.getContent()))
                .flatMap(ingredient -> fluidStacks(ingredient).limit(1))
                .collect(Collectors.toList());
    }

    /**
     * get all output fluids from GTRecipeBuilder
     *
     * @param builder GTRecipeBuilder
     * @return all output fluids
     */
    public static List<FluidStack> getOutputFluids(GTRecipeBuilder builder) {
        return builder.output.getOrDefault(FluidRecipeCapability.CAP, Collections.emptyList()).stream()
                .map(content -> FluidRecipeCapability.CAP.of(content.getContent()))
                .flatMap(ingredient -> fluidStacks(ingredient).limit(1))
                .collect(Collectors.toList());
    }

    public static ActionResult matchRecipe(IRecipeCapabilityHolder holder, GTRecipe recipe) {
        return match(holder, recipe, true, false);
    }

    public static ActionResult matchTickRecipe(IRecipeCapabilityHolder holder, GTRecipe recipe) {
        return recipe.hasTick() ? match(holder, recipe, false, true) : ActionResult.SUCCESS;
    }

    public static ActionResult matchContents(IRecipeCapabilityHolder holder, GTRecipe recipe) {
        return match(holder, recipe, true, recipe.hasTick());
    }

    private static ActionResult match(IRecipeCapabilityHolder holder, GTRecipe recipe, boolean initial, boolean tick) {
        if (!holder.hasCapabilityProxies()) return ActionResult.FAIL_NO_CAPABILITIES;
        if (recipe.getInputRoute() != null) return matchRoute(holder, recipe, initial, tick);
        var result = ActionResult.FAIL_NO_CAPABILITIES;
        for (var route : InputRoute.candidates(holder)) {
            if (!route.permits(recipe)) continue;
            result = matchRoute(holder, recipe.copyFor(route), initial, tick);
            if (result.isSuccess()) {
                recipe.bindInput(route);
                break;
            }
        }
        return result;
    }

    private static ActionResult matchRoute(IRecipeCapabilityHolder holder, GTRecipe recipe, boolean initial,
                                           boolean tick) {
        if (initial) {
            var input = handleRecipe(holder, recipe, IO.IN, recipe.inputs, false, true);
            if (!input.isSuccess()) return input;
            var output = handleRecipe(holder, recipe, IO.OUT, recipe.outputs, false, true);
            if (!output.isSuccess()) return output;
        }
        if (!tick) return ActionResult.SUCCESS;
        var input = handleRecipe(holder, recipe, IO.IN, recipe.tickInputs, true, true);
        if (!input.isSuccess()) return input;
        return handleRecipe(holder, recipe, IO.OUT, recipe.tickOutputs, true, true);
    }

    public static ActionResult handleRecipeIO(IRecipeCapabilityHolder holder, GTRecipe recipe, IO io) {
        if (!holder.hasCapabilityProxies() || io == IO.BOTH) return ActionResult.FAIL_NO_CAPABILITIES;
        return handleRecipe(holder, recipe, io, io == IO.IN ? recipe.inputs : recipe.outputs, false, false);
    }

    /** Preview both sides once, then debit only after every tick input and output matched. */
    public static ActionResult consumeTickInputs(IRecipeCapabilityHolder holder, GTRecipe recipe) {
        var check = match(holder, recipe, false, true);
        if (!check.isSuccess() || recipe.tickInputs.isEmpty()) return check;
        return handleRecipe(holder, recipe, IO.IN, recipe.tickInputs, true, false);
    }

    private static ActionResult handleRecipe(IRecipeCapabilityHolder holder, GTRecipe recipe, IO io,
                                             Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                             boolean isTick, boolean simulated) {
        if (contents.isEmpty()) return ActionResult.PASS_NO_CONTENTS;
        var result = new RecipeRunner(recipe, io, isTick, holder, simulated).handle(contents);
        if (result.isSuccess() || result.capability() == null) return result;
        if (!simulated && GTPMConfigHolder.INSTANCE.dev.debug) {
            GTPM.LOGGER.warn("IO {} Error while handling recipe {} for {}", io, recipe, holder);
        }
        String key = "gtpm.recipe_logic.insufficient_" + (io == IO.IN ? "in" : "out");
        return ActionResult.fail(Component.translatable(key).append(": ").append(result.capability().getName()),
                result.capability(), io);
    }

    /**
     * Check whether all conditions of a recipe are valid
     *
     * @param recipe      the recipe to test
     * @param recipeLogic the logic to test against the conditions
     * @return the list of failed conditions, or success if all conditions are satisfied
     */
    public static ActionResult checkConditions(GTRecipe recipe, @NotNull RecipeLogic recipeLogic) {
        return checkConditions(recipe, recipeLogic, false);
    }

    public static ActionResult checkConditions(GTRecipe recipe, @NotNull RecipeLogic recipeLogic,
                                               boolean onlyCheckPerTick) {
        Reference2ObjectArrayMap<RecipeConditionType<?>, ObjectArrayList<RecipeCondition<?>>> alternatives = null;
        for (int i = 0; i < recipe.conditions.size(); i++) {
            var condition = recipe.conditions.get(i);
            if (onlyCheckPerTick && !condition.perTick()) continue;
            if (condition.isOr()) {
                if (alternatives == null) alternatives = new Reference2ObjectArrayMap<>();
                alternatives.computeIfAbsent(condition.getType(), type -> new ObjectArrayList<>(2)).add(condition);
            } else if (!condition.check(recipe, recipeLogic)) {
                return ActionResult.fail(Component.translatable(CONDITION_FAILS_KEY)
                        .append(": ").append(condition.getTooltips()), null, null);
            }
        }
        if (alternatives == null) return ActionResult.SUCCESS;

        groups:
        for (var group : alternatives.values()) {
            for (var condition : group) {
                if (condition.check(recipe, recipeLogic)) continue groups;
            }
            var reason = Component.translatable(CONDITION_FAILS_KEY).append(": ");
            for (var condition : group) reason.append(condition.getTooltips());
            return ActionResult.fail(reason, null, null);
        }
        return ActionResult.SUCCESS;
    }

    /** Limit products without changing the original order or allocating a copy for an unrestricted machine. */
    @Contract(pure = true)
    public static GTRecipe trimRecipeOutputs(GTRecipe recipe, Reference2IntMap<RecipeCapability<?>> limits) {
        if (limits.isEmpty()) return recipe;
        return recipe.withOutputs(trim(recipe.outputs, limits), trim(recipe.tickOutputs, limits));
    }

    private static Reference2ObjectMap<RecipeCapability<?>, List<Content>> trim(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                                                                Reference2IntMap<RecipeCapability<?>> limits) {
        var result = contents;
        for (var it = Reference2ObjectMaps.fastIterator(contents); it.hasNext();) {
            var entry = it.next();
            var cap = entry.getKey();
            var products = entry.getValue();
            int limit = limits.getOrDefault(cap, -1);
            if (limit < 0 || limit >= products.size()) continue;
            if (result == contents) result = new Reference2ObjectArrayMap<>(contents);
            if (limit == 0) {
                result.remove(cap);
                continue;
            }
            // Reserve space for guaranteed products first. Keep the original order within each priority.
            var kept = new ObjectArrayList<Content>(limit);
            for (var product : products) {
                if (!product.isChanced()) kept.add(product);
                if (kept.size() == limit) break;
            }
            if (kept.size() < limit) {
                for (var product : products) {
                    if (product.isChanced()) kept.add(product);
                    if (kept.size() == limit) break;
                }
            }
            result.put(cap, kept);
        }
        return result;
    }

    public static int getRatioForDistillery(SizedFluidIngredient fluidInput, SizedFluidIngredient fluidOutput,
                                            @Nullable ItemStack output) {
        int[] divisors = new int[] { 2, 5, 10, 25, 50 };
        int ratio = -1;

        for (int divisor : divisors) {

            if (!isFluidStackDivisibleForDistillery(fluidInput, divisor))
                continue;

            if (!isFluidStackDivisibleForDistillery(fluidOutput, divisor))
                continue;

            if (output != null && output.getCount() % divisor != 0)
                continue;

            ratio = divisor;
        }

        return Math.max(1, ratio);
    }

    public static boolean isFluidStackDivisibleForDistillery(SizedFluidIngredient fluidStack, int divisor) {
        return fluidStack.amount() % divisor == 0 && fluidStack.amount() / divisor >= 25;
    }

    public static SizedFluidIngredient makeSizedFluidIngredient(FluidStack stack) {
        return new SizedFluidIngredient(makeFluidIngredient(stack), stack.getAmount());
    }

    public static FluidIngredient makeFluidIngredient(FluidStack stack) {
        var tagKey = TagUtil.createFluidTag(BuiltInRegistries.FLUID.getKey(stack.getFluid()).getPath());
        var fluids = BuiltInRegistries.FLUID.getOrThrow(tagKey);
        return stack.isComponentsPatchEmpty() ? FluidIngredient.of(fluids) :
                DataComponentFluidIngredient.of(true, stack.getComponents(), fluids);
    }

    public static SizedIngredient makeSizedIngredient(ItemStack stack) {
        return new SizedIngredient(makeItemIngredient(stack), stack.getCount());
    }

    public static Ingredient makeItemIngredient(ItemStack stack) {
        if (stack.isComponentsPatchEmpty()) {
            return Ingredient.of(stack.getItem());
        } else {
            return DataComponentIngredient.of(true, stack);
        }
    }
}
