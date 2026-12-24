package com.modularmc.gtpm.integration.ae2.machine.trait;

import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.machine.trait.NotifiableRecipeHandlerTrait;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.handler.BulkRecipeInput;
import com.modularmc.gtpm.api.recipe.handler.PatternInput;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine.InternalSlot;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferProxyPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class InternalSlotRecipeHandler {

    @Getter
    private final ObjectList<RecipeHandlerList> slotHandlers;

    public InternalSlotRecipeHandler(MEPatternBufferPartMachine buffer, InternalSlot[] slots) {
        this.slotHandlers = new ObjectArrayList<>(slots.length);
        for (int i = 0; i < slots.length; i++) {
            var slot = slots[i];
            var item = buffer.attachTrait(new SlotItemRecipeHandler(slot, i));
            var fluid = buffer.attachTrait(new SlotFluidRecipeHandler(slot, i));
            slot.setOnContentsChanged(() -> {
                item.notifyListeners();
                fluid.notifyListeners();
            });
            slotHandlers.add(new SlotPort(buffer, buffer, i, item, fluid));
        }
    }

    /** The proxy contributes only a colored entry point. All resource handlers belong to the real buffer. */
    public ObjectList<RecipeHandlerList> forProxy(MEPatternBufferProxyPartMachine proxy) {
        var ports = new ObjectArrayList<RecipeHandlerList>(slotHandlers.size());
        for (var handler : slotHandlers) {
            var slot = (SlotPort) handler;
            ports.add(new SlotPort(proxy, slot.buffer, slot.index, slot.item, slot.fluid));
        }
        return ports;
    }

    private static final class SlotPort extends RecipeHandlerList implements PatternInput {

        private final MEPatternPartMachine entry;
        private final MEPatternBufferPartMachine buffer;
        private final int index;
        private final SlotItemRecipeHandler item;
        private final SlotFluidRecipeHandler fluid;

        private SlotPort(MEPatternPartMachine entry, MEPatternBufferPartMachine buffer, int index,
                         SlotItemRecipeHandler item, SlotFluidRecipeHandler fluid) {
            super(IO.IN);
            this.entry = entry;
            this.buffer = buffer;
            this.index = index;
            this.item = item;
            this.fluid = fluid;
            addHandlers(item, fluid, buffer.getSlotItems()[index], buffer.getSlotFluids()[index],
                    buffer.getSlotCircuits()[index], buffer.getCircuitInventory(), buffer.getShareInventory(),
                    buffer.getShareTank());
        }

        @Override
        public int getColor() {
            return entry.getPaintingColor();
        }

        @Override
        public BlockPos entry() {
            return entry.getBlockPos();
        }

        @Override
        public BlockPos source() {
            return buffer.getBlockPos();
        }

        @Override
        public int slot() {
            return index;
        }

        @Override
        public long revision() {
            return buffer.getPatternRevision(index);
        }

        @Override
        public boolean available() {
            return !entry.isRemoved() && !buffer.isRemoved() &&
                    (entry == buffer || ((MEPatternBufferProxyPartMachine) entry).isLinkedTo(buffer));
        }

        @Override
        public boolean enabled() {
            return item.slot.enabled();
        }

        @Override
        public @Nullable GTRecipeType recipeType() {
            return buffer.slotMode(index, entry);
        }

        @Override
        public @Nullable ResourceLocation lockedRecipe() {
            return buffer.routeRecipe(index, entry);
        }

        @Override
        public boolean occupied() {
            return !item.slot.isItemEmpty() || !fluid.slot.isFluidEmpty();
        }

        @Override
        public boolean hasSharedInputs() {
            return !buffer.getShareInventory().isEmpty() || !buffer.getShareTank().isEmpty() ||
                    !buffer.getCircuitInventory().isEmpty();
        }
    }

    @Getter
    private static class SlotItemRecipeHandler extends NotifiableRecipeHandlerTrait<SizedIngredient>
                                               implements BulkRecipeInput {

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
        public List<Content> extractBulk(List<Content> demands, boolean simulate) {
            return slot.extractItems(demands, simulate);
        }

        @Override
        public List<Object> getContents() {
            return slot.itemContents();
        }

        @Override
        public double getTotalContentAmount() {
            return slot.itemAmount();
        }
    }

    @Getter
    private static class SlotFluidRecipeHandler extends NotifiableRecipeHandlerTrait<SizedFluidIngredient>
                                                implements BulkRecipeInput {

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
        public List<Content> extractBulk(List<Content> demands, boolean simulate) {
            return slot.extractFluids(demands, simulate);
        }

        @Override
        public List<Object> getContents() {
            return slot.fluidContents();
        }

        @Override
        public double getTotalContentAmount() {
            return slot.fluidAmount();
        }
    }
}
