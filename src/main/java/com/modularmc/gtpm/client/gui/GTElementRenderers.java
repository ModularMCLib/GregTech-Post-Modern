package com.modularmc.gtpm.client.gui;

import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTProgressBarElement;
import com.modularmc.gtpm.api.gui.element.GTSceneElement;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.UIElementRenderer;
import com.lowdragmc.lowdraglib2.gui.ui.UIElementRendererRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext;

import org.jspecify.annotations.NullMarked;

/** Connects GT content to LDLib2's client renderers during client setup. */
@NullMarked
public final class GTElementRenderers {

    private GTElementRenderers() {}

    public static void register() {
        // These controls own their complete fill and overlay order.
        UIElementRendererRegistry.register(GTFluidSlotElement.class, UIElementRendererRegistry.defaultRenderer());
        UIElementRendererRegistry.register(GTProgressBarElement.class, UIElementRendererRegistry.defaultRenderer());
        registerOverlay(GTButtonElement.class);
        registerOverlay(GTItemSlotElement.class);
        UIElementRendererRegistry.register(GTSceneElement.class, new UIElementRenderer<>() {

            @Override
            public void drawBackgroundAdditional(GTSceneElement scene, IGUIContext context) {
                // Apply camera and hover changes before LDLib2 submits its picture-in-picture state.
                UIElementRenderer.super.drawBackgroundAdditional(scene, context);
                if (context instanceof GUIContext) {
                    UIElementRendererRegistry.findParentRendererByType(GTSceneElement.class)
                            .drawBackgroundAdditional(scene, context);
                }
            }
        });
    }

    private static <T extends UIElement> void registerOverlay(Class<T> type) {
        UIElementRendererRegistry.register(type, new UIElementRenderer<>() {

            @Override
            public void drawBackgroundAdditional(T element, IGUIContext context) {
                if (context instanceof GUIContext) {
                    UIElementRendererRegistry.findParentRendererByType(type).drawBackgroundAdditional(element, context);
                }
                UIElementRenderer.super.drawBackgroundAdditional(element, context);
            }
        });
    }
}
