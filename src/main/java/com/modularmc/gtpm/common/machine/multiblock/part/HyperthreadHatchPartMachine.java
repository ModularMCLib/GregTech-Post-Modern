package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTLongInputElement;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeThreadSource;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.part.MultiblockPartMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import java.util.List;

@NullMarked
@TransVariants(keyPrefix = "gtpm.machine.hyperthread_hatch",
               value = {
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
public final class HyperthreadHatchPartMachine extends MultiblockPartMachine
                                               implements ITieredMachine, RecipeThreadSource {

    private static final String DUPLICATES = "gtpm.machine.hyperthread_hatch.duplicates";

    @SaveField
    @SyncBoth
    private long currentThreads;

    @SaveField
    @SyncBoth
    private boolean allowDuplicates;

    public HyperthreadHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
        currentThreads = threadCapacity(getTier());
    }

    public static long threadCapacity(int tier) {
        return 1L << (tier - GTValues.LuV);
    }

    @Override
    public void onLoad() {
        currentThreads = normalize(currentThreads);
        super.onLoad();
    }

    @Override
    public long threadCount() {
        return currentThreads;
    }

    @ServerFieldNormalizer(fieldName = "currentThreads")
    private long normalize(long value) {
        return Math.clamp(value, 1L, threadCapacity(getTier()));
    }

    /** Lower limits stop new jobs in excess slots. Paid jobs finish on the controller. */
    public void setThreadCount(long value) {
        long normalized = normalize(value);
        if (currentThreads == normalized) return;
        currentThreads = normalized;
        if (!isRemote()) wakeControllers();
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

    @ServerFieldChangeListener(fieldName = { "currentThreads", "allowDuplicates" })
    private void wakeControllers() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) machine.getRecipeLogic().refreshThreads();
        }
        markAsChanged();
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

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget widget) {
        return new GTLongInputElement(0, 0, getPageWidth(), getPageHeight(), this::threadCount, this::setThreadCount)
                .setMin(1).setMax(threadCapacity(getTier()));
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        panel.attachConfigurators(new IFancyConfiguratorButton.Toggle(
                GuiTextures.buttonState(GuiTextures.BUTTON_BATCH, false),
                GuiTextures.buttonState(GuiTextures.BUTTON_BATCH, true),
                this::allowsDuplicateRecipes, (event, enabled) -> {
                    setAllowDuplicates(enabled);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                }).setTooltipsSupplier(enabled -> List.of(
                        Component.translatable(DUPLICATES).withStyle(ChatFormatting.YELLOW),
                        Component.translatable(DUPLICATES + (enabled ? ".enabled" : ".disabled")))));
    }
}
