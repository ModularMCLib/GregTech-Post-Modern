package com.modularmc.gtpm.integration.xei

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import net.minecraft.resources.ResourceLocation

/**
 * A client-side editor that accepts recipe identities from JEI or EMI without transferring ingredients.
 * Resolve it from the active menu for each operation. Hidden, replaced and detached editors are invalid.
 */
interface RecipeIdTransferTarget {
    /** Checks the current selection without changing the UI or sending a packet.  */
    fun acceptsTransfer(): Boolean

    /** Requests an authoritative update of the selected slot. Returns false if it is no longer editable.  */
    fun transfer(id: ResourceLocation): Boolean

    companion object {
        /** Finds the frontmost visible editor under this opening's root, or null when there is none.  */
        @JvmStatic
        fun find(element: UIElement): RecipeIdTransferTarget? {
            if (!element.isVisible() || !element.isActive() || !element.isDisplayed()) return null
            if (element is RecipeIdTransferTarget) return element
            val children = element.getChildren()
            for (i in children.indices.reversed()) {
                find(children[i])?.let { return it }
            }
            return null
        }
    }
}
