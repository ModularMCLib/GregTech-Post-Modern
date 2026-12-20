package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.utils.MathUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Runtime-bound LDLib2 long input facade for GTM pixel-positioned numeric controls.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GTLongInputElement extends UIElement {

    private static final long STEP_REGULAR = 1L;
    private static final long STEP_SHIFT = 8L;
    private static final long STEP_CTRL = 64L;
    private static final long STEP_CTRL_SHIFT = 512L;

    private final LongSupplier valueSupplier;
    private final LongConsumer valueConsumer;
    private final GTTextFieldElement textField;

    private long min;
    private long max = Long.MAX_VALUE;

    public GTLongInputElement(int x, int y, int width, int height, LongSupplier valueSupplier,
                              LongConsumer valueConsumer) {
        this.valueSupplier = valueSupplier;
        this.valueConsumer = valueConsumer;
        UITemplate.setBounds(this, x, y, width, height);

        int buttonWidth = Mth.clamp(width / 5, 15, 40);
        int textFieldWidth = width - 2 * buttonWidth - 4;

        addChild(GTButtonElement.numericStep(0, buttonWidth, height, "-", this::currentStep, event -> changeValue(-1)));
        this.textField = GTTextFieldElement.numeric(buttonWidth + 2, textFieldWidth, height,
                value -> MathUtils.clamp(value, min, max));
        updateTextFieldRange();
        textField.setTextResponder(this::onTextChanged);
        addChild(textField);
        addChild(GTButtonElement.numericStep(buttonWidth + textFieldWidth + 4, buttonWidth, height, "+",
                this::currentStep, event -> changeValue(1)));
        refreshText(false);
    }

    /** Keep the range hint and show the full value when the edit box scrolls. */
    public GTLongInputElement showValueOnOverflow() {
        textField.addEventListener(UIEvents.HOVER_TOOLTIPS, event -> {
            if (textField.getFormattedLine().getB() > textField.getContentWidth()) {
                event.hoverTooltips = new HoverTooltips(textField.getStyle().tooltips().asList(), null, null, null)
                        .append(Component.literal(textField.getText()));
            }
        });
        return this;
    }

    public GTLongInputElement setMin(long min) {
        this.min = min;
        if (max < min) {
            max = min;
        }
        updateTextFieldRange();
        setValue(valueSupplier.getAsLong());
        return this;
    }

    public GTLongInputElement setMax(long max) {
        this.max = max;
        if (min > max) {
            min = max;
        }
        updateTextFieldRange();
        setValue(valueSupplier.getAsLong());
        return this;
    }

    public GTLongInputElement setValue(long value) {
        long clamped = MathUtils.clamp(value, min, max);
        if (clamped != valueSupplier.getAsLong()) {
            valueConsumer.accept(clamped);
        }
        refreshText(false);
        return this;
    }

    @Override
    public void screenTick() {
        super.screenTick();
        if (!textField.isFocused()) {
            refreshText(false);
        }
    }

    private void updateTextFieldRange() {
        textField.setNumbersOnlyLong(min, max);
    }

    private void changeValue(int direction) {
        setValue(addClamped(valueSupplier.getAsLong(), currentStep() * direction));
    }

    private long currentStep() {
        if (GTUtil.isCtrlDown()) {
            return GTUtil.isShiftDown() ? STEP_CTRL_SHIFT : STEP_CTRL;
        }
        return GTUtil.isShiftDown() ? STEP_SHIFT : STEP_REGULAR;
    }

    private void onTextChanged(String text) {
        try {
            setValue(Long.parseLong(text));
        } catch (NumberFormatException e) {
            GTPM.LOGGER.error("Invalid GTM long input value: {}", text, e);
        }
    }

    private long addClamped(long value, long delta) {
        if (delta > 0 && value > Long.MAX_VALUE - delta) {
            return max;
        }
        if (delta < 0 && value < Long.MIN_VALUE - delta) {
            return min;
        }
        return MathUtils.clamp(value + delta, min, max);
    }

    private void refreshText(boolean notify) {
        String value = Long.toString(MathUtils.clamp(valueSupplier.getAsLong(), min, max));
        if (!value.equals(textField.getText())) {
            textField.setText(value, notify);
        }
    }
}
