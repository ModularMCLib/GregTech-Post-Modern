package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.MachineFactory;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.recipe.handler.OrderedRecipeInput;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

@NullMarked
public class AssemblyLineMachine extends WorkableElectricMultiblockMachine implements OrderedRecipeInput {

    public static final MachineFactory FACTORY = new MachineFactory(AssemblyLineMachine::new, OverclockingLogic.LOSSY);

    @Override
    public OverclockingLogic getOverclock() {
        return FACTORY.overclock();
    }

    @Accessors(fluent = true)
    @Getter
    @SaveField
    protected boolean allowCircuitSlots;

    public AssemblyLineMachine(BlockEntityCreationInfo info, boolean allowCircuitSlots) {
        super(info, new AssemblyLineLogic());
        this.allowCircuitSlots = allowCircuitSlots;
    }

    public AssemblyLineMachine(BlockEntityCreationInfo info) {
        this(info, false);
    }

    public static Comparator<IMultiPart> partSorter(MultiblockControllerMachine mc) {
        return Comparator.comparing(p -> p.self().getBlockPos(),
                RelativeDirection.RIGHT.getSorter(mc.getFrontFacing(), mc.getUpwardsFacing(), mc.isFlipped()));
    }

    @Override
    public @Nullable List<IRecipeHandler<?>> orderedInputs(InputRoute route, RecipeCapability<?> capability) {
        var config = GTPMConfigHolder.INSTANCE.machines;
        boolean items = capability == ItemRecipeCapability.CAP;
        if (items ? !config.orderedAssemblyLineItems :
                capability != FluidRecipeCapability.CAP || !config.orderedAssemblyLineFluids)
            return null;

        // The registered part sorter already established physical order on formation.
        var available = getCapabilitiesForIO(IO.IN);
        var result = new ObjectArrayList<IRecipeHandler<?>>();
        for (var part : getParts()) {
            if (items ? !(part instanceof ItemBusPartMachine) : !(part instanceof FluidHatchPartMachine)) continue;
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

    private static final class AssemblyLineLogic extends RecipeLogic {

        @Override
        public void onRecipeHandlerChanged() {
            super.onRecipeHandlerChanged();
            findAndHandleRecipeFromHandlerChange();
        }
    }
}
