package com.modularmc.gtpm.integration.ae2.gui.fancy;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyUIProvider;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;

/** A normal Fancy tab, with a single choice per supported type and the machine default last. */
@TransVariants(keyPrefix = "gtpm.gui.me_pattern",
               value = {
                       @Variant(id = "combined",
                                source = "Combined / Machine",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "组合模式/机器模式")),
                       @Variant(id = "type_isolation",
                                source = "Restrict this buffer to the selected recipe type",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方类型隔离，仅此总成使用所选类型"))
               })
public final class MEPatternModePage implements IFancyUIProvider {

    private final MEPatternPartMachine buffer;

    public MEPatternModePage(MEPatternPartMachine buffer) {
        this.buffer = buffer;
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        return new ModeList();
    }

    private final class ModeList extends UIElement {

        private GTRecipeType[] types;

        private ModeList() {
            UITemplate.setBounds(this, 0, 0, getPageWidth(), getPageHeight());
            style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));
            rebuild();
        }

        private void rebuild() {
            clearAllChildren();
            types = buffer.availableModes().clone();
            int row = Math.min(20, (getPageHeight() - 4) / (types.length + 1));
            int top = (getPageHeight() - row * (types.length + 1)) / 2;
            for (int i = 0; i <= types.length; i++) {
                var mode = i == types.length ? null : types[i];
                var id = mode == null ? "" : mode.registryName.toString();
                var button = new GTButtonElement(2, top + i * row, 136, row, GuiTextures.BUTTON, event -> {
                    if (buffer.isRemote() && types.length > 0) buffer.rpcToServer("selectPatternMode", id);
                }) {

                    @Override
                    public void screenTick() {
                        setButtonIcon(IGuiTexture.EMPTY, buffer.selectedMode() == mode);
                        super.screenTick();
                    }
                };
                button.setText(Component
                        .translatable(mode == null ? "gtpm.gui.me_pattern.combined" : mode.getTranslationKey()));
                if (mode != null)
                    button.getStyle().tooltips(Component.translatable("gtpm.gui.me_pattern.type_isolation"));
                addChild(button);
            }
        }

        @Override
        public void screenTick() {
            if (!Arrays.equals(types, buffer.availableModes())) rebuild();
            super.screenTick();
        }
    }

    @Override
    public int getPageWidth() {
        return 140;
    }

    @Override
    public int getPageHeight() {
        return Math.max(74, (buffer.availableModes().length + 1) * 20 + 4);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gtpm.gui.machinemode.title");
    }

    /**
     * Uses the robot arm icon from the legacy machine mode tab.
     */
    @Override
    public IGuiTexture getTabIcon() {
        return GuiTextures.itemStack(GTItems.ROBOT_ARM_LV.get());
    }

    /**
     * Returns the legacy machine mode tab tooltip.
     */
    @Override
    public List<Component> getTabTooltips() {
        return List.of(Component.translatable("gtpm.gui.machinemode.tab_tooltip"));
    }
}
