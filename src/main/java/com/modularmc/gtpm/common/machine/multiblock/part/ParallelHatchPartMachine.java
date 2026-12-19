package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTLongInputElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.part.TieredPartMachine;
import com.modularmc.gtpm.api.recipe.modifier.ParallelLogic;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import lombok.Getter;

@TransVariants(keyPrefix = "gtpm.machine",
               value = {
                       @Variant(id = "parallel_hatch.display",
                                source = "Adjust the maximum parallel of the multiblock",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "调整多方块的最多并行处理数。")),
                       @Variant(id = "parallel_limit",
                                source = "Can run up to §b%d§r§7 Recipes at once.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "可同时处理至多§b%d§r§7个配方。")),
               })
public class ParallelHatchPartMachine extends TieredPartMachine {

    private static final int PAGE_HEIGHT = 20;

    private final long maxParallel;

    @SaveField
    @SyncBoth
    @Getter
    private long currentParallel;

    public ParallelHatchPartMachine(BlockEntityCreationInfo info, int tier) {
        this(info, tier, parallelCapacity(tier));
    }

    public static ParallelHatchPartMachine infinite(BlockEntityCreationInfo info) {
        return new ParallelHatchPartMachine(info, GTValues.MAX, ParallelLogic.MAX_PARALLEL);
    }

    private ParallelHatchPartMachine(BlockEntityCreationInfo info, int tier, long capacity) {
        super(info, tier);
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
        int width = getPageWidth();
        UIElement root = UITemplate.setBounds(new UIElement(), 0, 0, width, PAGE_HEIGHT);
        root.addChild(new GTLongInputElement(0, 0, width, PAGE_HEIGHT, this::getCurrentParallel,
                this::setCurrentParallel).setMin(1).setMax(maxParallel));
        return root;
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String structureName) {
        return false;
    }

    @Override
    public int getPageWidth() {
        return maxParallel == ParallelLogic.MAX_PARALLEL ? 184 : 100;
    }

    @Override
    public int getPageHeight() {
        return PAGE_HEIGHT;
    }
}
