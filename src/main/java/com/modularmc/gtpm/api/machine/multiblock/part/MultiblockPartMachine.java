package com.modularmc.gtpm.api.machine.multiblock.part;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeModePart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.machine.trait.IRecipeHandlerTrait;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.sync_system.annotations.ClientFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.client.model.machine.MachineRenderState;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import it.unimi.dsi.fastutil.objects.*;
import org.jetbrains.annotations.MustBeInvokedByOverriders;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.*;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class MultiblockPartMachine extends MetaMachine implements IMultiPart {

    @SyncToClient
    @RerenderOnChanged
    private final Object2ObjectArrayMap<BlockPos, ObjectArraySet<String>> controllerStructures = new Object2ObjectArrayMap<>(
            1);
    protected final SortedSet<MultiblockControllerMachine> controllers = new ReferenceLinkedOpenHashSet<>(1);
    private final SortedSet<MultiblockControllerMachine> attachedControllers = Collections
            .unmodifiableSortedSet(controllers);

    private @Nullable RecipeHandlerList handlerList;

    public MultiblockPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    //////////////////////////////////////
    // ***** Initialization ******//
    //////////////////////////////////////

    @Override
    public boolean hasController(BlockPos controllerPos, String structureName) {
        Set<String> structures = controllerStructures.get(controllerPos);
        return structures != null && structures.contains(structureName);
    }

    @Override
    public boolean isFormed() {
        return !controllerStructures.isEmpty();
    }

    // Not sure if necessary, but added to match the Controller class
    @ClientFieldChangeListener(fieldName = "controllerStructures")
    public void onControllersUpdated() {
        controllers.clear();
        for (BlockPos blockPos : controllerStructures.keySet()) {
            if (MetaMachine.getMachine(getLevel(), blockPos) instanceof MultiblockControllerMachine controller) {
                controllers.add(controller);
            }
        }
    }

    @Override
    @UnmodifiableView
    public SortedSet<MultiblockControllerMachine> getControllers() {
        // Necessary to rebuild the set of controllers on client-side
        if (controllers.size() != controllerStructures.size()) {
            onControllersUpdated();
        }
        return attachedControllers;
    }

    public List<RecipeHandlerList> getRecipeHandlers() {
        return List.of(getHandlerList());
    }

    protected RecipeHandlerList getHandlerList() {
        if (handlerList == null) {
            var handlers = new ObjectArrayList<IRecipeHandler<?>>();
            IO handlerIO = null;
            for (var trait : getAllTraits()) {
                if (trait instanceof IRecipeHandlerTrait<?> rht) {
                    if (handlerIO == null) handlerIO = rht.getHandlerIO();
                    handlers.add(rht);
                }
            }

            if (handlers.isEmpty()) {
                handlerList = RecipeHandlerList.NO_DATA;
            } else {
                handlerList = this instanceof RecipeModePart part && handlerIO != IO.OUT ?
                        part.createModeInput(handlerIO, handlers) : RecipeHandlerList.of(handlerIO, handlers);
                handlerList.setColor(getPaintingColor());
                handlerList.setPosition(getBlockPos());
            }
        }
        return handlerList;
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (getLevel() instanceof ServerLevel serverLevel) {
            // Need to copy if > 1 so that we can call removedFromController safely without CME
            Collection<MultiblockControllerMachine> toIter = controllers.size() > 1 ?
                    new ObjectArrayList<>(controllers) :
                    controllers;
            for (MultiblockControllerMachine controller : toIter) {
                if (serverLevel.isLoaded(controller.self().getBlockPos())) {
                    Set<String> structureNames = controllerStructures.get(controller.self().getBlockPos());
                    if (structureNames != null) {
                        for (String structureName : new ObjectArrayList<>(structureNames)) {
                            removedFromController(controller, structureName);
                        }
                    }
                    controller.onPartUnload();
                }
            }
        }
        controllerStructures.clear();
        controllers.clear();
    }

    //////////////////////////////////////
    // *** Multiblock LifeCycle ***//
    //////////////////////////////////////

    @MustBeInvokedByOverriders
    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        BlockPos controllerPos = controller.self().getBlockPos();
        Set<String> structures = controllerStructures.get(controllerPos);
        if (structures != null) {
            structures.remove(structureName);
            if (structures.isEmpty()) {
                controllerStructures.remove(controllerPos);
                controllers.remove(controller);
            }
        }

        if (!isFormed()) {
            MachineRenderState renderState = getRenderState();
            if (renderState.hasProperty(GTMachineModelProperties.IS_FORMED)) {
                setRenderState(renderState.setValue(GTMachineModelProperties.IS_FORMED, false));
            }
        }
        syncDataHolder.markClientSyncFieldDirty("controllerStructures");
    }

    @MustBeInvokedByOverriders
    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        controllerStructures.computeIfAbsent(controller.self().getBlockPos().immutable(), $ -> new ObjectArraySet<>(1))
                .add(structureName);
        controllers.add(controller);
        if (!isRemote() && this instanceof RecipeModePart part) part.validateRecipeMode();

        syncDataHolder.markClientSyncFieldDirty("controllerStructures");
        MachineRenderState renderState = getRenderState();
        if (renderState.hasProperty(GTMachineModelProperties.IS_FORMED)) {
            setRenderState(renderState.setValue(GTMachineModelProperties.IS_FORMED, true));
        }
    }

    @Override
    @Nullable
    public String getSubstructureName(MultiblockControllerMachine controller) {
        Set<String> structures = controllerStructures.get(controller.self().getBlockPos());
        if (structures == null) {
            return null;
        }
        if (structures.contains(MultiblockControllerMachine.DEFAULT_STRUCTURE)) {
            return MultiblockControllerMachine.DEFAULT_STRUCTURE;
        }
        return structures.stream().min(Comparator.naturalOrder()).orElse(null);
    }

    @Override
    public boolean replacePartModelWhenFormed() {
        var renderState = getRenderState();
        return renderState.hasProperty(GTMachineModelProperties.IS_FORMED) &&
                renderState.getValue(GTMachineModelProperties.IS_FORMED);
    }

    @Override
    @Nullable
    public BlockState getFormedAppearance(BlockState sourceState, BlockPos sourcePos, Direction side) {
        if (!replacePartModelWhenFormed()) return null;
        return IMultiPart.super.getFormedAppearance(sourceState, sourcePos, side);
    }
}
