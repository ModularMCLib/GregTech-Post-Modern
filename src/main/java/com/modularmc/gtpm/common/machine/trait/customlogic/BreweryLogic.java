package com.modularmc.gtpm.common.machine.trait.customlogic;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.fluid.potion.PotionFluidHelper;
import com.modularmc.gtpm.core.mixins.PotionBrewingAccessor;
import com.modularmc.gtpm.utils.TagUtil;

import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.brewing.BrewingRecipe;
import net.neoforged.neoforge.common.brewing.IBrewingRecipe;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.modularmc.gtpm.api.GTValues.*;

// TODO: Make these static recipes
public enum BreweryLogic implements GTRecipeType.ICustomRecipeLogic {

    INSTANCE;

    private static final Function<Fluid, TagKey<Fluid>> FLUID_TAGS = Util
            .memoize(fluid -> TagUtil.createFluidTag(BuiltInRegistries.FLUID.getKey(fluid).getPath()));
    private static final Function<PotionBrewing.Mix<Potion>, FluidStack> MIX_INPUTS = Util
            .memoize(mix -> PotionFluidHelper.getFluidFromPotion(mix.from(), PotionFluidHelper.MB_PER_RECIPE));
    private static final Function<BrewingRecipe, SizedFluidIngredient> BREW_INGREDIENTS = Util.memoize(
            brew -> PotionFluidHelper.getPotionFluidIngredientFrom(brew.getInput(), PotionFluidHelper.MB_PER_RECIPE));

    @Override
    public @Nullable GTRecipe createCustomRecipe(InputRoute.Materials inputs) {
        var items = inputs.items();
        if (items.isEmpty()) return null;
        var fluids = inputs.fluids();
        if (fluids.isEmpty()) return null;

        var brewing = getPotionBrewing();
        for (var mix : ((PotionBrewingAccessor) brewing).getPotionMixes()) {
            for (var item : items) {
                if (!mix.ingredient().test(item)) continue;
                var from = MIX_INPUTS.apply(mix);
                for (var fluid : fluids) {
                    if (fluid.resource().test(stack -> testMixFluid(stack, from))) return vanillaPotionRecipe(mix, from);
                }
                break;
            }
        }
        for (var recipe : brewing.getRecipes()) {
            if (!(recipe instanceof BrewingRecipe brew)) continue;
            for (var item : items) {
                if (!brew.isIngredient(item)) continue;
                var from = BREW_INGREDIENTS.apply(brew);
                for (var fluid : fluids) {
                    if (fluid.amount() < from.amount() || !fluid.resource().test(from.ingredient())) continue;
                    var to = PotionFluidHelper.getFluidFromPotionItem(brew.getOutput(),
                            PotionFluidHelper.MB_PER_RECIPE);
                    if (!to.isEmpty()) return forgePotionRecipe(brew, from, to);
                    break;
                }
                break;
            }
        }
        return null;
    }

    private static boolean testMixFluid(FluidStack fluidStack, FluidStack fromFluid) {
        var fromTag = FLUID_TAGS.apply(fromFluid.getFluid());
        return (fluidStack.is(fromFluid.getFluid()) || fluidStack.is(fromTag)) &&
                Objects.equals(fromFluid.getComponents(), fluidStack.getComponents());
    }

    private static @NotNull GTRecipe forgePotionRecipe(BrewingRecipe brew, SizedFluidIngredient fromFluid,
                                                       FluidStack toFluid) {
        PotionContents output = brew.getOutput().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        String name = output.potion().map(holder -> holder.value().name()).orElse("empty");
        return GTRecipeTypes.BREWING_RECIPES.recipeBuilder("potion_forge_" + name)
                .inputItems(brew.getIngredient())
                .inputFluids(fromFluid)
                .outputFluids(toFluid)
                .duration(400)
                .EUt(VHA[MV])
                .build();
    }

    private static @NotNull GTRecipe vanillaPotionRecipe(PotionBrewing.Mix<Potion> mix, FluidStack fromFluid) {
        FluidStack toFluid = PotionFluidHelper.getFluidFromPotion(mix.to(), PotionFluidHelper.MB_PER_RECIPE);
        return GTRecipeTypes.BREWING_RECIPES
                .recipeBuilder("potion_vanilla_" + mix.to().value().name())
                .inputItems(mix.ingredient())
                .inputFluids(fromFluid)
                .outputFluids(toFluid)
                .duration(400)
                .EUt(VHA[MV])
                .build();
    }

    @Override
    public void buildRepresentativeRecipes(Consumer<GTRecipeDefinition> output) {
        int index = 0;
        for (PotionBrewing.Mix<Potion> mix : ((PotionBrewingAccessor) getPotionBrewing()).getPotionMixes()) {
            FluidStack fromFluid = PotionFluidHelper.getFluidFromPotion(mix.from(),
                    PotionFluidHelper.MB_PER_RECIPE);
            FluidStack toFluid = PotionFluidHelper.getFluidFromPotion(mix.to(), PotionFluidHelper.MB_PER_RECIPE);

            var recipe = GTRecipeTypes.BREWING_RECIPES
                    .recipeBuilder("potion_vanilla_" + mix.to().value().name() + "_" + index++)
                    .inputItems(mix.ingredient())
                    .inputFluids(fromFluid)
                    .outputFluids(toFluid)
                    .duration(400)
                    // is this a good voltage?
                    .EUt(VHA[MV])
                    .buildDefinition();
            // for EMI to detect it's a synthetic recipe (not ever in JSON)
            recipe.setId(recipe.getId().withPrefix("/"));
            output.accept(recipe);
        }

        for (IBrewingRecipe brewingRecipe : getPotionBrewing().getRecipes()) {
            if (!(brewingRecipe instanceof BrewingRecipe impl)) {
                continue;
            }

            SizedFluidIngredient fromFluid = PotionFluidHelper.getPotionFluidIngredientFrom(impl.getInput(),
                    PotionFluidHelper.MB_PER_RECIPE);
            FluidStack toFluid = PotionFluidHelper.getFluidFromPotionItem(impl.getOutput(),
                    PotionFluidHelper.MB_PER_RECIPE);
            if (fromFluid.ingredient().fluids().isEmpty() || toFluid.isEmpty()) continue;

            String name = BuiltInRegistries.FLUID.getResourceKey(toFluid.getFluid()).orElseThrow().identifier().getPath();

            Optional<Holder<Potion>> potion = impl.getOutput()
                    .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                    .potion();
            if (potion.isPresent()) {
                name = potion.get().value().name();
            }

            var recipe = GTRecipeTypes.BREWING_RECIPES.recipeBuilder("potion_forge_" + name + "_" + index++)
                    .inputItems(impl.getIngredient())
                    .inputFluids(fromFluid)
                    .outputFluids(toFluid)
                    .duration(400)
                    .EUt(VHA[MV])
                    .buildDefinition();
            // for EMI to detect it's a synthetic recipe (not ever in JSON)
            recipe.setId(recipe.getId().withPrefix("/"));
            output.accept(recipe);
        }
    }

    private static PotionBrewing getPotionBrewing() {
        if (GTPM.isClientThread()) {
            return Minecraft.getInstance().getConnection().potionBrewing();
        } else {
            return GTPM.getMinecraftServer().potionBrewing();
        }
    }
}
