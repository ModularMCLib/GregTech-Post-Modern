package com.modularmc.gtpm.integration.xei;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * A client-side editor that accepts recipe identities from JEI or EMI without transferring ingredients.
 * Resolve it from the active menu for each operation. Hidden, replaced and detached editors are invalid.
 */
public interface RecipeIdTransferTarget {

    /** Checks the current selection without changing the UI or sending a packet. */
    boolean acceptsTransfer();

    /** Requests an authoritative update of the selected slot. Returns false if it is no longer editable. */
    boolean transfer(ResourceLocation id);

    /** Finds the frontmost visible editor under this opening's root, or null when there is none. */
    static @Nullable RecipeIdTransferTarget find(UIElement element) {
        if (!element.isVisible() || !element.isActive() || !element.isDisplayed()) return null;
        if (element instanceof RecipeIdTransferTarget target) return target;
        var children = element.getChildren();
        for (int i = children.size() - 1; i >= 0; i--) {
            var target = find(children.get(i));
            if (target != null) return target;
        }
        return null;
    }
}
