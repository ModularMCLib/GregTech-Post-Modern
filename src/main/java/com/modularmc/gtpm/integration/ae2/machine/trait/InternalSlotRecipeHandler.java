package com.modularmc.gtpm.integration.ae2.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.machine.trait.NotifiableRecipeHandlerTrait;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerGroupDistinctness;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine.InternalSlot;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;

import java.util.List;

public final class InternalSlotRecipeHandler {

    @Getter
    private final List<RecipeHandlerList> slotHandlers;

    public InternalSlotRecipeHandler(MEPatternBufferPartMachine buffer, InternalSlot[] slots) {
        this.slotHandlers = new ObjectArrayList<>(slots.length);
        for (int i = 0; i < slots.length; i++) {
            var rhl = new SlotRHL(buffer, slots[i], i);
            slotHandlers.add(rhl);
        }
    }

    @Getter
    protected static class SlotRHL extends RecipeHandlerList {

        private final SlotItemRecipeHandler itemRecipeHandler;
        private final SlotFluidRecipeHandler fluidRecipeHandler;

        public SlotRHL(MEPatternBufferPartMachine buffer, InternalSlot slot, int idx) {
            super(IO.IN);
            itemRecipeHandler = buffer.attachTrait(new SlotItemRecipeHandler(slot, idx));
            fluidRecipeHandler = buffer.attachTrait(new SlotFluidRecipeHandler(slot, idx));
            slot.setOnContentsChanged(() -> {
                itemRecipeHandler.notifyListeners();
                fluidRecipeHandler.notifyListeners();
            });
            addHandlers(itemRecipeHandler, fluidRecipeHandler, buffer.getCircuitInventory(),
                    buffer.getShareInventory(), buffer.getShareTank());
            this.setGroup(RecipeHandlerGroupDistinctness.BUS_DISTINCT);
        }

        @Override
        public boolean isDistinct() {
            return true;
        }

        @Override
        public void setDistinct(boolean ignored, boolean notify) {}
    }

    @Getter
    private static class SlotItemRecipeHandler extends NotifiableRecipeHandlerTrait<SizedIngredient> {

        public static final MachineTraitType<SlotItemRecipeHandler> TYPE = new MachineTraitType<>(
                SlotItemRecipeHandler.class);

        @Override
        public MachineTraitType<SlotItemRecipeHandler> getTraitType() {
            return TYPE;
        }

        private final InternalSlot slot;
        private final int priority;

        private final int size = 81;
        private final RecipeCapability<SizedIngredient> capability = ItemRecipeCapability.CAP;
        private final IO handlerIO = IO.IN;
        private final boolean isDistinct = true;

        private SlotItemRecipeHandler(InternalSlot slot, int index) {
            this.slot = slot;
            this.priority = IFilteredHandler.HIGH + index + 1;
        }

        @Override
        public List<SizedIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedIngredient> left,
                                                       boolean simulate) {
            if (io != IO.IN || slot.isItemEmpty()) return left;
            return slot.handleItemInternal(left, simulate);
        }

        @Override
        public List<Object> getContents() {
            return new ObjectArrayList<>(slot.getItems());
        }

        @Override
        public double getTotalContentAmount() {
            return slot.getItems().stream().mapToLong(ItemStack::getCount).sum();
        }
    }

    @Getter
    private static class SlotFluidRecipeHandler extends NotifiableRecipeHandlerTrait<SizedFluidIngredient> {

        public static final MachineTraitType<SlotFluidRecipeHandler> TYPE = new MachineTraitType<>(
                SlotFluidRecipeHandler.class);

        @Override
        public MachineTraitType<SlotFluidRecipeHandler> getTraitType() {
            return TYPE;
        }

        private final InternalSlot slot;
        private final int priority;

        private final int size = 81;
        private final RecipeCapability<SizedFluidIngredient> capability = FluidRecipeCapability.CAP;
        private final IO handlerIO = IO.IN;
        private final boolean isDistinct = true;

        private SlotFluidRecipeHandler(InternalSlot slot, int index) {
            this.slot = slot;
            this.priority = IFilteredHandler.HIGH + index + 1;
        }

        @Override
        public List<SizedFluidIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedFluidIngredient> left,
                                                            boolean simulate) {
            if (io != IO.IN || slot.isFluidEmpty()) return left;
            return slot.handleFluidInternal(left, simulate);
        }

        @Override
        public List<Object> getContents() {
            return new ObjectArrayList<>(slot.getFluids());
        }

        @Override
        public double getTotalContentAmount() {
            return slot.getFluids().stream().mapToLong(FluidStack::getAmount).sum();
        }
    }
}
