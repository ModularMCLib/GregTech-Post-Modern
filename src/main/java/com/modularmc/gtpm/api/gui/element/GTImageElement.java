package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.texture.GuiTextureMetadata;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NullMarked;
import org.w3c.dom.Element;

import java.util.function.BooleanSupplier;

/**
 * LDLib2 element for static GTM image metadata converted from legacy recipe UI definitions.
 */
@NullMarked
@LDLRegister(name = GTPM.MOD_ID + "-image", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTImageElement extends UIElement {

    private IGuiTexture texture = IGuiTexture.EMPTY;
    private @Nullable BooleanSupplier visibleSupplier;

    public GTImageElement() {}

    public GTImageElement(IGuiTexture texture) {
        setTexture(texture);
    }

    public GTImageElement(int x, int y, int width, int height, IGuiTexture texture) {
        this(texture);
        UITemplate.setBounds(this, x, y, width, height);
    }

    public GTImageElement setTexture(IGuiTexture texture) {
        this.texture = texture;
        return this;
    }

    public GTImageElement setVisibleSupplier(BooleanSupplier visibleSupplier) {
        this.visibleSupplier = visibleSupplier;
        setVisible(visibleSupplier.getAsBoolean());
        return this;
    }

    @Override
    public void loadXml(Element element) {
        if (element.hasAttribute("legacy-background")) {
            texture = GuiTextureMetadata.parseImageTexture(element.getAttribute("legacy-background"));
        }
        super.loadXml(element);
    }

    @Override
    public void screenTick() {
        if (visibleSupplier != null) {
            setVisible(visibleSupplier.getAsBoolean());
        }
        super.screenTick();
    }

    @Override
    public void drawBackgroundAdditional(IGUIContext guiContext) {
        super.drawBackgroundAdditional(guiContext);
        guiContext.drawTexture(texture, getPositionX(), getPositionY(), getSizeWidth(), getSizeHeight());
    }
}
