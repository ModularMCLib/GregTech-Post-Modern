package com.modularmc.gtpm.common.gui.creative;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTLongInputElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.common.data.tooltip.GTTooltips;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Creative machine controls inside the Fancy shell. The storage fields align with the nine inventory slots. */
@NullMarked
@ApiStatus.Internal
public class CreativeMachinePage extends UIElement {

    public static final int STORAGE_WIDTH = 170;
    public static final int STORAGE_HEIGHT = 94;
    public static final int COMPUTATION_HEIGHT = 92;
    public static final int DATA_ACCESS_HEIGHT = 78;
    // Leave room for all 19 decimal digits between the two step buttons.
    public static final int LONG_WIDTH = 220;
    private static final int INSET = 4;
    private static final int ROW_HEIGHT = 18;
    private final int rowWidth;

    CreativeMachinePage(int width, int height) {
        UITemplate.setBounds(this, 0, 0, width, height);
        rowWidth = width - 2 * INSET;
    }

    public static CreativeMachinePage storage(UIElement slot, String resourceKey, BooleanSupplier enabled,
                                              Consumer<Boolean> toggle) {
        var page = new CreativeMachinePage(STORAGE_WIDTH, STORAGE_HEIGHT);
        page.addChild(UITemplate.setBounds(slot, INSET, INSET, 18, 18));
        page.label(26, INSET, 66, ROW_HEIGHT, resourceKey);
        page.activity(enabled, toggle);
        return page;
    }

    public static UIElement computation(BooleanSupplier enabled, Consumer<Boolean> toggle, LongSupplier limit,
                                        LongConsumer setLimit, LongSupplier average) {
        var page = new CreativeMachinePage(LONG_WIDTH, COMPUTATION_HEIGHT);
        page.label(4, 4, 138, 18, "gtpm.creative.computation.limit");
        page.activity(enabled, toggle);
        page.longInput(26, limit, setLimit);
        page.label(4, 54, page.rowWidth, 10, "gtpm.creative.computation.average");
        page.readout(68, average, " CWU/t");
        return page;
    }

    public static UIElement dataAccess(IGuiTexture icon) {
        var page = new CreativeMachinePage(LONG_WIDTH, DATA_ACCESS_HEIGHT);
        UITemplate.setBackgroundTexture(page, GuiTextures.BACKGROUND_INVERSE);
        page.addChild(new GTImageElement((LONG_WIDTH - 32) / 2, 10, 32, 32, icon));
        page.addChild(new GTLabelElement(INSET, 46, page.rowWidth, 22, GTTooltips.ALL_RESEARCH.component())
                .usePaletteTextColor().setTextShadow(false)
                .setTextAlignHorizontal(Horizontal.CENTER).setTextAlignVertical(Vertical.CENTER));
        return page;
    }

    public void output(String key, IntSupplier amount, IntConsumer update) {
        // A new chest may still have a zero output. Opening its UI must not write a new value.
        integer(26, key, amount, value -> update.accept(Math.max(1, value)));
    }

    public void interval(String key, IntSupplier ticks, IntConsumer update) {
        integer(60, key, ticks, value -> update.accept(Math.max(1, value)));
    }

    GTIntInputElement integer(int y, String key, IntSupplier value, IntConsumer update) {
        label(INSET, y, rowWidth, 10, key);
        var input = new GTIntInputElement(INSET, y + 12, rowWidth, ROW_HEIGHT, value, update);
        addChild(input);
        return input;
    }

    GTLongInputElement longInput(int y, LongSupplier value, LongConsumer update) {
        var input = new GTLongInputElement(INSET, y, rowWidth, ROW_HEIGHT, value, update);
        addChild(input);
        return input;
    }

    void label(int x, int y, int width, int height, String key) {
        var label = new GTLabelElement(x, y, width, height, key, true).usePaletteTextColor()
                .setTextShadow(false).setTextAlignVertical(Vertical.CENTER);
        addChild(label);
    }

    void readout(int y, LongSupplier reading, String unit) {
        var display = new GTLabelElement(INSET, y, rowWidth, ROW_HEIGHT,
                Component.literal(reading.getAsLong() + unit)) {

            private long shown = reading.getAsLong();

            @Override
            public void screenTick() {
                long current = reading.getAsLong();
                if (current != shown) {
                    shown = current;
                    setValue(Component.literal(current + unit));
                }
                super.screenTick();
            }
        }.usePaletteTextColor()
                .setTextShadow(false).setTextAlignHorizontal(Horizontal.CENTER).setTextAlignVertical(Vertical.CENTER);
        UITemplate.setBackgroundTexture(display, GuiTextures.BACKGROUND_INVERSE);
        addChild(display);
    }

    void activity(BooleanSupplier enabled, Consumer<Boolean> toggle) {
        var on = Component.translatable("gtpm.creative.activity.on");
        var off = Component.translatable("gtpm.creative.activity.off");
        stateButton(INSET + rowWidth - 70, 70, enabled, on, off, () -> toggle.accept(!enabled.getAsBoolean()));
    }

    void stateButton(int x, int width, BooleanSupplier selected, Component on, Component off, Runnable click) {
        var button = new PageButton(x, INSET, width) {

            private boolean shown = selected.getAsBoolean();

            void updateCaption() {
                setButtonIcon(IGuiTexture.EMPTY, shown).setText(shown ? on : off);
            }

            @Override
            public void screenTick() {
                boolean current = selected.getAsBoolean();
                if (shown != current) {
                    shown = current;
                    updateCaption();
                }
                super.screenTick();
            }
        };
        button.updateCaption();
        addChild(button.setOnClick(event -> click.run()));
    }

    static class PageButton extends GTButtonElement {

        PageButton(int x, int y, int width) {
            super(x, y, width, ROW_HEIGHT);
            getLayout().paddingAll(0);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawChildren(GUIContext context) {
            context.pose.pushPose();
            context.pose.translate(0, faceOffset(), 0);
            super.drawChildren(context);
            context.pose.popPose();
        }
    }
}
