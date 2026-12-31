package com.modularmc.gtpm.api.machine.fancyconfigurator;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.feature.AutoOutputMachine;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * LDLib2 Fancy configurator helper for common auto-output item and fluid toggles.
 *
 * <p>
 * The buttons update the client fields; the owning UI synchronizes their changes.
 */
@TransPrefix(valuePrefix = "gtpm.gui")
@VariantEnUS(id = "fluid_auto_input.tooltip.disabled", value = "Fluid Auto-Input Disabled")
@VariantZhCN(id = "fluid_auto_input.tooltip.disabled", value = "流体自动输入已禁用")
@VariantEnUS(id = "fluid_auto_input.tooltip.enabled", value = "Fluid Auto-Input Enabled")
@VariantZhCN(id = "fluid_auto_input.tooltip.enabled", value = "流体自动输入已启用")
@VariantEnUS(id = "fluid_auto_output.allow_input.disabled", value = "disable fluids input from the output side")
@VariantZhCN(id = "fluid_auto_output.allow_input.disabled", value = "禁止从输出面输入流体")
@VariantEnUS(id = "fluid_auto_output.allow_input.enabled", value = "allow fluids input from the output side")
@VariantZhCN(id = "fluid_auto_output.allow_input.enabled", value = "允许从输出面输入流体")
@VariantEnUS(id = "fluid_auto_output.tooltip.disabled", value = "Fluid Auto-Output Disabled")
@VariantZhCN(id = "fluid_auto_output.tooltip.disabled", value = "流体自动输出已禁用")
@VariantEnUS(id = "fluid_auto_output.tooltip.enabled", value = "Fluid Auto-Output Enabled")
@VariantZhCN(id = "fluid_auto_output.tooltip.enabled", value = "流体自动输出已启用")
@VariantEnUS(id = "fluid_lock.tooltip.disabled", value = "Fluid Locking Disabled")
@VariantZhCN(id = "fluid_lock.tooltip.disabled", value = "流体锁定已禁用")
@VariantEnUS(id = "fluid_lock.tooltip.enabled", value = "Fluid Locking Enabled")
@VariantZhCN(id = "fluid_lock.tooltip.enabled", value = "流体锁定已启用")
@VariantEnUS(id = "fluid_voiding_partial.tooltip.disabled", value = "Fluid Voiding Disabled")
@VariantZhCN(id = "fluid_voiding_partial.tooltip.disabled", value = "过量流体销毁已禁用")
@VariantEnUS(id = "fluid_voiding_partial.tooltip.enabled", value = "Fluid Voiding Enabled")
@VariantZhCN(id = "fluid_voiding_partial.tooltip.enabled", value = "过量流体销毁已启用")
@VariantEnUS(id = "item_auto_input.tooltip.disabled", value = "Item Auto-Input Disabled")
@VariantZhCN(id = "item_auto_input.tooltip.disabled", value = "物品自动输入已禁用")
@VariantEnUS(id = "item_auto_input.tooltip.enabled", value = "Item Auto-Input Enabled")
@VariantZhCN(id = "item_auto_input.tooltip.enabled", value = "物品自动输入已启用")
@VariantEnUS(id = "item_auto_output.allow_input.disabled", value = "disable items input from the output side")
@VariantZhCN(id = "item_auto_output.allow_input.disabled", value = "禁止从输出面输入物品")
@VariantEnUS(id = "item_auto_output.allow_input.enabled", value = "allow items input from the output side")
@VariantZhCN(id = "item_auto_output.allow_input.enabled", value = "允许从输出面输入物品")
@VariantEnUS(id = "item_auto_output.tooltip.disabled", value = "Item Auto-Output Disabled")
@VariantZhCN(id = "item_auto_output.tooltip.disabled", value = "物品自动输出已禁用")
@VariantEnUS(id = "item_auto_output.tooltip.enabled", value = "Item Auto-Output Enabled")
@VariantZhCN(id = "item_auto_output.tooltip.enabled", value = "物品自动输出已启用")
@VariantEnUS(id = "item_lock.tooltip.disabled", value = "Item Locking Disabled")
@VariantZhCN(id = "item_lock.tooltip.disabled", value = "物品锁定已禁用")
@VariantEnUS(id = "item_lock.tooltip.enabled", value = "Item Locking Enabled")
@VariantZhCN(id = "item_lock.tooltip.enabled", value = "物品锁定已启用")
@VariantEnUS(id = "item_voiding_partial.tooltip.disabled", value = "Item Voiding Disabled")
@VariantZhCN(id = "item_voiding_partial.tooltip.disabled", value = "物品过量销毁已禁用")
@VariantEnUS(id = "item_voiding_partial.tooltip.enabled", value = "Item Voiding Enabled")
@VariantZhCN(id = "item_voiding_partial.tooltip.enabled", value = "物品过量销毁已开启")
public final class AutoOutputConfigurator {

    private AutoOutputConfigurator() {}

    /**
     * Attaches supported auto-output toggles to a migrated LDLib2 Fancy configurator panel.
     */
    public static void attachConfigurators(ConfiguratorPanel configuratorPanel,
                                           AutoOutputMachine autoOutputMachine) {
        if (autoOutputMachine.supportsAutoOutputFluids()) {
            configuratorPanel.attachConfigurators(createAutoOutputFluidConfigurator(autoOutputMachine));
        }
        if (autoOutputMachine.supportsAutoOutputItems()) {
            configuratorPanel.attachConfigurators(createAutoOutputItemConfigurator(autoOutputMachine));
        }
    }

    static IFancyConfiguratorButton.Toggle createAutoOutputFluidConfigurator(
                                                                             AutoOutputMachine autoOutputMachine) {
        return createAutoOutputConfigurator(
                GuiTextures.IO_CONFIG_FLUID_MODES_BUTTON.getSubTexture(0, 1 / 3f, 1, 1 / 3f),
                GuiTextures.IO_CONFIG_FLUID_MODES_BUTTON.getSubTexture(0, 2 / 3f, 1, 1 / 3f),
                autoOutputMachine::isAutoOutputFluids,
                "gtpm.gui.fluid_auto_output",
                (event, enabled) -> {
                    autoOutputMachine.setAllowAutoOutputFluids(enabled);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                });
    }

    static IFancyConfiguratorButton.Toggle createAutoOutputItemConfigurator(
                                                                            AutoOutputMachine autoOutputMachine) {
        return createAutoOutputConfigurator(
                GuiTextures.IO_CONFIG_ITEM_MODES_BUTTON.getSubTexture(0, 1 / 3f, 1, 1 / 3f),
                GuiTextures.IO_CONFIG_ITEM_MODES_BUTTON.getSubTexture(0, 2 / 3f, 1, 1 / 3f),
                autoOutputMachine::isAutoOutputItems,
                "gtpm.gui.item_auto_output",
                (event, enabled) -> {
                    autoOutputMachine.setAllowAutoOutputItems(enabled);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                });
    }

    private static IFancyConfiguratorButton.Toggle createAutoOutputConfigurator(
                                                                                IGuiTexture disabledIcon,
                                                                                IGuiTexture enabledIcon,
                                                                                BooleanSupplier stateSupplier,
                                                                                String tooltipBaseLangKey,
                                                                                BiConsumer<UIEvent, Boolean> clickHandler) {
        return new IFancyConfiguratorButton.Toggle(disabledIcon, enabledIcon, stateSupplier, clickHandler)
                .setTooltipsSupplier(enabled -> List.of(Component.translatable(
                        tooltipBaseLangKey + "." + (enabled ? "enabled" : "disabled"))));
    }
}
