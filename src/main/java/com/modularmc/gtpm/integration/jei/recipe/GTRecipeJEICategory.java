package com.modularmc.gtpm.integration.jei.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.category.GTRecipeCategory;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.integration.xei.GTRecipeUI;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.integration.xei.jei.ModularUIRecipeCategory;

import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * JEI category for GT recipe displays.
 */
public class GTRecipeJEICategory extends ModularUIRecipeCategory<GTRecipeDefinition> {

    public static final Function<GTRecipeCategory, IRecipeType<GTRecipeDefinition>> TYPES = Util
            .memoize(c -> IRecipeType.create(c.registryKey, GTRecipeDefinition.class));

    private final GTRecipeCategory category;
    private final int width;
    private final int height;
    private final IDrawable icon;

    public GTRecipeJEICategory(@NotNull GTRecipeCategory category) {
        super(GTRecipeJEICategory::createModularUI);
        this.category = category;
        var size = category.getRecipeType().getRecipeUI().getXEIRecipeUISize();
        this.width = size.width();
        this.height = size.height();
        this.icon = toDrawable(category.getIcon(), 16, 16);
    }

    public static void registerRecipes(IRecipeRegistration registration) {
        var subCategories = new ObjectArrayList<GTRecipeCategory>();
        for (GTRecipeCategory category : GTRegistries.RECIPE_CATEGORIES) {
            if (!category.shouldRegisterDisplays()) continue;
            var type = category.getRecipeType();
            if (category != type.getCategory()) {
                subCategories.add(category);
                continue;
            }
            var wrapped = List.copyOf(type.getClientRecipesInCategory(category));
            registration.addRecipes(TYPES.apply(category), wrapped);
        }
        for (GTRecipeCategory subCategory : subCategories) {
            if (!subCategory.shouldRegisterDisplays()) continue;
            var type = subCategory.getRecipeType();
            var wrapped = List.copyOf(type.getClientRecipesInCategory(subCategory));
            registration.addRecipes(TYPES.apply(subCategory), wrapped);
        }
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineDefinition machine : GTRegistries.MACHINES) {
            for (GTRecipeType type : machine.getRecipeTypes()) {
                for (GTRecipeCategory category : type.getClientCategories()) {
                    if (!category.isXEIVisible() && !GTPM.isDev()) continue;
                    registration.addCraftingStation(machineType(category), machine.asStack());
                }
            }
        }
    }

    public static IRecipeType<?> machineType(GTRecipeCategory category) {
        if (category == GTRecipeTypes.FURNACE_RECIPES.getCategory()) return RecipeTypes.SMELTING;
        return TYPES.apply(category);
    }

    @Override
    @NotNull
    public IRecipeType<GTRecipeDefinition> getRecipeType() {
        return TYPES.apply(category);
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    @NotNull
    public Component getTitle() {
        return Component.translatable(category.getLanguageKey());
    }

    @Override
    public @Nullable Identifier getIdentifier(@NotNull GTRecipeDefinition recipe) {
        return recipe.id;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, GTRecipeDefinition recipe, IFocusGroup focuses) {
        super.setRecipe(builder, recipe, focuses);
        addCustomIngredients(builder, recipe.inputs, RecipeIngredientRole.INPUT);
        addCustomIngredients(builder, recipe.tickInputs, RecipeIngredientRole.INPUT);
        addCustomIngredients(builder, recipe.outputs, RecipeIngredientRole.OUTPUT);
        addCustomIngredients(builder, recipe.tickOutputs, RecipeIngredientRole.OUTPUT);
    }

    private static void addCustomIngredients(IRecipeLayoutBuilder builder,
                                             Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents,
                                             RecipeIngredientRole role) {
        var entries = Reference2ObjectMaps.fastIterator(contents);
        while (entries.hasNext()) {
            var entry = entries.next();
            if (!GTRecipeUI.isCustomCapability(entry.getKey())) continue;
            for (var content : entry.getValue()) {
                boolean catalyst = role == RecipeIngredientRole.INPUT && content.chance == 0;
                addCustomIngredient(builder, entry.getKey(), content, catalyst ? RecipeIngredientRole.CRAFTING_STATION : role);
            }
        }
    }

    private static <T> void addCustomIngredient(IRecipeLayoutBuilder builder, RecipeCapability<T> capability,
                                                Content content, RecipeIngredientRole role) {
        T value = capability.of(content.content);
        for (var stack : capability.getRecipeViewerStacks(value)) {
            if (!stack.isEmpty()) builder.addInvisibleIngredients(role).add(stack);
        }
        for (var fluid : capability.getRecipeViewerFluidStacks(value)) {
            if (!fluid.isEmpty()) {
                builder.addInvisibleIngredients(role)
                        .add(fluid.getFluid(), fluid.getAmount(), fluid.getComponentsPatch());
            }
        }
    }

    private static ModularUI createModularUI(GTRecipeDefinition recipe) {
        int tier = RecipeHelper.getRecipeEUtTier(recipe);
        return GTRecipeUI.createModularUI(recipe, tier, tier);
    }

    private static IDrawable toDrawable(IGuiTexture texture, int width, int height) {
        return new IDrawable() {

            @Override
            public int getWidth() {
                return width;
            }

            @Override
            public int getHeight() {
                return height;
            }

            @Override
            public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
                GUIContext.of(graphics, 0, 0, 0).drawTexture(texture, xOffset, yOffset, width, height);
            }
        };
    }
}
