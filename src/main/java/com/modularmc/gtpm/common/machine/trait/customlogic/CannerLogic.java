package com.modularmc.gtpm.common.machine.trait.customlogic;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.common.data.GTRecipeTypes;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import org.jspecify.annotations.Nullable;

public enum CannerLogic implements GTRecipeType.ICustomRecipeLogic {

    @Trans(key = "gtpm.machine.canner.jei_description",
           source = "You can fill and empty any fluid containers with the Fluid Canner (e.g. Buckets or Fluid Cells)",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "填入或倒空流体容器，例如桶和流体单元"))
    INSTANCE;

    @Override
    public @Nullable GTRecipe createCustomRecipe(InputRoute.Materials inputs) {
        for (var stack : inputs.items()) {
            // The container capability mutates its owner. Touch only one detached container during discovery.
            var handler = FluidUtil.getFluidHandler(stack.copyWithCount(1)).orElse(null);
            if (handler == null) continue;
            var drained = handler.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                return GTRecipeTypes.CANNER_RECIPES.recipeBuilder("drain_fluid")
                        .inputItems(stack.copyWithCount(1))
                        .outputItems(handler.getContainer())
                        .outputFluids(drained)
                        .duration(Math.max(16, drained.getAmount() / 64))
                        .EUt(4)
                        .build();
            }
            for (var fluid : inputs.fluids()) {
                int filled = handler.fill(fluid, FluidAction.EXECUTE);
                if (filled == 0) continue;
                return GTRecipeTypes.CANNER_RECIPES.recipeBuilder("fill_fluid")
                        .inputItems(stack.copyWithCount(1))
                        .inputFluids(fluid.copyWithAmount(filled))
                        .outputItems(handler.getContainer())
                        .duration(Math.max(16, filled / 64))
                        .EUt(4)
                        .build();
            }
        }
        return null;
    }
}
