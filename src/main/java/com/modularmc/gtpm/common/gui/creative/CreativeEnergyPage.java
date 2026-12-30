package com.modularmc.gtpm.common.gui.creative;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTLongInputElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.modularmc.mmclutils.utils.NumberUtils;

import com.lowdragmc.lowdraglib2.gui.ui.Style;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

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
    public static final int HATCH_HEIGHT = 88;
    private static final int TIER_ROW_HEIGHT = 18;
    private static final int TIER_ROW_STEP = 19;
    private static final int TIER_VISIBLE_ROWS = 7;
    private static final int TIER_EDITOR_WIDTH = LONG_WIDTH - 2;
    private static final int TIER_EDITOR_HEIGHT = TIER_VISIBLE_ROWS * TIER_ROW_STEP - 1;
    private static final int TIER_SCROLLBAR_SPACE = 7;
    private static final int TIER_LIST_WIDTH = TIER_EDITOR_WIDTH - TIER_SCROLLBAR_SPACE;

    private final int voltageHeaderY;
    private final int voltageInputY;
    private final int amperageHeaderY;

    public CreativeEnergyPage(BooleanSupplier enabled, Consumer<Boolean> toggle, BooleanSupplier source,
                              Consumer<Boolean> setSource) {
        super(LONG_WIDTH, HEIGHT);
        this.voltageHeaderY = 28;
        this.voltageInputY = 50;
        this.amperageHeaderY = 74;
        var output = Component.translatable("gtpm.creative.energy.source");
        var sink = Component.translatable("gtpm.creative.energy.sink");
        stateButton(4, 68, source, output, output, () -> setSource.accept(true));
        stateButton(74, 68, () -> !source.getAsBoolean(), sink, sink, () -> setSource.accept(false));
        activity(enabled, toggle);
    }

    private CreativeEnergyPage() {
        super(LONG_WIDTH, HATCH_HEIGHT);
        this.voltageHeaderY = 4;
        this.voltageInputY = 26;
        this.amperageHeaderY = 52;
    }

    public static CreativeEnergyPage hatch() {
        return new CreativeEnergyPage();
    }

    public GTLongInputElement voltage(LongSupplier value, LongConsumer update) {
        label(4, voltageHeaderY, 138, 18, "gtpm.creative.energy.voltage");
        return longInput(voltageInputY, value, update);
    }

    public GTIntInputElement amperage(IntSupplier value, IntConsumer update) {
        return integer(amperageHeaderY, "gtpm.creative.energy.amperage", value, update);
    }

    public void average(LongSupplier power) {
        label(4, 112, 212, 10, "gtpm.creative.energy.average");
        readout(126, power, " EU/t");
    }

    public void tiers(FancyMachineUIWidget shell, IntSupplier tier, IntConsumer choose) {
        tiers(shell, 0, tier, choose);
    }

    public void tiers(FancyMachineUIWidget shell, int minTier, IntSupplier tier, IntConsumer choose) {
        int clampedMin = Mth.clamp(minTier, 0, GTValues.VNF.length - 1);
        var button = new PageButton(146, voltageHeaderY, 70) {

            private int shown = tier.getAsInt();

            private void updateTier(int current) {
                setText(tierButtonLabel(current));
                textStyle(style -> style.textShadow(current > GTValues.MAX));
            }

            @Override
            public void screenTick() {
                int current = tier.getAsInt();
                if (shown != current) {
                    shown = current;
                    updateTier(current);
                }
                super.screenTick();
            }
        };
        button.setText(tierButtonLabel(tier.getAsInt()));
        button.textStyle(style -> style.textShadow(tier.getAsInt() > GTValues.MAX));
        button.setOnClick(event -> openTiers(shell, clampedMin, tier.getAsInt(), choose));
        button.getStyle().tooltips(Component.translatable("gtpm.creative.energy.tier"));
        addChild(button);
    }

    private static Component tierButtonLabel(int tier) {
        int clamped = Mth.clamp(tier, 0, GTValues.VNF.length - 1);
        return clamped > GTValues.MAX ? Component.literal(GTValues.VNF[clamped]) :
                Component.literal(GTValues.VN[clamped]);
    }

    private static void openTiers(FancyMachineUIWidget shell, int minTier, int selected, IntConsumer choose) {
        var scroller = new GTScrollerViewElement(0, 0, TIER_EDITOR_WIDTH, TIER_EDITOR_HEIGHT);
        scroller.scrollerStyle(style -> style
                .mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO)
                .horizontalScrollDisplay(ScrollDisplay.NEVER)
                .minScrollPixel(TIER_ROW_STEP)
                .maxScrollPixel(TIER_ROW_STEP));
        scroller.viewPort(port -> {
            port.layout(layout -> layout.paddingAll(0));
            UITemplate.setBackgroundTexture(port, IGuiTexture.EMPTY);
        });
        GTScrollerViewElement.styleCompactVerticalScrollbar(scroller,
                Component.translatable("gtpm.creative.energy.tier"));

        var palette = MachineUIStyles.palette();
        int count = GTValues.VNF.length - minTier;
        for (int tier = minTier; tier < GTValues.VNF.length; tier++) {
            int index = tier;
            int row = tier - minTier;
            boolean isSelected = tier == selected;
            String voltageText = NumberUtils.formatGrouped(GTValues.VEX[tier]) + " EU";

            var button = new PageButton(0, row * TIER_ROW_STEP, TIER_LIST_WIDTH);
            button.noText().setButtonIcon(IGuiTexture.EMPTY, isSelected);

            Component tierText = tier > GTValues.MAX ?
                    Component.literal(GTValues.VNF[tier]) :
                    isSelected ? Component.literal(GTValues.VN[tier]) :
                            Component.literal(GTValues.VN[tier]).withColor(palette.tierColor(tier));
            int voltageColor = isSelected ? -1 : palette.textColor();

            var nameLabel = new GTLabelElement(6, 0, 56, TIER_ROW_HEIGHT, tierText)
                    .setTextColor(isSelected ? -1 : palette.textColor())
                    .setTextShadow(tier > GTValues.MAX)
                    .setTextAlignHorizontal(Horizontal.LEFT)
                    .setTextAlignVertical(Vertical.CENTER);
            nameLabel.setAllowHitTest(false);

            var voltageLabel = new GTLabelElement(62, 0, TIER_LIST_WIDTH - 68, TIER_ROW_HEIGHT,
                    Component.literal(voltageText))
                    .setTextColor(voltageColor)
                    .setTextShadow(false)
                    .setTextAlignHorizontal(Horizontal.RIGHT)
                    .setTextAlignVertical(Vertical.CENTER);
            voltageLabel.setAllowHitTest(false);

            button.addChildren(nameLabel, voltageLabel);
            button.getStyle().tooltips(Component.literal(voltageText));
            button.setOnClick(event -> {
                choose.accept(index);
                shell.closeLocalEditor(scroller);
            });
            scroller.addScrollViewChild(button);
        }

        int totalHeight = Math.max(TIER_ROW_HEIGHT, count * TIER_ROW_STEP - 1);
        scroller.viewContainer.getLayout().width(TIER_LIST_WIDTH).height(totalHeight);
        if (totalHeight > TIER_EDITOR_HEIGHT) {
            float ratio = 100f * Math.max((float) TIER_ROW_HEIGHT / TIER_EDITOR_HEIGHT,
                    (float) TIER_EDITOR_HEIGHT / totalHeight);
            Style.importantPipeline(scroller.verticalScroller.getScrollerStyle(),
                    style -> style.scrollBarSize(ratio));
            int selectedRow = Mth.clamp(selected - minTier, 0, count - 1);
            float target = (selectedRow * TIER_ROW_STEP - (TIER_EDITOR_HEIGHT - TIER_ROW_HEIGHT) / 2f) /
                    (totalHeight - TIER_EDITOR_HEIGHT);
            scroller.verticalScroller.setNormalizedValue(Mth.clamp(target, 0f, 1f));
        }

        shell.openLocalEditor(Component.translatable("gtpm.creative.energy.tier"),
                TIER_EDITOR_WIDTH, TIER_EDITOR_HEIGHT, scroller);
    }
}
