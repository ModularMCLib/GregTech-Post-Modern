package com.modularmc.gtpm.integration.jei.orevein;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.worldgen.bedrockore.BedrockOreDefinition;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.integration.xei.widgets.GTBedrockOreWidget;

import com.lowdragmc.lowdraglib2.integration.xei.jei.ModularUIRecipeCategory;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;

public class GTBedrockOreInfoCategory extends ModularUIRecipeCategory<Holder<BedrockOreDefinition>> {

    // JEI takes a runtime class token, which cannot retain the holder type parameter.
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public final static IRecipeType<Holder<BedrockOreDefinition>> RECIPE_TYPE = IRecipeType.create(
            GTPM.id("bedrock_ore_diagram"), (Class) Holder.class);
    private final int width;
    private final int height;
    private final IDrawable icon;

    public GTBedrockOreInfoCategory(IJeiHelpers helpers) {
        super(ore -> GTBedrockOreWidget.createModularUI(ore, GTBedrockOreWidget.JEI_HEIGHT));
        this.width = GTBedrockOreWidget.WIDTH;
        this.height = GTBedrockOreWidget.JEI_HEIGHT;
        this.icon = helpers.getGuiHelper().createDrawableItemStack(Items.RAW_IRON.getDefaultInstance());
    }

    public static void registerRecipes(IRecipeRegistration registry) {
        var level = Minecraft.getInstance().level;
        var bedrockOres = level.registryAccess()
                .lookupOrThrow(GTRegistries.BEDROCK_ORE_REGISTRY);
        registry.addRecipes(RECIPE_TYPE, bedrockOres.listElements()
                .filter(ore -> ore.value().canGenerate())
                .<Holder<BedrockOreDefinition>>map(Function.identity())
                .toList());
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RECIPE_TYPE, GTItems.PROSPECTOR_HV.asStack(), GTItems.PROSPECTOR_LuV.asStack());
    }

    @NotNull
    @Override
    public IRecipeType<Holder<BedrockOreDefinition>> getRecipeType() {
        return RECIPE_TYPE;
    }

    @NotNull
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
    public @NotNull Component getTitle() {
        return Component.translatable("gtpm.jei.bedrock_ore_diagram");
    }
}
