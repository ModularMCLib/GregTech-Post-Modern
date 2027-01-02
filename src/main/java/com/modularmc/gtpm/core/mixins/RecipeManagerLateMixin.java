package com.modularmc.gtpm.core.mixins;

import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.common.data.GTRecipes;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.neoforge.common.conditions.ConditionContext;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = RecipeManager.class, priority = 1500)
public abstract class RecipeManagerLateMixin {

    @Shadow
    @Final
    private HolderLookup.Provider registries;

    @Shadow
    private RecipeMap recipes;

    // Both startup and /reload reach this point after the new tags and default item components are bound.
    @Inject(method = "finalizeRecipeLoading", at = @At("HEAD"))
    private void gtpm$prepareMachineRecipes(FeatureFlagSet enabledFlags, CallbackInfo ci) {
        var context = new ConditionContext(List.of(), GTRegistries.builtinRegistry(), registries, enabledFlags);
        recipes = GTRecipes.prepareMachineRecipes(recipes, registries, context);
    }
}
