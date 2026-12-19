package com.modularmc.gtpm.integration.emi.recipe;

import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.ingredient.IntCircuitIngredient;
import com.modularmc.gtpm.common.recipe.condition.ResearchCondition;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.xei.GTRecipeUI;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventDispatcher;
import com.lowdragmc.lowdraglib2.integration.xei.emi.EMIUIEvents;
import com.lowdragmc.lowdraglib2.integration.xei.emi.handler.EMIRecipeIngredientHandler;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;

/** Ingredient projection for one recipe display, independent of the UI used to render it. */
@ApiStatus.Internal
public record GTEmiIngredients(ObjectList<EmiIngredient> inputs, ObjectList<EmiIngredient> catalysts,
                               ObjectList<EmiStack> outputs) {

    public static GTEmiIngredients create(GTRecipeDefinition recipe) {
        return create(recipe, new EmiTagStacks());
    }

    static GTEmiIngredients create(GTRecipeDefinition recipe, EmiTagStacks tags) {
        GTEmiIngredients ingredients = new GTEmiIngredients(new ObjectArrayList<>(), new ObjectArrayList<>(),
                new ObjectArrayList<>());
        boolean needsUI = ingredients.addContents(recipe.inputs, recipe.tickInputs, IO.IN, tags);
        needsUI |= ingredients.addContents(recipe.outputs, recipe.tickOutputs, IO.OUT, tags);
        ingredients.addResearch(recipe);
        if (needsUI) {
            ingredients.addCustomCapabilities(recipe);
        }
        return ingredients;
    }

    private boolean addContents(Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                Reference2ObjectMap<RecipeCapability<?>, List<Content>> tickContents, IO io,
                                EmiTagStacks tags) {
        boolean needsUI = false;
        boolean hasTickContents = !tickContents.isEmpty();
        var regular = Reference2ObjectMaps.fastIterator(contents);
        while (regular.hasNext()) {
            var entry = regular.next();
            RecipeCapability<?> capability = entry.getKey();
            needsUI |= addContents(capability, entry.getValue(), io, tags);
            if (hasTickContents) {
                needsUI |= addContents(capability, tickContents.getOrDefault(capability, ObjectList.of()), io, tags);
            }
        }
        if (!hasTickContents) return needsUI;

        var ticking = Reference2ObjectMaps.fastIterator(tickContents);
        while (ticking.hasNext()) {
            var entry = ticking.next();
            if (!contents.containsKey(entry.getKey())) {
                needsUI |= addContents(entry.getKey(), entry.getValue(), io, tags);
            }
        }
        return needsUI;
    }

    private boolean addContents(RecipeCapability<?> capability, List<Content> contents, IO io, EmiTagStacks tags) {
        if (capability == ItemRecipeCapability.CAP) {
            for (Content content : contents) {
                var ingredient = ItemRecipeCapability.CAP.of(content.content);
                boolean catalyst = content.chance == 0 ||
                        ingredient.ingredient().getCustomIngredient() instanceof IntCircuitIngredient;
                ObjectList<? super EmiStack> target = io == IO.OUT ? outputs : catalyst ? catalysts : inputs;
                tags.append(ItemRecipeCapability.mapItem(ingredient), target);
            }
            return false;
        }
        if (capability == FluidRecipeCapability.CAP) {
            for (Content content : contents) {
                var ingredient = FluidRecipeCapability.CAP.of(content.content);
                ObjectList<? super EmiStack> target = io == IO.OUT ? outputs : content.chance == 0 ? catalysts : inputs;
                tags.append(FluidRecipeCapability.mapFluid(ingredient), target);
            }
            return false;
        }
        return capability != EURecipeCapability.CAP && capability != CWURecipeCapability.CAP;
    }

    private void addResearch(GTRecipeDefinition recipe) {
        if (recipe.recipeType.isHasResearchSlot() && GTPMConfigHolder.INSTANCE.machines.enableResearch) {
            for (var condition : recipe.conditions) {
                if (condition instanceof ResearchCondition research) {
                    for (var stack : ItemRecipeCapability.mapResearchItems(research, recipe.recipeType)) {
                        catalysts.add(EmiStack.of(stack));
                    }
                    break;
                }
            }
        }
    }

    private void addCustomCapabilities(GTRecipeDefinition recipe) {
        int tier = RecipeHelper.getRecipeEUtTier(recipe);
        UIElement root = new UIElement();
        GTRecipeUI.createXEIIngredientElements(recipe, tier, tier,
                capability -> capability != ItemRecipeCapability.CAP && capability != FluidRecipeCapability.CAP &&
                        capability != EURecipeCapability.CAP && capability != CWURecipeCapability.CAP)
                .forEach(root::addChild);
        EMIRecipeIngredientHandler ingredients = new EMIRecipeIngredientHandler();
        UIEvent event = UIEvent.create(EMIUIEvents.RECIPE_INGREDIENT);
        event.target = root;
        event.customData = ingredients;
        UIEventDispatcher.dispatchAllChildren(event);
        inputs.addAll(ingredients.inputs);
        catalysts.addAll(ingredients.catalysts);
        outputs.addAll(ingredients.outputs);
    }
}
