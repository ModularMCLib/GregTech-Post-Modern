package com.modularmc.gtpm.api.machine;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.*;
import com.modularmc.gtpm.api.machine.trait.*;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.handler.RecipePorts;
import com.modularmc.gtpm.api.recipe.ui.GTRecipeTypeUI.RecipeHolder;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.machine.trait.CleanroomReceiverTrait;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.api.collection.map.enums.Enum2ObjectMap;
import com.modularmc.mmclutils.utils.MathUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.component.DataComponentMap;

import com.google.common.collect.Table;
import com.google.common.collect.Tables;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.*;

public abstract class WorkableTieredMachine extends TieredEnergyMachine implements IRecipeLogicMachine.SingleBlock,
                                            IMufflableMachine, IOverclockMachine {

    @Getter
    @SaveField
    @SyncToClient
    public final RecipeLogic recipeLogic;
    @Getter
    private GTRecipeType[] recipeTypes;
    @Getter
    @Setter
    @SaveField
    @SyncBoth
    public int activeRecipeType;
    @Getter
    protected final CleanroomReceiverTrait cleanroomReceiver;
    @SaveField
    public final NotifiableItemStackHandler importItems, exportItems;
    @SaveField
    public final NotifiableFluidTank importFluids, exportFluids;
    private final @Nullable NetworkedComputationContainer computation;
    @Getter
    protected final RecipePorts recipePorts = new RecipePorts();
    @SaveField
    @Getter
    protected int overclockTier;
    @SaveField
    @SyncToClient
    @Getter
    protected boolean isMuffled;
    protected boolean previouslyMuffled = true;

    public WorkableTieredMachine(BlockEntityCreationInfo info,
                                 RecipeLogic recipeLogic, int importSlots,
                                 int exportSlots,
                                 int fluidImportSlots, int fluidExportSlots, Int2IntFunction tankScalingFunction) {
        super(info);
        this.overclockTier = getMaxOverclockTier();
        this.recipeTypes = getDefinition().getRecipeTypes();
        this.activeRecipeType = 0;
        this.cleanroomReceiver = attachTrait(new CleanroomReceiverTrait());
        this.recipeLogic = attachTrait(getDefinition().createRecipeLogic(recipeLogic));
        this.importItems = attachTrait(new NotifiableItemStackHandler(importSlots, IO.IN, IO.BOTH));
        this.exportItems = attachTrait(new NotifiableItemStackHandler(exportSlots, IO.OUT));
        this.importFluids = attachTrait(
                new NotifiableFluidTank(fluidImportSlots, tankScalingFunction.applyAsInt(getTier()),
                        IO.IN, IO.BOTH));
        this.exportFluids = attachTrait(
                new NotifiableFluidTank(fluidExportSlots, tankScalingFunction.applyAsInt(getTier()),
                        IO.OUT));
        this.computation = createComputationPort();
    }

    public WorkableTieredMachine(BlockEntityCreationInfo info, Int2IntFunction tankScalingFunction) {
        super(info);
        this.overclockTier = getMaxOverclockTier();
        this.recipeTypes = getDefinition().getRecipeTypes();
        this.activeRecipeType = 0;
        this.cleanroomReceiver = attachTrait(new CleanroomReceiverTrait());
        this.recipeLogic = attachTrait(getDefinition().createRecipeLogic(null));
        this.importItems = attachTrait(
                new NotifiableItemStackHandler(getRecipeType().getMaxInputs(ItemRecipeCapability.CAP),
                        IO.IN));
        this.exportItems = attachTrait(
                new NotifiableItemStackHandler(getRecipeType().getMaxOutputs(ItemRecipeCapability.CAP),
                        IO.OUT));
        this.importFluids = attachTrait(new NotifiableFluidTank(getRecipeType().getMaxInputs(FluidRecipeCapability.CAP),
                tankScalingFunction.applyAsInt(getTier()), IO.IN));
        this.exportFluids = attachTrait(
                new NotifiableFluidTank(getRecipeType().getMaxOutputs(FluidRecipeCapability.CAP),
                        tankScalingFunction.applyAsInt(getTier()), IO.OUT));
        this.computation = createComputationPort();
    }

    private @Nullable NetworkedComputationContainer createComputationPort() {
        boolean input = false;
        boolean output = false;
        for (var type : recipeTypes) {
            input |= type.getMaxInputs(CWURecipeCapability.CAP) > 0;
            output |= type.getMaxOutputs(CWURecipeCapability.CAP) > 0;
        }
        if (!input && !output) return null;
        var container = attachTrait(
                new NetworkedComputationContainer(input && output ? IO.BOTH : input ? IO.IN : IO.OUT));
        new DirectComputationPortTrait(this, true, output ? container : null, input ? container : null);
        return container;
    }

    //////////////////////////////////////
    // ***** Initialization ******//
    //////////////////////////////////////

    @Override
    public void onLoad() {
        super.onLoad();
        recipePorts.reload(this);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        recipePorts.clear();
    }

    //////////////////////////////////////
    // ********** MISC ***********//
    //////////////////////////////////////

    public void setMuffled(boolean muffled) {
        if (isMuffled == muffled) return;
        isMuffled = muffled;
    }

    //////////////////////////////////////
    // ******** OVERCLOCK *********//
    //////////////////////////////////////

    public int getMaxOverclockTier() {
        return GTUtil.getTierByVoltage(Math.max(energyContainer.getInputVoltage(), energyContainer.getOutputVoltage()));
    }

    public int getMinOverclockTier() {
        return 0;
    }

    @Override
    public void setOverclockTier(int tier) {
        if (!isRemote() && tier >= getMinOverclockTier() && tier <= getMaxOverclockTier()) {
            this.overclockTier = tier;
            this.recipeLogic.markLastRecipeDirty();
        }
    }

    @Override
    public long getOverclockVoltage() {
        long voltage = Math.min(GTValues.V[getOverclockTier()],
                Math.max(energyContainer.getInputVoltage(), energyContainer.getOutputVoltage()));
        return Math.min(voltage, recipeLogic.availableEUt());
    }

    @Override
    public long getRecipePowerBudget() {
        return MathUtils.saturatedMultiplyNonNegative(energyContainer.getInputVoltage(),
                energyContainer.getInputAmperage());
    }

    //////////////////////////////////////
    // ****** RECIPE LOGIC *******//
    //////////////////////////////////////

    @Override
    public void clientTick() {
        super.clientTick();
        if (previouslyMuffled != isMuffled) {
            previouslyMuffled = isMuffled;

            recipeLogic.updateSound();
        }
    }

    @Override
    public boolean keepSubscribing() {
        return false;
    }

    public GTRecipeType getRecipeType() {
        if (activeRecipeType >= recipeTypes.length) {
            GTPM.LOGGER.warn("Preventing crash from bad recipe type index!");
            activeRecipeType = recipeTypes.length - 1;
        }
        return recipeTypes[activeRecipeType];
    }

    @ApiStatus.Internal
    @VisibleForTesting
    public void setRecipeType(GTRecipeType type) {
        int recipeIndex = -1;
        for (int i = 0; i < recipeTypes.length; i++) {
            if (type.equals(recipeTypes[i])) {
                recipeIndex = i;
                break;
            }
        }
        if (recipeIndex == -1) {
            var newer = new GTRecipeType[recipeTypes.length + 1];
            System.arraycopy(recipeTypes, 0, newer, 0, recipeTypes.length);
            newer[recipeTypes.length] = type;
            recipeTypes = newer;
            recipeIndex = recipeTypes.length - 1;
        }
        setActiveRecipeType(recipeIndex);
        recipeLogic.updateTickSubscription();
    }

    @ServerFieldChangeListener(fieldName = "activeRecipeType")
    private void onActiveRecipeTypeChanged(int oldIndex, int newIndex) {
        if (!keepSubscribing()) {
            recipeLogic.updateTickSubscription();
        }
    }

    public void bindRecipeElements(UIElement root) {
        this.getRecipeType().getRecipeUI().bindRecipeUI(root,
                new RecipeHolder(this.getRecipeLogic()::getProgressPercent,
                        createRecipeStorages(),
                        DataComponentMap.EMPTY,
                        Collections.emptyList(),
                        false,
                        false));
    }

    public Table<IO, RecipeCapability<?>, Object> createRecipeStorages() {
        Table<IO, RecipeCapability<?>, Object> storages = Tables.newCustomTable(new Enum2ObjectMap<>(IO.class),
                Object2ObjectLinkedOpenHashMap::new);
        storages.put(IO.IN, ItemRecipeCapability.CAP, this.importItems.storage);
        storages.put(IO.OUT, ItemRecipeCapability.CAP, this.exportItems.storage);
        storages.put(IO.IN, FluidRecipeCapability.CAP, this.importFluids);
        storages.put(IO.OUT, FluidRecipeCapability.CAP, this.exportFluids);
        if (computation != null) {
            if (computation.getHandlerIO().support(IO.IN)) storages.put(IO.IN, CWURecipeCapability.CAP, computation);
            if (computation.getHandlerIO().support(IO.OUT)) storages.put(IO.OUT, CWURecipeCapability.CAP, computation);
        }
        return storages;
    }
}
