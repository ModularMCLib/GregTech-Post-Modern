package com.modularmc.gtpm.integration.jei.orevein;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.ChemicalHelper;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.data.worldgen.GTOreDefinition;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.integration.xei.widgets.GTOreVeinWidget;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import com.lowdragmc.lowdraglib2.integration.xei.jei.ModularUIRecipeCategory;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;

@TransKey("ore.spawnlocation.name")
@EnUS("Ore Spawn Information")
@ZhCN("矿物生成信息")
public class GTOreVeinInfoCategory extends ModularUIRecipeCategory<Holder<GTOreDefinition>> {

    // JEI takes a runtime class token, which cannot retain the holder type parameter.
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public final static IRecipeType<Holder<GTOreDefinition>> RECIPE_TYPE = IRecipeType.create(GTPM.id("ore_vein_diagram"),
            (Class) Holder.class);
    private final int width;
    private final int height;
    private final IDrawable icon;

    public GTOreVeinInfoCategory(IJeiHelpers helpers) {
        super(ore -> GTOreVeinWidget.createModularUI(ore, GTOreVeinWidget.JEI_HEIGHT));
        this.width = GTOreVeinWidget.WIDTH;
        this.height = GTOreVeinWidget.JEI_HEIGHT;
        this.icon = helpers.getGuiHelper()
                .createDrawableItemStack(ChemicalHelper.get(TagPrefix.rawOre, GTMaterials.Iron));
    }

    public static void registerRecipes(IRecipeRegistration registry) {
        var level = Minecraft.getInstance().level;
        var ores = level.registryAccess()
                .lookupOrThrow(GTRegistries.ORE_VEIN_REGISTRY);
        registry.addRecipes(RECIPE_TYPE, ores.listElements()
                .filter(ore -> ore.value().canGenerate())
                .<Holder<GTOreDefinition>>map(Function.identity())
                .toList());
    }

    @Override
    public void setRecipe(@NotNull IRecipeLayoutBuilder builder, @NotNull Holder<GTOreDefinition> definition,
                          @NotNull IFocusGroup focuses) {
        super.setRecipe(builder, definition, focuses);
        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT)
                .addItemStacks(GTOreVeinWidget.getContainedOresAndBlocks(definition.value()));
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RECIPE_TYPE, GTItems.PROSPECTOR_LV.asStack(),
                GTItems.PROSPECTOR_HV.asStack(), GTItems.PROSPECTOR_LuV.asStack());
    }

    @Override
    public @NotNull IRecipeType<Holder<GTOreDefinition>> getRecipeType() {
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
        return Component.translatable("gtpm.jei.ore_vein_diagram");
    }
}
