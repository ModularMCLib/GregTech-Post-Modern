package com.modularmc.gtpm.integration.jei.orevein;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.worldgen.bedrockfluid.BedrockFluidDefinition;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.integration.xei.widgets.GTBedrockFluidWidget;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import com.lowdragmc.lowdraglib2.integration.xei.jei.ModularUIRecipeCategory;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;

import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;

@TransKey("fluid.spawnlocation.name")
@EnUS("Fluid Vein Information")
@ZhCN("流体矿脉信息")
public class GTBedrockFluidInfoCategory extends ModularUIRecipeCategory<Holder<BedrockFluidDefinition>> {

    // JEI takes a runtime class token, which cannot retain the holder type parameter.
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public final static IRecipeType<Holder<BedrockFluidDefinition>> RECIPE_TYPE = IRecipeType.create(
            GTPM.id("bedrock_fluid_diagram"), (Class) Holder.class);
    private final int width;
    private final int height;
    private final IDrawable icon;

    public GTBedrockFluidInfoCategory(IJeiHelpers helpers) {
        super(fluid -> GTBedrockFluidWidget.createModularUI(fluid, GTBedrockFluidWidget.JEI_HEIGHT));
        this.width = GTBedrockFluidWidget.WIDTH;
        this.height = GTBedrockFluidWidget.JEI_HEIGHT;
        this.icon = helpers.getGuiHelper()
                .createDrawableItemStack(GTMaterials.Oil.getBucket().getDefaultInstance());
    }

    public static void registerRecipes(IRecipeRegistration registry) {
        var fluids = Minecraft.getInstance().level.registryAccess()
                .lookupOrThrow(GTRegistries.BEDROCK_FLUID_REGISTRY);
        registry.addRecipes(RECIPE_TYPE, fluids.listElements()
                .filter(fluid -> fluid.value().canGenerate())
                .<Holder<BedrockFluidDefinition>>map(Function.identity())
                .toList());
    }

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RECIPE_TYPE, GTItems.PROSPECTOR_HV.asStack(), GTItems.PROSPECTOR_LuV.asStack());
    }

    @NotNull
    public IRecipeType<Holder<BedrockFluidDefinition>> getRecipeType() {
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
        return Component.translatable("gtpm.jei.bedrock_fluid_diagram");
    }
}
