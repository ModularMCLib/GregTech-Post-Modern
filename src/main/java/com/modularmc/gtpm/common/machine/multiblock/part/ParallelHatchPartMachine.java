package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.element.GTLongInputElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.part.MultiblockPartMachine;
import com.modularmc.gtpm.api.recipe.modifier.ParallelLogic;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import lombok.Getter;

@TransPrefix(valuePrefix = "gtpm.machine")
@VariantEnUS(id = "parallel_hatch.display", value = "Adjust the maximum parallel of the multiblock")
@VariantZhCN(id = "parallel_hatch.display", value = "调整多方块的最多并行处理数。")
@VariantEnUS(id = "parallel_limit", value = "Can run up to §b%d§r§7 Recipes at once.")
@VariantZhCN(id = "parallel_limit", value = "可同时处理至多§b%d§r§7个配方。")
public class ParallelHatchPartMachine extends MultiblockPartMachine implements ITieredMachine {

    private final long maxParallel;

    @SaveField
    @SyncBoth
    @Getter
    private long currentParallel;

    public ParallelHatchPartMachine(BlockEntityCreationInfo info) {
        this(info, parallelCapacity(info.machineTier()));
    }

    public static ParallelHatchPartMachine infinite(BlockEntityCreationInfo info) {
        return new ParallelHatchPartMachine(info, ParallelLogic.MAX_PARALLEL);
    }

    private ParallelHatchPartMachine(BlockEntityCreationInfo info, long capacity) {
        super(info);
        maxParallel = capacity;
        currentParallel = capacity;
    }

    /** IV starts at four parallel runs. Each higher tier quadruples the limit. */
    public static long parallelCapacity(int tier) {
        return 1L << (2 * (tier - GTValues.EV));
    }

    @Override
    public void onLoad() {
        currentParallel = normalize(currentParallel);
        super.onLoad();
    }

    @ServerFieldNormalizer(fieldName = "currentParallel")
    private long normalize(long value) {
        return Math.clamp(value, 1L, maxParallel);
    }

    public void setCurrentParallel(long value) {
        long normalized = normalize(value);
        if (currentParallel == normalized) return;
        currentParallel = normalized;
        if (!isRemote()) markControllerRecipesDirty();
    }

    @ServerFieldChangeListener(fieldName = "currentParallel")
    private void markControllerRecipesDirty() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) {
                var logic = machine.getRecipeLogic();
                logic.markLastRecipeDirty();
                logic.onRecipeHandlerChanged();
            }
        }
        markAsChanged();
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget widget) {
        return new GTLongInputElement(0, 0, getPageWidth(), getPageHeight(), this::getCurrentParallel,
                this::setCurrentParallel).setMin(1).setMax(maxParallel);
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String structureName) {
        return false;
    }

    @Override
    public int getPageWidth() {
        return 100;
    }

    @Override
    public int getPageHeight() {
        return 20;
    }
}
