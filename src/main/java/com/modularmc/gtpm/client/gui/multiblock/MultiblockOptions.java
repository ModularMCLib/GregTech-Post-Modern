package com.modularmc.gtpm.client.gui.multiblock;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternModuleDescriptor;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import java.util.function.ObjIntConsumer;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.*;

/** A scrollable column. All rows use the same insets, independent of the scrollbar's visibility. */
@NullMarked
public final class MultiblockOptions extends GTScrollerViewElement {

    private static final int SCROLL = 4;
    private final ObjectList<UIElement> controls = new ObjectArrayList<>();
    private final ObjectList<GTTextFieldElement> inputs = new ObjectArrayList<>();
    private int width;
    private int y;

    public MultiblockOptions() {
        getLayout().paddingAll(GAP);
        scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0).minScrollPixel(STEP).maxScrollPixel(STEP));
        viewPort(port -> {
            port.getLayout().paddingAll(0);
            port.getStyle().backgroundTexture(IGuiTexture.EMPTY);
        });
        verticalScroller(bar -> {
            bar.getLayout().width(SCROLL).gapRow(0);
            bar.headButton(button -> button.setDisplay(false));
            bar.tailButton(button -> button.setDisplay(false));
            bar.scrollContainer(track -> track.style(style -> style.backgroundTexture(GuiTextures.SLIDER_BACKGROUND)));
            bar.scrollBar(thumb -> thumb.buttonStyle(style -> style.baseTexture(GuiTextures.BUTTON)
                    .hoverTexture(GuiTextures.BUTTON).pressedTexture(GuiTextures.BUTTON)));
        });
    }

    public void begin(int panelWidth, boolean expanded) {
        clearAllScrollViewChildren();
        controls.clear();
        inputs.clear();
        startRows(panelWidth);
        getStyle().backgroundTexture(expanded ? new ColorRectTexture(0xb020252b) : GuiTextures.BACKGROUND_INVERSE);
    }

    /** Reposition existing inputs without losing their values or keyboard focus. */
    public void startRows(int panelWidth) {
        width = panelWidth - 2 * GAP - SCROLL - 2;
        y = 0;
    }

    public void finish(int x, int top, int height) {
        int contentHeight = Math.max(0, y - GAP);
        viewContainer.getLayout().width(width).height(contentHeight);
        UITemplate.setBounds(this, x, top, width + 2 * GAP + SCROLL + 2, height);
    }

    public void interactive(boolean ready) {
        controls.forEach(element -> element.setActive(ready));
    }

    public boolean hasError() {
        return inputs.stream().anyMatch(GTTextFieldElement::isError);
    }

    public boolean editing() {
        return inputs.stream().anyMatch(GTTextFieldElement::isFocused);
    }

    public int rowWidth() {
        return width;
    }

    public int nextRow(int height) {
        int top = y;
        y += height + GAP;
        return top;
    }

    public GTLabelElement caption(Component value) {
        var title = label(0, y, width, value).setFontSize(8).setTextColor(0xffffffff).setTextShadow(true);
        addScrollViewChild(title);
        y += 12;
        return title;
    }

    public GTButtonElement row(Component value, Runnable click) {
        var button = action(0, nextRow(ROW), width, value, click);
        addScrollViewChild(button);
        controls.add(button);
        return button;
    }

    public void casings(boolean enabled, Runnable click) {
        toggle(text("casings"), enabled, click).getStyle().tooltips(text("casings_hint"));
    }

    public GTButtonElement toggle(Component name, boolean enabled, Runnable click) {
        var control = row(text("toggle", name, text(enabled ? "on" : "off")), click);
        selected(control, enabled);
        return control;
    }

    public void pair(Component first, Component second, boolean rightSelected, Runnable change, boolean locked) {
        int top = nextRow(ROW);
        int half = (width - 2) / 2;
        var left = action(0, top, half, first, change);
        var right = action(half + 2, top, width - half - 2, second, change);
        selected(left, !rightSelected);
        selected(right, rightSelected);
        addScrollViewChildren(left, right);
        left.setActive(rightSelected && !locked);
        right.setActive(!rightSelected && !locked);
        if (!locked) controls.add(rightSelected ? left : right);
    }

    public void step(Component value, Runnable previous, Runnable next, boolean canGoBack, boolean canGoForward) {
        int top = nextRow(ROW);
        var name = label(ROW + 2, top + 3, width - 2 * (ROW + 2), value).setFontSize(8)
                .setTextAlignHorizontal(Horizontal.CENTER).setTextColor(0xffffffff).setTextShadow(true);
        addScrollViewChild(name);
        stepButton(0, top, GuiTextures.group(GuiTextures.VANILLA_BUTTON, GuiTextures.BUTTON_LEFT), previous, canGoBack,
                value);
        stepButton(width - ROW, top, GuiTextures.group(GuiTextures.VANILLA_BUTTON, GuiTextures.BUTTON_RIGHT), next,
                canGoForward, value);
    }

    private void stepButton(int x, int top, IGuiTexture texture, Runnable move, boolean enabled, Component tip) {
        if (!enabled) return;
        var button = action(x, top, ROW, Component.empty(), move);
        button.noText().setButtonTexture(texture);
        button.getStyle().tooltips(tip);
        addScrollViewChild(button);
        controls.add(button);
    }

    private void number(Component name, int value, int min, int max, IntUnaryOperator decrement,
                        IntUnaryOperator increment, IntConsumer inputChanged, Runnable editing) {
        var range = text("repeat_range", min, max);
        caption(name).getStyle().tooltips(name, range);
        int top = nextRow(ROW);
        class NumberInput extends GTTextFieldElement {

            NumberInput() {
                super(ROW + 2, top, width - 2 * (ROW + 2), ROW);
            }

            @Override
            protected void onRawTextUpdate() {
                super.onRawTextUpdate();
                editing.run();
            }

            void move(IntUnaryOperator step) {
                if (!isActive() || isError()) return;
                int current = Integer.parseInt(getText());
                int result = step.applyAsInt(current);
                if (current != result) setRawText(Integer.toString(result));
            }

            @Override
            protected void onMouseWheel(UIEvent event) {
                if (isFocused() && isEditable() && event.deltaY != 0) {
                    move(event.deltaY > 0 ? increment : decrement);
                    event.stopPropagation();
                }
            }
        }
        var input = new NumberInput();
        input.setNumbersOnlyInt(min, max);
        input.setText(Integer.toString(value), false);
        input.setTextResponder(raw -> inputChanged.accept(Integer.parseInt(raw)));
        styleInput(input);
        input.getStyle().tooltips(name, range);
        inputs.add(input);
        controls.add(input);
        addScrollViewChild(input);
        stepButton(0, top, GuiTextures.BUTTON_INT_CIRCUIT_MINUS, () -> input.move(decrement), true, range);
        stepButton(width - ROW, top, GuiTextures.BUTTON_INT_CIRCUIT_PLUS, () -> input.move(increment), true, range);
    }

    public record Dimension(int index, PatternAxis axis) {}

    /** Resolve steps in repetition space so a two-block section is never stuck between attainable sizes. */
    public void parameters(MultiBlockPattern pattern, int[] repetitions, Object2ObjectMap<String, String> choices,
                           Reference2IntMap<PatternAxis> pending, ObjIntConsumer<Dimension> resize,
                           BiConsumer<String, String> choose, Runnable editing) {
        var axes = pattern.getSourceDefinition().getAxes();
        int[] sizes = pattern.getDimensions(repetitions, choices);
        for (var repeat : pattern.getRepeatDescriptors()) {
            if (repeat.minimum() == repeat.maximum()) continue;
            int index = repeat.index();
            int ordinal = repeat.axis().ordinal();
            var axis = PatternAxis.of(switch (repeat.axis()) {
                case DEPTH -> axes.getDepth();
                case HEIGHT -> axes.getHeight();
                case WIDTH -> axes.getWidth();
            });
            int[] bounds = repetitions.clone();
            IntUnaryOperator sizeAt = amount -> {
                bounds[index] = amount;
                return pattern.getDimensions(bounds, choices)[ordinal];
            };
            int min = sizeAt.applyAsInt(repeat.minimum());
            int max = sizeAt.applyAsInt(repeat.maximum());
            if (min == max) continue;
            var dimension = new Dimension(index, axis);
            IntUnaryOperator count = value -> pattern.resizeLayout(repetitions, choices, index, value)[index];
            number(text("axis." + axis.name().toLowerCase(Locale.ROOT)), pending.getOrDefault(axis, sizes[ordinal]),
                    min, max, value -> sizeAt.applyAsInt(Math.max(repeat.minimum(), count.applyAsInt(value) - 1)),
                    value -> sizeAt.applyAsInt(Math.clamp((long) count.applyAsInt(value) + 1,
                            repeat.minimum(), repeat.maximum())),
                    value -> resize.accept(dimension, value), editing);
        }
        var measurements = pattern.getMeasurementValues(choices);
        for (var measurement : pattern.getMeasurements()) {
            String parameter = measurement.getParameter();
            int value = measurements.getInt(parameter);
            int min = measurement.getMinimum();
            int max = measurement.getMaximum();
            var title = parameter.equals(measurement.getDirection().name().toLowerCase(Locale.ROOT)) ?
                    text("measure." + parameter) : Component.literal(parameter);
            var range = text("repeat_range", min, max);
            int top = nextRow(ROW);
            int split = width - 54;
            var name = label(0, top + 3, split - 2, title).setFontSize(8).setTextColor(0xffffffff).setTextShadow(true);
            name.getStyle().tooltips(title, range);
            var number = label(split + ROW, top + 3, 22, Component.literal(Integer.toString(value)))
                    .setFontSize(8).setTextColor(0xffffffff).setTextShadow(true)
                    .setTextAlignHorizontal(Horizontal.CENTER);
            number.getStyle().tooltips(title, range);
            addScrollViewChildren(name, number);
            stepButton(split, top, GuiTextures.BUTTON_INT_CIRCUIT_MINUS,
                    () -> choose.accept("@measure:" + parameter, Integer.toString(value - 1)),
                    value > min, range);
            stepButton(width - ROW, top, GuiTextures.BUTTON_INT_CIRCUIT_PLUS,
                    () -> choose.accept("@measure:" + parameter, Integer.toString(value + 1)),
                    value < max, range);
        }
        for (var choice : pattern.getChoiceDescriptors()) {
            var values = choice.alternatives();
            int index = values.indexOf(choices.getOrDefault(choice.path(), values.getFirst()));
            caption(text("variant_index", index + 1, values.size())).getStyle()
                    .tooltips(Component.literal(choice.id()));
            step(Component.literal(values.get(index)), () -> choose.accept(choice.path(), values.get(index - 1)),
                    () -> choose.accept(choice.path(), values.get(index + 1)), index > 0, index + 1 < values.size());
        }
        for (var instance : pattern.expandLayout(repetitions, choices).getModuleChoices()) {
            var descriptor = instance.getDescriptor();
            var name = Component.literal(descriptor.getId());
            if (descriptor.getKind() == PatternModuleDescriptor.Kind.OPTIONAL) {
                boolean present = instance.getSelection().equals("present");
                toggle(name, present, () -> choose.accept(instance.getPath(), present ? "absent" : "present"));
                continue;
            }
            var candidates = descriptor.getCandidates();
            int index = candidates.indexOf(instance.getSelection());
            caption(name);
            step(Component.literal(instance.getSelection()),
                    () -> choose.accept(instance.getPath(), candidates.get(index - 1)),
                    () -> choose.accept(instance.getPath(), candidates.get(index + 1)), index > 0,
                    index + 1 < candidates.size());
        }
    }
}
