package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.UITemplate;

import com.lowdragmc.lowdraglib2.gui.ui.elements.Scene;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import org.jspecify.annotations.NullMarked;

/**
 * LDLib2 scene facade for GTM preview scenes.
 */
@NullMarked
@LDLRegister(name = GTPM.MOD_ID + "-scene", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTSceneElement extends Scene {

    public GTSceneElement() {}

    public GTSceneElement(int x, int y, int width, int height) {
        UITemplate.setBounds(this, x, y, width, height);
    }
}
