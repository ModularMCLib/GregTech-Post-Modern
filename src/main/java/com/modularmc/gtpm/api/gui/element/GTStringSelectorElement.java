package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.ColorBorderTexture;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.lowdragmc.lowdraglib2.gui.texture.DynamicTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.SearchComponent;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.gui.ui.utils.UIElementProvider;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Runtime-bound LDLib2 string selector facade for GTM pixel-positioned list selection controls.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GTStringSelectorElement extends Selector<String> {

    private final Supplier<String> selectedSupplier;
    private String lastSelected;

    public GTStringSelectorElement(int x, int y, int width, int height, List<String> values,
                                   Supplier<String> selectedSupplier, Consumer<String> onChanged) {
        if (values.isEmpty()) {
            throw new IllegalArgumentException("String selector requires at least one value.");
        }
        this.selectedSupplier = selectedSupplier;
        this.lastSelected = selectedSupplier.get();
        setValue(lastSelected, false);
        styleSelector(this, this::createCandidateElement);
        setCandidates(List.copyOf(values));
        setOnValueChanged(onChanged);
        selectorStyle(style -> style
                .maxItemCount(5)
                .scrollerViewHeight(75)
                .closeAfterSelect(true));
        UITemplate.setBackgroundTexture(this, GuiTextures.BUTTON);
        UITemplate.setBounds(this, x, y, width, height);
        refreshSelected(true);
    }

    /** Applies the machine dropdown style at construction. The page supplies the closed face and row sizes. */
    public static <T> void styleSelector(Selector<T> selector, UIElementProvider<T> rows) {
        clearDefaultTextures(selector);
        clearDefaultTextures(selector.buttonIcon);
        var selection = new ColorBorderTexture(-1, MachineUIStyles.palette().selectionBorder());
        selector.selectorStyle(style -> style.focusOverlay(selection).showOverlay(false));
        selector.buttonIcon.getLayout().width(12).height(12);
        selector.buttonIcon.getStyle().backgroundTexture(GuiTextures.ICON_DOWN);
        styleDropdown(selector.dialog, selector.listView, selector.scrollerView);
        selector.setCandidateUIProvider(styledRows(rows, selector.preview, selector::getValue, selection));
    }

    static <T> void styleSearch(SearchComponent<T> search, UIElementProvider<T> rows) {
        clearDefaultTextures(search);
        clearDefaultTextures(search.textField);
        var palette = MachineUIStyles.palette();
        var selection = new ColorBorderTexture(-1, palette.selectionBorder());
        search.searchStyle(style -> style.focusOverlay(selection).showOverlay(false));
        UITemplate.setBackgroundTexture(search, GuiTextures.BACKGROUND_INVERSE);
        search.textField.getStyle().backgroundTexture(IGuiTexture.EMPTY);
        search.textField.getTextFieldStyle().focusOverlay(IGuiTexture.EMPTY).textShadow(false)
                .textColor(palette.textColor()).cursorColor(palette.textColor()).errorColor(palette.errorColor());
        styleDropdown(search.dialog, search.listView, search.scrollerView);
        search.setCandidateUIProvider(styledRows(rows, search.preview, search::getValue, selection));
    }

    private static void styleDropdown(UIElement dialog, UIElement list, ScrollerView view) {
        // Keep the frame outside both list modes so the viewport fits a whole number of rows.
        clearDefaultTextures(dialog);
        clearDefaultTextures(view.viewPort);
        dialog.getStyle().backgroundTexture(GuiTextures.BACKGROUND);
        dialog.getLayout().paddingAll(2);
        list.getLayout().paddingAll(0);
        view.viewPort.getStyle().backgroundTexture(IGuiTexture.EMPTY);
        view.viewPort.getLayout().paddingAll(0).minWidth(0).minHeight(0);
        view.scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL).horizontalScrollDisplay(ScrollDisplay.NEVER));
        GTScrollerViewElement.styleCompactVerticalScrollbar(view, null);
    }

    private static void clearDefaultTextures(UIElement element) {
        element.getStyleBag().removeCandidates(slot -> slot.origin() == StyleOrigin.DEFAULT &&
                (slot.property() == PropertyRegistry.BACKGROUND || slot.property() == PropertyRegistry.FOCUS_OVERLAY));
    }

    private static <T> UIElementProvider<T> styledRows(UIElementProvider<T> rows, UIElement preview,
                                                       Supplier<T> selected, IGuiTexture selection) {
        return value -> {
            UIElement row = rows.apply(value);
            row.getStyle().backgroundTexture(DynamicTexture.of(() -> {
                if (row.getParent() == preview) return IGuiTexture.EMPTY;
                if (row.isSelfOrChildHover()) return GuiTextures.HOVER_OVERLAY;
                return Objects.equals(value, selected.get()) ? selection : IGuiTexture.EMPTY;
            }));
            return row;
        };
    }

    @Override
    public void screenTick() {
        refreshSelected(false);
        super.screenTick();
    }

    private UIElement createCandidateElement(String value) {
        GTLabelElement label = new GTLabelElement(Component.literal(value));
        label.layout(layout -> {
            layout.widthPercent(100);
            layout.height(15);
        });
        label.usePaletteTextColor().textStyle(style -> style
                .textWrap(TextWrap.HIDE)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private void refreshSelected(boolean force) {
        String selected = selectedSupplier.get();
        if (force || !selected.equals(lastSelected)) {
            setSelected(selected, false);
            lastSelected = selected;
        }
    }
}
