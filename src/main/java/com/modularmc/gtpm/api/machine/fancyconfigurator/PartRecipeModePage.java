package com.modularmc.gtpm.api.machine.fancyconfigurator;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyUIProvider;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeModePart;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.data.GTItems;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** A normal Fancy tab, with a single choice per supported type and the machine default last. */
@TransVariants(keyPrefix = "gtpm.gui.machinemode",
               value = {
                       @Variant(id = "combined",
                                source = "Combined / Machine",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "组合模式/机器模式")),
                       @Variant(id = "type_isolation",
                                source = "Restrict this input to the selected recipe type",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方类型隔离，仅此部件使用所选类型"))
               })
public final class PartRecipeModePage implements IFancyUIProvider {

    private final RecipeModePart part;

    public PartRecipeModePage(RecipeModePart part) {
        this.part = part;
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        return new ModeList();
    }

    private final class ModeList extends UIElement {

        private GTRecipeType[] types;
        private @Nullable GTRecipeType selected;

        private ModeList() {
            UITemplate.setBounds(this, 0, 0, getPageWidth(), getPageHeight());
            style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));
            rebuild();
        }

        private void rebuild() {
            clearAllChildren();
            types = part.availableModes().clone();
            int row = Math.min(20, (getPageHeight() - 4) / (types.length + 1));
            int top = (getPageHeight() - row * (types.length + 1)) / 2;
            for (int i = 0; i <= types.length; i++) {
                var mode = i == types.length ? null : types[i];
                var id = mode == null ? "" : mode.registryName.toString();
                var button = new GTButtonElement(2, top + i * row, 136, row, GuiTextures.BUTTON, event -> {
                    if (part.self().isRemote() && types.length > 0) part.self().rpcToServer("selectRecipeMode", id);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                }) {

                    @Override
                    public void screenTick() {
                        setButtonIcon(IGuiTexture.EMPTY, selected == mode);
                        super.screenTick();
                    }
                };
                button.setText(Component
                        .translatable(mode == null ? "gtpm.gui.machinemode.combined" : mode.getTranslationKey()));
                if (mode != null)
                    button.getStyle().tooltips(Component.translatable("gtpm.gui.machinemode.type_isolation"));
                addChild(button);
            }
        }

        @Override
        public void screenTick() {
            if (!Arrays.equals(types, part.availableModes())) rebuild();
            selected = part.selectedMode();
            super.screenTick();
        }
    }

    @Override
    public int getPageWidth() {
        return 140;
    }

    @Override
    public int getPageHeight() {
        return Math.max(74, (part.availableModes().length + 1) * 20 + 4);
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
