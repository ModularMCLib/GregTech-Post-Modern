package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTToggleButtonElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeThreadSource;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.part.TieredPartMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

@NullMarked
@TransVariants(keyPrefix = "gtpm.machine.hyperthread_hatch",
               value = {
                       @Variant(id = "threads",
                                source = "%s processing threads",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s 条加工线程")),
                       @Variant(id = "duplicates",
                                source = "Allow duplicate recipes",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "允许重复配方")),
                       @Variant(id = "duplicates.enabled",
                                source = "Threads may run the same recipe.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "不同线程可以运行同一配方。")),
                       @Variant(id = "duplicates.disabled",
                                source = "New jobs must use different recipes.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "新任务不能与其他线程的配方重复。"))
               })
public final class HyperthreadHatchPartMachine extends TieredPartMachine implements RecipeThreadSource {

    private static final String DUPLICATES = "gtpm.machine.hyperthread_hatch.duplicates";

    @SaveField
    @SyncBoth
    private boolean allowDuplicates;

    public HyperthreadHatchPartMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
    }

    public static long threadCapacity(int tier) {
        return 1L << (tier - GTValues.LuV);
    }

    @Override
    public long threadCount() {
        return threadCapacity(tier);
    }

    @Override
    public boolean allowsDuplicateRecipes() {
        return allowDuplicates;
    }

    /** Applies to future starts only. Client edits go through the machine's synchronized field. */
    public void setAllowDuplicates(boolean value) {
        if (allowDuplicates == value) return;
        allowDuplicates = value;
        if (!isRemote()) wakeControllers();
    }

    @ServerFieldChangeListener(fieldName = "allowDuplicates")
    private void wakeControllers() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) machine.getRecipeLogic().onRecipeHandlerChanged();
        }
        markAsChanged();
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String structureName) {
        return false;
    }

    @Override
    public int getPageWidth() {
        return 158;
    }

    @Override
    public int getPageHeight() {
        return 36;
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget widget) {
        var page = UITemplate.setBounds(new UIElement(), 0, 0, getPageWidth(), getPageHeight());
        page.addChild(new GTLabelElement(2, 2, 154, 10,
                Component.translatable("gtpm.machine.hyperthread_hatch.threads", threadCount()))
                .setTextColor(0x404040).setTextShadow(false));
        page.addChild(new GTToggleButtonElement(2, 16, 18, 18, GuiTextures.BUTTON_BATCH,
                this::allowsDuplicateRecipes, this::setAllowDuplicates).setTooltipText(DUPLICATES));
        page.addChild(new GTLabelElement(24, 20, 132, 10, DUPLICATES, true)
                .setTextColor(0x404040).setTextShadow(false));
        return page;
    }
}
