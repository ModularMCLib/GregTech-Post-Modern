package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.Nullable;

import java.util.function.IntBinaryOperator;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Runtime-bound LDLib2 integer input facade for GTM pixel-positioned numeric controls.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@TransVariants(keyPrefix = "gui.widget",
               value = {
                       @Variant(id = "incrementButton.default_tooltip",
                                source = "Hold Shift, Ctrl or both to change the amount",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "按住Shift，Ctrl键或同时按住这两个键来改变数量")),
                       @Variant(id = "recipeProgressWidget.default_tooltip",
                                source = "Show Recipes",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "查看配方")),
               })
public class GTIntInputElement extends UIElement {

    private static final int STEP_REGULAR = 1;
    private static final int STEP_SHIFT = 8;
    private static final int STEP_CTRL = 64;
    private static final int STEP_CTRL_SHIFT = 512;

    private final IntSupplier valueSupplier;
    private final IntConsumer valueConsumer;
    private final GTTextFieldElement textField;

    @Nullable
    private IntBinaryOperator stepValue;

    private int min;
    private int max = Integer.MAX_VALUE;

    public GTIntInputElement(int x, int y, int width, int height, IntSupplier valueSupplier,
                             IntConsumer valueConsumer) {
        this.valueSupplier = valueSupplier;
        this.valueConsumer = valueConsumer;
        UITemplate.setBounds(this, x, y, width, height);

        int buttonWidth = Mth.clamp(width / 5, 15, 40);
        int textFieldWidth = width - 2 * buttonWidth - 4;

        addChild(GTButtonElement.numericStep(0, buttonWidth, height, "-", this::currentStep, event -> changeValue(-1)));
        this.textField = GTTextFieldElement.numeric(buttonWidth + 2, textFieldWidth, height, this::clampInput);
        updateTextFieldRange();
        textField.setTextResponder(this::onTextChanged);
        addChild(textField);
        addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            if (stepValue == null || event.target != textField || !textField.isEditable() || event.deltaY == 0) return;
            changeValue(event.deltaY > 0 ? 1 : -1);
            event.stopPropagation();
        }, true);
        addChild(GTButtonElement.numericStep(buttonWidth + textFieldWidth + 4, buttonWidth, height, "+",
                this::currentStep, event -> changeValue(1)));
        refreshText(false);
    }

    public GTIntInputElement useMachineInset() {
        textField.useMachineInset();
        return this;
    }

    public GTIntInputElement setFieldTooltip(Component tooltip) {
        textField.getStyle().tooltips(tooltip);
        return this;
    }

    /** Supplies the next value using the current value and signed step count. */
    public GTIntInputElement setStepValue(IntBinaryOperator stepValue) {
        this.stepValue = stepValue;
        return this;
    }

    public boolean isEditing() {
        return textField.isFocused();
    }

    public boolean hasInvalidInput() {
        return textField.isError();
    }

    public GTIntInputElement setMin(int min) {
        this.min = min;
        if (max < min) {
            max = min;
        }
        updateTextFieldRange();
        setValue(valueSupplier.getAsInt());
        return this;
    }

    public GTIntInputElement setMax(int max) {
        this.max = max;
        if (min > max) {
            min = max;
        }
        updateTextFieldRange();
        setValue(valueSupplier.getAsInt());
        return this;
    }

    public GTIntInputElement setValue(int value) {
        int clamped = clamp(value);
        if (clamped != valueSupplier.getAsInt()) {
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
        textField.setNumbersOnlyInt(min, max);
    }

    private void changeValue(int direction) {
        int current = valueSupplier.getAsInt();
        int step = currentStep() * direction;
        setValue(stepValue == null ? clamp((long) current + step) : stepValue.applyAsInt(current, step));
    }

    private int currentStep() {
        if (GTUtil.isCtrlDown()) {
            return GTUtil.isShiftDown() ? STEP_CTRL_SHIFT : STEP_CTRL;
        }
        return GTUtil.isShiftDown() ? STEP_SHIFT : STEP_REGULAR;
    }

    private void onTextChanged(String text) {
        try {
            setValue(Integer.parseInt(text));
        } catch (NumberFormatException e) {
            GTPM.LOGGER.error("Invalid GTM integer input value: {}", text, e);
        }
    }

    private long clampInput(long value) {
        // Keep a partial number editable, e.g. the first digit of 10 in a field ranging from 4 to 14.
        if (value > 0 && value < min && value <= max / 10) return value;
        return clamp(value);
    }

    private int clamp(long value) {
        return (int) Math.max(min, Math.min(max, value));
    }

    private int clamp(int value) {
        return Mth.clamp(value, min, max);
    }

    private void refreshText(boolean notify) {
        String value = Integer.toString(clamp(valueSupplier.getAsInt()));
        if (!value.equals(textField.getRawText())) {
            textField.setText(value, notify);
        }
    }
}
