package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import lombok.Getter;
import lombok.experimental.Accessors;

import java.util.*;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AssemblyLineMachine extends WorkableElectricMultiblockMachine {

    @Accessors(fluent = true)
    @Getter
    @SaveField
    protected boolean allowCircuitSlots;

    public AssemblyLineMachine(BlockEntityCreationInfo info, boolean allowCircuitSlots) {
        super(info, new AsslineRecipeLogic());
        this.allowCircuitSlots = allowCircuitSlots;
    }

    public AssemblyLineMachine(BlockEntityCreationInfo info) {
        this(info, false);
    }

    public static Comparator<IMultiPart> partSorter(MultiblockControllerMachine mc) {
        return Comparator.comparing(p -> p.self().getBlockPos(),
                RelativeDirection.RIGHT.getSorter(mc.getFrontFacing(), mc.getUpwardsFacing(), mc.isFlipped()));
    }

    private ActionResult handleInputs(GTRecipe recipe, boolean tick,
                                      Map<RecipeCapability<?>, Object2IntMap<?>> chanceCaches, boolean simulate) {
        var config = GTPMConfigHolder.INSTANCE.machines;
        var items = config.orderedAssemblyLineItems ? getItemInputs(recipe, tick) : List.<SizedIngredient>of();
        var fluids = config.orderedAssemblyLineFluids ? getFluidInputs(recipe, tick) : List.<SizedFluidIngredient>of();
        var itemHandlers = orderedInputHandlers(recipe, items, ItemRecipeCapability.CAP);
        var fluidHandlers = orderedInputHandlers(recipe, fluids, FluidRecipeCapability.CAP);
        if (!canHandleOrderedContents(recipe, items, itemHandlers)) return failOrderedInput(ItemRecipeCapability.CAP);
        if (!canHandleOrderedContents(recipe, fluids, fluidHandlers))
            return failOrderedInput(FluidRecipeCapability.CAP);
        if (simulate) return ActionResult.SUCCESS;

        var result = consumeOrderedContents(recipe, items, ItemRecipeCapability.CAP, itemHandlers);
        if (!result.isSuccess()) return result;
        result = consumeOrderedContents(recipe, fluids, FluidRecipeCapability.CAP, fluidHandlers);
        if (!result.isSuccess()) return result;

        var remaining = tick ? recipe.tickInputs : recipe.inputs;
        if (!items.isEmpty() || !fluids.isEmpty()) {
            remaining = new Reference2ObjectOpenHashMap<RecipeCapability<?>, List<Content>>(remaining);
            if (!items.isEmpty()) remaining.remove(ItemRecipeCapability.CAP);
            if (!fluids.isEmpty()) remaining.remove(FluidRecipeCapability.CAP);
        }
        return RecipeHelper.handleRecipe(this, recipe, IO.IN, remaining, chanceCaches, tick, false);
    }

    private List<SizedIngredient> getItemInputs(GTRecipe recipe, boolean isTick) {
        return (isTick ? recipe.tickInputs : recipe.inputs)
                .getOrDefault(ItemRecipeCapability.CAP, Collections.emptyList())
                .stream()
                .map(content -> ItemRecipeCapability.CAP.of(content.content))
                .toList();
    }

    private List<SizedFluidIngredient> getFluidInputs(GTRecipe recipe, boolean isTick) {
        return (isTick ? recipe.tickInputs : recipe.inputs)
                .getOrDefault(FluidRecipeCapability.CAP, Collections.emptyList())
                .stream()
                .map(content -> FluidRecipeCapability.CAP.of(content.content))
                .toList();
    }

    private List<IRecipeHandler<?>> orderedInputHandlers(GTRecipe recipe, List<?> inputs,
                                                         RecipeCapability<?> capability) {
        if (inputs.isEmpty()) return List.of();
        var route = Objects.requireNonNull(recipe.getInputRoute());
        var available = getCapabilitiesForIO(IO.IN);
        var ordered = new ObjectArrayList<>(getParts());
        ordered.sort(partSorter(this));
        var result = new ObjectArrayList<IRecipeHandler<?>>(inputs.size());
        for (var part : ordered) {
            if (!isOrderedInputPart(part, capability)) continue;
            for (var port : part.getRecipeHandlers()) {
                int index = available.indexOf(port);
                if (index < 0 || !route.includes(port, index)) continue;
                for (var handler : port.getCapability(capability)) {
                    if (handler.shouldSearchContent()) result.add(handler);
                }
            }
        }
        return result;
    }

    private boolean isOrderedInputPart(IMultiPart part, RecipeCapability<?> capability) {
        if (capability.equals(ItemRecipeCapability.CAP)) {
            return part instanceof ItemBusPartMachine;
        }
        if (capability.equals(FluidRecipeCapability.CAP)) {
            return part instanceof FluidHatchPartMachine;
        }
        return false;
    }

    private boolean canHandleOrderedContents(GTRecipe recipe, List<?> inputs, List<IRecipeHandler<?>> handlers) {
        if (handlers.size() < inputs.size()) return false;
        for (int i = 0; i < inputs.size(); i++) {
            if (!handlers.get(i).handleRecipe(IO.IN, recipe, List.of(inputs.get(i)), true).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private ActionResult consumeOrderedContents(GTRecipe recipe, List<?> inputs, RecipeCapability<?> capability,
                                                List<IRecipeHandler<?>> handlers) {
        for (int i = 0; i < inputs.size(); i++) {
            if (!handlers.get(i).handleRecipe(IO.IN, recipe, List.of(inputs.get(i)), false).isEmpty()) {
                GTPM.LOGGER.error("Assembly line {} inputs matched in simulation but failed during consumption.",
                        capability.getName());
                return failOrderedInput(capability);
            }
        }
        return ActionResult.SUCCESS;
    }

    private ActionResult failOrderedInput(RecipeCapability<?> capability) {
        return ActionResult.fail(Component.translatable("gtpm.recipe_logic.insufficient_in")
                .append(": ")
                .append(capability.getName()), capability, IO.IN);
    }

    private static class AsslineRecipeLogic extends RecipeLogic {

        public AsslineRecipeLogic() {
            super();
        }

        @Override
        public AssemblyLineMachine getMachine() {
            return (AssemblyLineMachine) super.getMachine();
        }

        @Override
        protected List<Class<?>> validMachineClasses() {
            return List.of(AssemblyLineMachine.class);
        }

        @Override
        protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            if (io != IO.IN) return super.handleRecipeIO(recipe, io);
            var tick = matchTickRecipe(recipe);
            return tick.isSuccess() ? getMachine().handleInputs(recipe, false, chanceCaches, false) : tick;
        }

        @Override
        protected ActionResult handleTickRecipeIO(GTRecipe recipe, IO io) {
            return io == IO.IN ? getMachine().handleInputs(recipe, true, chanceCaches, false) :
                    super.handleTickRecipeIO(recipe, io);
        }

        @Override
        protected ActionResult matchTickRecipe(GTRecipe recipe) {
            var result = super.matchTickRecipe(recipe);
            if (!result.isSuccess() || !recipe.hasTick()) return result;
            return getMachine().handleInputs(recipe, true, chanceCaches, true);
        }

        @Override
        protected ActionResult matchRecipe(GTRecipe recipe) {
            var result = super.matchRecipe(recipe);
            if (!result.isSuccess()) return result;
            result = getMachine().handleInputs(recipe, false, chanceCaches, true);
            if (!result.isSuccess() || !recipe.hasTick()) return result;
            return getMachine().handleInputs(recipe, true, chanceCaches, true);
        }

        @Override
        public void onRecipeHandlerChanged() {
            super.onRecipeHandlerChanged();
            findAndHandleRecipeFromHandlerChange();
        }
    }
}
