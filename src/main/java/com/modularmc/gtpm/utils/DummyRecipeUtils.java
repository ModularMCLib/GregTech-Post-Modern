package com.modularmc.gtpm.utils;

import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.recipe.handler.RecipePorts;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.transfer.item.ItemUtil;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

// Utils for interacting with recipes without using a machine
public class DummyRecipeUtils {

    public static class DummyEnergyContainer implements IRecipeHandler<Long> {

        private final long energyCapacity;
        private long energyStored;
        private final long maxAmps;

        public DummyEnergyContainer(long capacity, long stored, long maxAmps) {
            energyStored = stored;
            energyCapacity = capacity;
            this.maxAmps = maxAmps;
        }

        @Override
        public List<Long> handleRecipeInner(IO io, GTRecipe recipe, List<Long> left, boolean simulate) {
            for (var it = left.listIterator(); it.hasNext();) {
                long totalEU = it.next();
                if (totalEU <= 0) {
                    it.remove();
                    continue;
                }

                long canTransfer = Math.min(totalEU, (io == IO.IN ? energyStored : energyCapacity - energyStored));
                if (!simulate) {
                    // invert the EU value if we're doing inputs (inputting *to the recipe* -> removing from handlers)
                    var energyToAdd = (io == IO.IN ? -canTransfer : canTransfer);
                    energyStored = Math.max(0, (energyCapacity - energyStored < energyToAdd) ? energyCapacity :
                            (energyStored + energyToAdd));
                }

                totalEU -= canTransfer;
                if (totalEU <= 0) {
                    it.remove();
                } else {
                    it.set(totalEU);
                }

            }

            return left;
        }

        @Override
        public @NotNull List<Object> getContents() {
            return Collections.singletonList(energyStored);
        }

        @Override
        public double getTotalContentAmount() {
            return energyStored;
        }

        @Override
        public RecipeCapability<Long> getCapability() {
            return EURecipeCapability.CAP;
        }
    }

    public static class DummyItemHandler implements IRecipeHandler<SizedIngredient> {

        @Getter
        public CustomItemStackHandler storage;
        @Getter
        public IO handlerIO;

        public DummyItemHandler(IO io, int slots) {
            handlerIO = io;
            storage = new CustomItemStackHandler(slots);
        }

        public DummyItemHandler(IO io, NonNullList<ItemStack> stacks) {
            handlerIO = io;
            storage = new CustomItemStackHandler(stacks);
        }

        @Override
        public List<SizedIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedIngredient> left,
                                                       boolean simulate) {
            return NotifiableItemStackHandler.handleRecipe(io, recipe, left, simulate, handlerIO, storage);
        }

        @Override
        public @NotNull List<Object> getContents() {
            var stacks = new ObjectArrayList<Object>(storage.size());
            for (int i = 0; i < storage.size(); ++i) {
                ItemStack stack = ItemUtil.getStack(storage, i);
                if (!stack.isEmpty()) {
                    stacks.add(stack);
                }
            }
            return stacks;
        }

        @Override
        public double getTotalContentAmount() {
            long amount = 0;
            for (int i = 0; i < storage.size(); ++i) {
                ItemStack stack = ItemUtil.getStack(storage, i);
                if (!stack.isEmpty()) {
                    amount += stack.getCount();
                }
            }
            return amount;
        }

        @Override
        public RecipeCapability<SizedIngredient> getCapability() {
            return ItemRecipeCapability.CAP;
        }
    }

    public static class DummyRecipeCapabilityHolder implements IRecipeCapabilityHolder {

        @Getter
        private final RecipePorts recipePorts = new RecipePorts();

        public DummyRecipeCapabilityHolder(RecipeHandlerList... handlers) {
            for (RecipeHandlerList handler : handlers) {
                addHandlerList(handler);
            }
        }
    }
}
