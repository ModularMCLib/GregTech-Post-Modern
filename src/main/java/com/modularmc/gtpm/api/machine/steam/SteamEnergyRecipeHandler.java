package com.modularmc.gtpm.api.machine.steam;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.common.data.GTMaterials;

import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class SteamEnergyRecipeHandler implements IRecipeHandler<Long> {

    private final NotifiableFluidTank steamTank;
    private final double conversionRate; // mB steam per EU

    public SteamEnergyRecipeHandler(NotifiableFluidTank steamTank, double conversionRate) {
        this.steamTank = steamTank;
        this.conversionRate = conversionRate;
    }

    @Override
    public List<Long> handleRecipeInner(IO io, GTRecipe recipe, List<Long> left, boolean simulate) {
        for (var it = left.listIterator(); it.hasNext();) {
            long totalEU = it.next();
            if (totalEU <= 0) {
                it.remove();
                continue;
            }

            long amount = (long) Math.ceil(totalEU * conversionRate);
            var ingredient = io == IO.IN ?
                    FluidIngredient.of(BuiltInRegistries.FLUID.getOrThrow(GTMaterials.Steam.getFluidTag())) :
                    FluidIngredient.of(GTMaterials.Steam.getFluid());
            var steam = new Content(new SizedFluidIngredient(ingredient, 1), 1, 1, 0).withAmount(amount);
            var remaining = io == IO.IN ? steamTank.extractBulk(List.of(steam), simulate) :
                    steamTank.insertBulk(List.of(steam), simulate);
            if (remaining.isEmpty()) {
                it.remove();
            } else {
                it.set((long) (remaining.getFirst().amount() / conversionRate));
            }
        }
        return left;
    }

    @Override
    public @NotNull List<Object> getContents() {
        List<FluidStack> tankContents = new ArrayList<>();
        for (int i = 0; i < steamTank.size(); ++i) {
            FluidStack stack = FluidUtil.getStack(steamTank, i);
            if (!stack.isEmpty()) {
                tankContents.add(stack);
            }
        }
        long sum = tankContents.stream().mapToLong(FluidStack::getAmount).sum();
        long realSum = (long) Math.ceil(sum * conversionRate);
        return List.of(realSum);
    }

    @Override
    public double getTotalContentAmount() {
        return Math.ceil(steamTank.getTotalContentAmount() * conversionRate);
    }

    @Override
    public RecipeCapability<Long> getCapability() {
        return EURecipeCapability.CAP;
    }

    public long getCapacity() {
        return steamTank.getCapacityAsLong(0, FluidResource.EMPTY);
    }

    public long getStored() {
        return steamTank.getAmountAsLong(0);
    }
}
