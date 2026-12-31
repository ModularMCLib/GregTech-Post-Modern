package com.modularmc.gtpm.api.machine.fancyconfigurator;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.machine.feature.multiblock.DistinctPart;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.List;

/**
 * LDLib2 Fancy configurator helper for multiblock distinct bus mode.
 *
 * <p>
 * The button updates the annotated distinct field; the owning UI synchronizes the change.
 */
@TransPrefix(valuePrefix = "gtpm.multiblock.universal")
@VariantEnUS(id = "distinct", value = "Distinct Buses:")
@VariantZhCN(id = "distinct", value = "总线隔离：")
@VariantEnUS(id = "distinct.no", value = "No")
@VariantZhCN(id = "distinct.no", value = "否")
@VariantEnUS(id = "distinct.yes", value = "Yes")
@VariantZhCN(id = "distinct.yes", value = "是")
public final class DistinctPartConfigurator {

    private DistinctPartConfigurator() {}

    /**
     * Attaches a distinct part toggle to a migrated LDLib2 Fancy configurator panel.
     */
    public static void attachConfigurators(ConfiguratorPanel configuratorPanel, DistinctPart part) {
        configuratorPanel.attachConfigurators(createDistinctConfigurator(part));
    }

    static IFancyConfiguratorButton.Toggle createDistinctConfigurator(
                                                                      DistinctPart part) {
        return new IFancyConfiguratorButton.Toggle(
                GuiTextures.BUTTON_DISTINCT_BUSES.getSubTexture(0, 0.5, 1, 0.5),
                GuiTextures.BUTTON_DISTINCT_BUSES.getSubTexture(0, 0, 1, 0.5),
                part::isDistinct,
                (event, pressed) -> {
                    part.setDistinct(pressed);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                })
                .setTooltipsSupplier(pressed -> List.of(
                        Component.translatable("gtpm.multiblock.universal.distinct")
                                .setStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW))
                                .append(Component.translatable(pressed ? "gtpm.multiblock.universal.distinct.yes" :
                                        "gtpm.multiblock.universal.distinct.no"))));
    }
}
