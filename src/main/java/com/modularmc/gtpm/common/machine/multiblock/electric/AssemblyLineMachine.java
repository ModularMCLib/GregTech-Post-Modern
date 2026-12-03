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
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerGroup;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerGroupColor;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerGroupDistinctness;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.sync_system.ClassSyncData;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import javax.annotation.ParametersAreNonnullByDefault;

import static com.modularmc.gtpm.api.recipe.RecipeHelper.addToRecipeHandlerMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AssemblyLineMachine extends WorkableElectricMultiblockMachine {

    // Use negative longs for the two noncolor groups, leaving every int color representable.
    private static final Codec<RecipeHandlerGroup> RECIPE_GROUP_CODEC = Codec.LONG.xmap(id -> {
        if (id == -1) return RecipeHandlerGroupDistinctness.BUS_DISTINCT;
        if (id == -2) return RecipeHandlerGroupDistinctness.BYPASS_DISTINCT;
        return new RecipeHandlerGroupColor(id.intValue());
    }, group -> {
        if (group == RecipeHandlerGroupDistinctness.BUS_DISTINCT) return -1L;
        if (group == RecipeHandlerGroupDistinctness.BYPASS_DISTINCT) return -2L;
        return Integer.toUnsignedLong(((RecipeHandlerGroupColor) group).color());
    });

    static {
        ClassSyncData.getClassData(AssemblyLineMachine.class)
                .setCustomCodecForField("activeRecipeGroup", RECIPE_GROUP_CODEC);
    }

    @Accessors(fluent = true)
    @Getter
    @SaveField
    protected boolean allowCircuitSlots;
    private @Nullable RecipeHandlerGroup matchedRecipeGroup;
    @SaveField
    private @Nullable RecipeHandlerGroup activeRecipeGroup;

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

    private ActionResult checkItemInputs(GTRecipe recipe, boolean isTick) {
        var itemInputs = getItemInputs(recipe, isTick);
        if (itemInputs.isEmpty()) return ActionResult.SUCCESS;
        return checkOrderedContents(recipe, itemInputs, ItemRecipeCapability.CAP);
    }

    private ActionResult checkFluidInputs(GTRecipe recipe, boolean isTick) {
        var fluidInputs = getFluidInputs(recipe, isTick);
        if (fluidInputs.isEmpty()) return ActionResult.SUCCESS;
        return checkOrderedContents(recipe, fluidInputs, FluidRecipeCapability.CAP);
    }

    private ActionResult consumeAll(GTRecipe recipe, boolean isTick,
                                    Map<RecipeCapability<?>, Object2IntMap<?>> chanceCaches,
                                    RecipeHandlerGroup group) {
        var config = GTPMConfigHolder.INSTANCE.machines;
        var items = config.orderedAssemblyLineItems ? getItemInputs(recipe, isTick) : List.<SizedIngredient>of();
        var fluids = config.orderedAssemblyLineFluids ? getFluidInputs(recipe, isTick) :
                List.<SizedFluidIngredient>of();
        var itemHandlers = items.isEmpty() ? OrderedHandlers.EMPTY :
                findOrderedHandlers(recipe, items, ItemRecipeCapability.CAP, group);
        if (!items.isEmpty() && !itemHandlers.found()) return failOrderedInput(ItemRecipeCapability.CAP);
        var fluidHandlers = fluids.isEmpty() ? OrderedHandlers.EMPTY :
                findOrderedHandlers(recipe, fluids, FluidRecipeCapability.CAP, group);
        if (!fluids.isEmpty() && !fluidHandlers.found()) return failOrderedInput(FluidRecipeCapability.CAP);

        GTRecipe copyWithItems = recipe.copy();
        copyWithItems.inputs.clear();
        copyWithItems.tickInputs.clear();

        GTRecipe copyWithFluids = recipe.copy();
        copyWithFluids.inputs.clear();
        copyWithFluids.tickInputs.clear();

        GTRecipe copyWithoutItemsFluids = recipe.copy();
        copyWithoutItemsFluids.inputs.clear();
        copyWithoutItemsFluids.tickInputs.clear();

        for (var entry : recipe.inputs.entrySet()) {
            if (entry.getKey().equals(FluidRecipeCapability.CAP)) {
                copyWithFluids.inputs.put(entry.getKey(), entry.getValue());
            } else if (entry.getKey().equals(ItemRecipeCapability.CAP)) {
                copyWithItems.inputs.put(entry.getKey(), entry.getValue());
            } else {
                copyWithoutItemsFluids.inputs.put(entry.getKey(), entry.getValue());
            }
        }
        for (var entry : recipe.tickInputs.entrySet()) {
            if (entry.getKey().equals(FluidRecipeCapability.CAP)) {
                copyWithFluids.tickInputs.put(entry.getKey(), entry.getValue());
            } else if (entry.getKey().equals(ItemRecipeCapability.CAP)) {
                copyWithItems.tickInputs.put(entry.getKey(), entry.getValue());
            } else {
                copyWithoutItemsFluids.tickInputs.put(entry.getKey(), entry.getValue());
            }
        }
        ActionResult result;
        if (config.orderedAssemblyLineItems) {
            result = consumeOrderedContents(copyWithItems, items, ItemRecipeCapability.CAP, itemHandlers);
        } else {
            result = isTick ?
                    RecipeHelper.handleTickRecipeIO(this, copyWithItems, IO.IN, chanceCaches, group) :
                    RecipeHelper.handleRecipeIO(this, copyWithItems, IO.IN, chanceCaches, group);
        }
        if (!result.isSuccess()) return result;

        if (config.orderedAssemblyLineFluids) {
            result = consumeOrderedContents(copyWithFluids, fluids, FluidRecipeCapability.CAP, fluidHandlers);
        } else {
            result = isTick ?
                    RecipeHelper.handleTickRecipeIO(this, copyWithFluids, IO.IN, chanceCaches, group) :
                    RecipeHelper.handleRecipeIO(this, copyWithFluids, IO.IN, chanceCaches, group);
        }
        if (!result.isSuccess()) return result;

        return isTick ?
                RecipeHelper.handleTickRecipeIO(this, copyWithoutItemsFluids, IO.IN, chanceCaches, group) :
                RecipeHelper.handleRecipeIO(this, copyWithoutItemsFluids, IO.IN, chanceCaches, group);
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

    private Map<RecipeHandlerGroup, List<RecipeHandlerList>> getOrderedHandlerGroups(RecipeCapability<?> capability) {
        Set<RecipeHandlerList> available = Collections.newSetFromMap(new IdentityHashMap<>());
        available.addAll(getCapabilitiesForIO(IO.IN));

        Set<RecipeHandlerList> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Map<RecipeHandlerGroup, List<RecipeHandlerList>> handlerGroups = new LinkedHashMap<>();
        List<IMultiPart> orderedParts = new ArrayList<>(getParts());
        orderedParts.sort(partSorter(this));
        for (IMultiPart part : orderedParts) {
            if (!isOrderedInputPart(part, capability)) continue;
            for (RecipeHandlerList handlerList : part.getRecipeHandlers()) {
                addOrderedHandlerGroup(capability, available, seen, handlerGroups, handlerList);
            }
        }
        return handlerGroups;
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

    private void addOrderedHandlerGroup(RecipeCapability<?> capability, Set<RecipeHandlerList> available,
                                        Set<RecipeHandlerList> seen,
                                        Map<RecipeHandlerGroup, List<RecipeHandlerList>> handlerGroups,
                                        RecipeHandlerList handlerList) {
        if (!available.contains(handlerList) || !seen.add(handlerList)) return;
        if (!handlerList.hasCapability(capability)) return;
        addToRecipeHandlerMap(handlerList.getGroup(), handlerList, handlerGroups);
    }

    private OrderedHandlers findOrderedHandlers(GTRecipe recipe, List<?> inputs, RecipeCapability<?> capability,
                                                @Nullable RecipeHandlerGroup selectedGroup) {
        Map<RecipeHandlerGroup, List<RecipeHandlerList>> handlerGroups = getOrderedHandlerGroups(capability);
        if (selectedGroup != null) {
            List<IRecipeHandler<?>> handlers = getOrderedHandlers(handlerGroups, selectedGroup, capability);
            return canHandleOrderedContents(recipe, inputs, handlers) ?
                    new OrderedHandlers(handlers, selectedGroup) : OrderedHandlers.EMPTY;
        }
        for (RecipeHandlerGroup group : getOrderedCandidateGroups(recipe, handlerGroups)) {
            List<IRecipeHandler<?>> handlers = getOrderedHandlers(handlerGroups, group, capability);
            if (canHandleOrderedContents(recipe, inputs, handlers)) return new OrderedHandlers(handlers, group);
        }
        return OrderedHandlers.EMPTY;
    }

    private List<RecipeHandlerGroup> getOrderedCandidateGroups(GTRecipe recipe,
                                                               Map<RecipeHandlerGroup, List<RecipeHandlerList>> groups) {
        List<RecipeHandlerGroup> candidates = new ArrayList<>();
        if (recipe.groupColor != -1) {
            addCandidate(candidates, groups, new RecipeHandlerGroupColor(recipe.groupColor));
            addCandidate(candidates, groups, RecipeHandlerGroupColor.UNDYED);
            addCandidate(candidates, groups, RecipeHandlerGroupDistinctness.BYPASS_DISTINCT);
            return candidates;
        }

        addCandidate(candidates, groups, RecipeHandlerGroupDistinctness.BUS_DISTINCT);
        for (RecipeHandlerGroup group : groups.keySet()) {
            if (group == RecipeHandlerGroupDistinctness.BUS_DISTINCT ||
                    group == RecipeHandlerGroupDistinctness.BYPASS_DISTINCT) {
                continue;
            }
            addCandidate(candidates, groups, group);
        }
        addCandidate(candidates, groups, RecipeHandlerGroupDistinctness.BYPASS_DISTINCT);
        return candidates;
    }

    private void addCandidate(List<RecipeHandlerGroup> candidates,
                              Map<RecipeHandlerGroup, List<RecipeHandlerList>> groups,
                              RecipeHandlerGroup group) {
        if (groups.containsKey(group) && !candidates.contains(group)) {
            candidates.add(group);
        }
    }

    private List<IRecipeHandler<?>> getOrderedHandlers(Map<RecipeHandlerGroup, List<RecipeHandlerList>> groups,
                                                       RecipeHandlerGroup group,
                                                       RecipeCapability<?> capability) {
        List<IRecipeHandler<?>> handlers = new ArrayList<>();
        addOrderedHandlers(handlers, groups.getOrDefault(group, Collections.emptyList()), capability);
        if (group != RecipeHandlerGroupDistinctness.BYPASS_DISTINCT) {
            addOrderedHandlers(handlers,
                    groups.getOrDefault(RecipeHandlerGroupDistinctness.BYPASS_DISTINCT, Collections.emptyList()),
                    capability);
        }
        return handlers;
    }

    private void addOrderedHandlers(List<IRecipeHandler<?>> handlers, List<RecipeHandlerList> handlerLists,
                                    RecipeCapability<?> capability) {
        for (RecipeHandlerList handlerList : handlerLists) {
            for (IRecipeHandler<?> handler : handlerList.getCapability(capability)) {
                if (handler.shouldSearchContent()) {
                    handlers.add(handler);
                }
            }
        }
    }

    private void updateRecipeGroupColor(GTRecipe recipe, RecipeHandlerGroup group) {
        if (group instanceof RecipeHandlerGroupColor coloredGroup && coloredGroup.color() != -1) {
            recipe.groupColor = coloredGroup.color();
        }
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

    private ActionResult checkOrderedContents(GTRecipe recipe, List<?> inputs, RecipeCapability<?> capability) {
        var ordered = findOrderedHandlers(recipe, inputs, capability, matchedRecipeGroup);
        if (!ordered.found()) return failOrderedInput(capability);
        matchedRecipeGroup = ordered.group();
        updateRecipeGroupColor(recipe, matchedRecipeGroup);
        return ActionResult.SUCCESS;
    }

    private ActionResult consumeOrderedContents(GTRecipe recipe, List<?> inputs, RecipeCapability<?> capability,
                                                OrderedHandlers orderedHandlers) {
        List<IRecipeHandler<?>> handlers = orderedHandlers.handlers();
        for (int i = 0; i < inputs.size(); i++) {
            if (!handlers.get(i).handleRecipe(IO.IN, recipe, List.of(inputs.get(i)), false).isEmpty()) {
                GTPM.LOGGER.error(
                        "Assembly line {} inputs matched in simulation but failed during consumption.",
                        capability.getName());
                return failOrderedInput(capability);
            }
        }
        return ActionResult.SUCCESS;
    }

    private record OrderedHandlers(List<IRecipeHandler<?>> handlers, RecipeHandlerGroup group) {

        private static final OrderedHandlers EMPTY = new OrderedHandlers(Collections.emptyList(),
                RecipeHandlerGroupColor.UNDYED);

        private boolean found() {
            return this != EMPTY;
        }
    }

    private ActionResult failOrderedInput(RecipeCapability<?> capability) {
        return ActionResult.fail(Component.translatable("gtpm.recipe_logic.insufficient_in")
                .append(": ")
                .append(capability.getName()), capability, IO.IN);
    }

    private @Nullable RecipeHandlerGroup getActiveRecipeGroup(GTRecipe recipe) {
        var inputs = getCapabilitiesForIO(IO.IN);
        if (activeRecipeGroup == null) {
            activeRecipeGroup = recoverLegacyRecipeGroup(recipe, inputs);
        }
        if (activeRecipeGroup == null) return null;
        for (var input : inputs) {
            if (activeRecipeGroup.equals(inputGroup(input))) return activeRecipeGroup;
        }
        return null;
    }

    private @Nullable RecipeHandlerGroup recoverLegacyRecipeGroup(GTRecipe recipe, List<RecipeHandlerList> inputs) {
        // The old recipe codec only saved a dye, so never rematch or repay the consumed startup inputs.
        if (recipe.groupColor != -1) return new RecipeHandlerGroupColor(recipe.groupColor);

        // With no saved dye, use the only compatible live undyed/distinct group. If startup could
        // have used multiple groups, wait instead of choosing one based on current inventory.
        RecipeHandlerGroup candidate = null;
        boolean ambiguous = false;
        Set<RecipeHandlerGroup> checked = new HashSet<>();
        for (var input : inputs) {
            var group = inputGroup(input);
            if (group instanceof RecipeHandlerGroupColor color && color.color() != -1) continue;
            if (!checked.add(group) || !supportsInputs(recipe.inputs, inputs, group) ||
                    !supportsInputs(recipe.tickInputs, inputs, group)) continue;
            // A bypass-only match needs no resource from any other group.
            if (group == RecipeHandlerGroupDistinctness.BYPASS_DISTINCT) return group;
            if (candidate != null) ambiguous = true;
            candidate = group;
        }
        return ambiguous ? null : candidate;
    }

    private boolean supportsInputs(Map<RecipeCapability<?>, List<Content>> contents, List<RecipeHandlerList> inputs,
                                  RecipeHandlerGroup group) {
        for (var entry : contents.entrySet()) {
            if (entry.getValue().isEmpty() || !entry.getKey().doMatchInRecipe()) continue;
            boolean found = false;
            for (var input : inputs) {
                var inputGroup = inputGroup(input);
                if ((group.equals(inputGroup) || inputGroup == RecipeHandlerGroupDistinctness.BYPASS_DISTINCT) &&
                        input.hasCapability(entry.getKey())) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    private static RecipeHandlerGroup inputGroup(RecipeHandlerList input) {
        return input.doesCapabilityBypassDistinct() ? RecipeHandlerGroupDistinctness.BYPASS_DISTINCT : input.getGroup();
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
            if (io == IO.IN) {
                var machine = getMachine();
                var group = machine.matchedRecipeGroup;
                if (group == null) return ActionResult.FAIL_NO_CAPABILITIES;
                var result = machine.consumeAll(recipe, false, this.getChanceCaches(), group);
                if (result.isSuccess()) machine.activeRecipeGroup = group;
                return result;
            }
            return RecipeHelper.handleRecipeIO(getMachine(), recipe, io, this.chanceCaches);
        }

        @Override
        protected ActionResult handleTickRecipeIO(GTRecipe recipe, IO io) {
            if (io == IO.IN) {
                var machine = getMachine();
                var group = machine.activeRecipeGroup;
                if (group == null) return ActionResult.FAIL_NO_CAPABILITIES;
                return machine.consumeAll(recipe, true, this.getChanceCaches(), group);
            }
            return RecipeHelper.handleTickRecipeIO(getMachine(), recipe, io, this.chanceCaches);
        }

        @Override
        protected ActionResult matchRecipe(GTRecipe recipe) {
            var machine = getMachine();
            machine.matchedRecipeGroup = null;
            var normalMatch = RecipeHelper.matchContentsWithGroup(machine, recipe, null);
            if (!normalMatch.result().isSuccess()) return normalMatch.result();
            RecipeHandlerGroup normalGroup = normalMatch.selectedGroup();

            var config = GTPMConfigHolder.INSTANCE.machines;
            if (config.orderedAssemblyLineItems) {
                ActionResult itemMatch = getMachine().checkItemInputs(recipe, false);
                if (!itemMatch.isSuccess()) return itemMatch;
                itemMatch = getMachine().checkItemInputs(recipe, true);
                if (!itemMatch.isSuccess()) return itemMatch;
            }
            if (config.orderedAssemblyLineFluids) {
                ActionResult fluidMatch = getMachine().checkFluidInputs(recipe, false);
                if (!fluidMatch.isSuccess()) return fluidMatch;
                fluidMatch = getMachine().checkFluidInputs(recipe, true);
                if (!fluidMatch.isSuccess()) return fluidMatch;
            }

            if (machine.matchedRecipeGroup == null) {
                machine.matchedRecipeGroup = normalGroup;
            } else if (!machine.matchedRecipeGroup.equals(normalGroup)) {
                return RecipeHelper.matchContentsWithGroup(machine, recipe, machine.matchedRecipeGroup).result();
            }
            return ActionResult.SUCCESS;
        }

        @Override
        protected ActionResult matchTickRecipe(GTRecipe recipe) {
            var machine = getMachine();
            var group = machine.getActiveRecipeGroup(recipe);
            if (group == null) return ActionResult.FAIL_NO_CAPABILITIES;

            var result = RecipeHelper.handleRecipeWithGroup(machine, recipe, IO.IN, recipe.tickInputs,
                    Collections.emptyMap(), true, true, group).result();
            if (!result.isSuccess()) return result;

            return RecipeHelper.matchTickRecipeOutputs(machine, recipe);
        }

        @Override
        public void onRecipeHandlerChanged() {
            super.onRecipeHandlerChanged();
            findAndHandleRecipeFromHandlerChange();
        }

        @Override
        public void resetRecipeLogic() {
            super.resetRecipeLogic();
            getMachine().matchedRecipeGroup = null;
            getMachine().activeRecipeGroup = null;
        }

        @Override
        public void onRecipeFinish() {
            super.onRecipeFinish();
            if (isIdle() || (isSuspend() && getMaxProgress() == 0)) {
                getMachine().activeRecipeGroup = null;
            }
        }
    }
}
