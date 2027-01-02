package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.recipe.*;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GTRecipeSerializers {

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<StrictShapedRecipe>> CRAFTING_SHAPED_STRICT = REGISTRATE
            .generic("crafting_shaped_strict", Registries.RECIPE_SERIALIZER, () -> StrictShapedRecipe.SERIALIZER)
            .register();
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedEnergyTransferRecipe>> CRAFTING_SHAPED_ENERGY_TRANSFER = REGISTRATE
            .generic("crafting_shaped_energy_transfer", Registries.RECIPE_SERIALIZER,
                    () -> ShapedEnergyTransferRecipe.SERIALIZER)
            .register();
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedFluidContainerRecipe>> CRAFTING_SHAPED_FLUID_CONTAINER = REGISTRATE
            .generic("crafting_shaped_fluid_container", Registries.RECIPE_SERIALIZER,
                    () -> ShapedFluidContainerRecipe.SERIALIZER)
            .register();

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ToolHeadReplaceRecipe>> CRAFTING_TOOL_HEAD_REPLACE = REGISTRATE
            .generic("crafting_tool_head_replace", Registries.RECIPE_SERIALIZER,
                    () -> new RecipeSerializer<>(CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC)
                            .xmap(ToolHeadReplaceRecipe::new, ToolHeadReplaceRecipe::category),
                            CraftingBookCategory.STREAM_CODEC.<RegistryFriendlyByteBuf>cast().map(ToolHeadReplaceRecipe::new, ToolHeadReplaceRecipe::category)))
            .register();
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FacadeCoverRecipe>> CRAFTING_FACADE_COVER = REGISTRATE
            .generic("crafting_facade_cover", Registries.RECIPE_SERIALIZER,
                    () -> new RecipeSerializer<>(CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC)
                            .xmap(FacadeCoverRecipe::new, FacadeCoverRecipe::category),
                            CraftingBookCategory.STREAM_CODEC.<RegistryFriendlyByteBuf>cast().map(FacadeCoverRecipe::new, FacadeCoverRecipe::category)))
            .register();

    public static void init() {}
}
