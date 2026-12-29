package com.modularmc.gtpm.common.gui.creative;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Voltage presets and manual input share the same machine setting. */
@NullMarked
@ApiStatus.Internal
public final class CreativeEnergyPage extends CreativeMachinePage {

    public static final int HEIGHT = 148;

    public CreativeEnergyPage(BooleanSupplier enabled, Consumer<Boolean> toggle, BooleanSupplier source,
                              Consumer<Boolean> setSource) {
        super(LONG_WIDTH, HEIGHT);
        var output = Component.translatable("gtpm.creative.energy.source");
        var sink = Component.translatable("gtpm.creative.energy.sink");
        stateButton(4, 68, source, output, output, () -> setSource.accept(true));
        stateButton(74, 68, () -> !source.getAsBoolean(), sink, sink, () -> setSource.accept(false));
        activity(enabled, toggle);
    }

    public void voltage(LongSupplier value, LongConsumer update) {
        label(4, 28, 138, 18, "gtpm.creative.energy.voltage");
        longInput(50, value, update);
    }

    public void amperage(IntSupplier value, IntConsumer update) {
        integer(74, "gtpm.creative.energy.amperage", value, update);
    }

    public void average(LongSupplier power) {
        label(4, 112, 212, 10, "gtpm.creative.energy.average");
        readout(126, power, " EU/t");
    }

    public void tiers(FancyMachineUIWidget shell, IntSupplier tier, IntConsumer choose) {
        var button = new PageButton(146, 28, 70) {

            private int shown = tier.getAsInt();

            @Override
            public void screenTick() {
                int current = tier.getAsInt();
                if (shown != current) {
                    shown = current;
                    setText(tierName(current), false);
                }
                super.screenTick();
            }
        };
        button.setText(tierName(tier.getAsInt()), false);
        button.setOnClick(event -> openTiers(shell, tier.getAsInt(), choose));
        button.getStyle().tooltips(Component.translatable("gtpm.creative.energy.tier"));
        addChild(button);
    }

    private static String tierName(int tier) {
        return tier <= GTValues.MAX ? GTValues.VN[tier] : "MAX+" + (tier - GTValues.MAX);
    }

    private static void openTiers(FancyMachineUIWidget shell, int selected, IntConsumer choose) {
        var grid = new UIElement();
        for (int tier = 0; tier < GTValues.VNF.length; tier++) {
            int index = tier;
            boolean extended = tier > GTValues.MAX;
            int n = extended ? tier - GTValues.MAX - 1 : tier;
            int columns = extended ? 4 : 5;
            int stride = LONG_WIDTH / columns;
            int y = (extended ? 62 : 0) + n / columns * 20;
            var button = new PageButton(n % columns * stride, y, stride - 2)
                    .setText(tierName(tier), false).setButtonIcon(IGuiTexture.EMPTY, tier == selected);
            if (tier != selected) {
                int color = MachineUIStyles.palette().tierColor(Math.min(tier, GTValues.MAX));
                button.textStyle(style -> style.textColor(color));
            }
            button.getStyle().tooltips(Component.literal(GTValues.VEX[tier] + " EU"));
            button.setOnClick(event -> {
                choose.accept(index);
                shell.closeLocalEditor(grid);
            });
            grid.addChild(button);
        }
        shell.openLocalEditor(Component.translatable("gtpm.creative.energy.tier"), LONG_WIDTH - 2, 140, grid);
    }
}
