package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.api.gui.slot.DynamicItemHandlerRoute;
import com.modularmc.gtpm.api.gui.slot.DynamicItemSlotBinding;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import org.jspecify.annotations.NullMarked;

/**
 * Item slot whose container interaction is enabled only after its dynamic binding is acknowledged.
 *
 * <p>
 * The element remains bound after it becomes a tombstone so its vanilla slot id is never reused.
 * </p>
 */
@NullMarked
public final class GTDynamicItemSlotElement extends GTItemSlotElement {

    private final DynamicItemHandlerRoute handlerRoute;
    private final int routeSlotIndex;
    private boolean protocolInteractionEnabled;

    /**
     * Creates a disabled slot for the supplied routed handler position.
     */
    public GTDynamicItemSlotElement(DynamicItemHandlerRoute handlerRoute, int slotIndex) {
        this.handlerRoute = handlerRoute;
        this.routeSlotIndex = slotIndex;
        bindResourceSlot(handlerRoute, slotIndex, this::isInteractionEnabled);
    }

    /**
     * Enables or disables every vanilla interaction path for this physical menu slot.
     */
    public GTDynamicItemSlotElement setInteractionEnabled(boolean interactionEnabled) {
        this.protocolInteractionEnabled = interactionEnabled;
        return this;
    }

    /**
     * Returns whether the acknowledged binding may currently participate in container interaction.
     */
    public boolean isInteractionEnabled() {
        if (!protocolInteractionEnabled) {
            return false;
        }
        UIElement element = this;
        while (element != null) {
            if (!element.isActive() || !element.isVisible() || !element.isDisplayed() ||
                    element.getStyle().opacity() <= 0) {
                return false;
            }
            element = element.getParent();
        }
        return true;
    }

    /** Returns whether this element's immutable UUID route matches one exact manifest range position. */
    boolean matchesBindingRoute(DynamicItemSlotBinding binding, int bindingOffset) {
        return handlerRoute.getTargetId().equals(binding.targetId()) &&
                handlerRoute.getTargetIncarnation().equals(binding.targetIncarnation()) &&
                handlerRoute.size() == binding.slotCount() && routeSlotIndex == bindingOffset;
    }
}
