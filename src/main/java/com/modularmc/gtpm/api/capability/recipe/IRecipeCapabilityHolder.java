package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.recipe.handler.RecipePorts;

import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Provides the live bindings used by recipe matching and execution on the owning thread. Machines and
 * temporary inventories expose the same queries without maintaining separate indices. Returned lists
 * are borrowed until the next rebind. Callers must not modify or retain them.
 */
@NullMarked
public interface IRecipeCapabilityHolder {

    /** Returns this holder's ports, including while unbound. */
    RecipePorts getRecipePorts();

    /** Whether any group has been bound since creation or the last invalidation. */
    default boolean hasCapabilityProxies() {
        return getRecipePorts().hasCapabilityProxies();
    }

    /** Returns groups in routing order, with bidirectional groups last for input and output queries. */
    default List<RecipeHandlerList> getCapabilitiesForIO(IO io) {
        return getRecipePorts().getCapabilitiesForIO(io);
    }

    /** Returns handlers for one capability in routing order, or an empty list if none are bound. */
    default List<IRecipeHandler<?>> getCapabilitiesFlat(IO io, RecipeCapability<?> cap) {
        return getRecipePorts().getCapabilitiesFlat(io, cap);
    }

    /** Adds a group during setup without installing change listeners. Use bind for live machine traits. */
    default void addHandlerList(RecipeHandlerList group) {
        getRecipePorts().addHandlerList(group);
    }
}
