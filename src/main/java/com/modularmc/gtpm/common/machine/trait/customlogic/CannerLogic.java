package com.modularmc.gtpm.common.machine.trait.customlogic;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.common.data.GTRecipeTypes;

import com.modularmc.gtpm.utils.GTTransferUtils;
import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import org.jspecify.annotations.Nullable;

public enum CannerLogic implements GTRecipeType.ICustomRecipeLogic {

    @TransKey("gtpm.machine.canner.jei_description")
    @EnUS("You can fill and empty any fluid containers with the Fluid Canner (e.g. Buckets or Fluid Cells)")
    @ZhCN("填入或倒空流体容器，例如桶和流体单元")
    INSTANCE;

    @Override
    public @Nullable GTRecipe createCustomRecipe(InputRoute.Materials inputs) {
        for (var stack : inputs.items()) {
            // Recipe discovery must allow the container to change item type without mutating the machine.
            var container = stack.copyWithCount(1);
            var slot = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, container.copy()));
            var handler = ItemAccess.forHandlerIndexStrict(slot, 0).getCapability(Capabilities.Fluid.ITEM);
            if (handler == null) continue;
            for (int tank = 0; tank < handler.size(); tank++) {
                var fluid = handler.getResource(tank);
                if (fluid.isEmpty()) continue;
                try (var transaction = Transaction.openRoot()) {
                    long drained = GTTransferUtils.extract(handler, tank, fluid, handler.getAmountAsLong(tank),
                            transaction);
                    if (drained == 0) continue;
                    return containerRecipe(container, ItemUtil.getStack(slot, 0), fluid, drained, true);
                }
            }
            for (var input : inputs.fluids()) {
                try (var transaction = Transaction.openRoot()) {
                    long filled = GTTransferUtils.insert(handler, input.resource(), input.amount(), transaction);
                    if (filled == 0) continue;
                    return containerRecipe(container, ItemUtil.getStack(slot, 0), input.resource(), filled, false);
                }
            }
        }
        return null;
    }

    private static GTRecipe containerRecipe(ItemStack input, ItemStack output, FluidResource fluid, long amount,
                                            boolean drain) {
        var recipe = GTRecipeTypes.CANNER_RECIPES.recipeBuilder(drain ? "drain_fluid" : "fill_fluid")
                .inputItems(input)
                .duration(Math.clamp(amount / 64, 16, Integer.MAX_VALUE))
                .EUt(4);
        if (!output.isEmpty()) recipe.outputItems(output);
        if (drain) recipe.outputFluids(fluid, amount);
        else recipe.inputFluids(fluid, amount);
        return recipe.build();
    }
}
