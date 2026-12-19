package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;

public interface IRecipeHandler<K> extends IFilteredHandler<K> {

    /**
     * Comparator for entries that can be used in insertion logic
     */
    Comparator<IRecipeHandler<?>> ENTRY_COMPARATOR = (o1, o2) -> {
        // #1: Filter priority, like locked slots, first
        int prio = IFilteredHandler.PRIORITY_COMPARATOR.compare(o1, o2);
        if (prio != 0) return prio;
        // #2: Then use non-empty storage
        boolean empty1 = o1.getTotalContentAmount() <= 0;
        boolean empty2 = o2.getTotalContentAmount() <= 0;
        return Boolean.compare(empty1, empty2);
    };

    /**
     * matching or handling the given recipe.
     *
     * @param io       the IO type of this recipe. always be one of the {@link IO#IN} or {@link IO#OUT}
     * @param recipe   recipe.
     * @param left     left contents for to be handled.
     * @param simulate simulate.
     * @return left contents for continue handling by other proxies. <br>
     *         empty - nothing left. handling successful/finish.
     */
    @NotNull
    List<K> handleRecipeInner(IO io, GTRecipe recipe, List<K> left, boolean simulate);

    /**
     * container size, if it has one. otherwise -1.
     */
    default int getSize() {
        return -1;
    }

    @NotNull
    List<Object> getContents();

    double getTotalContentAmount();

    /**
     * Whether the content of same capability can only be handled distinct.
     */
    default boolean isDistinct() {
        return false;
    }

    /**
     * Returns {@code true} if this {@code IRecipeHandler} has content to be searched.
     * The main use of this is differentiating circuit inventories from item inventories
     *
     * @return {@code true} if this {@code IRecipeHandler} has content to be searched
     */
    default boolean shouldSearchContent() {
        return true;
    }

    RecipeCapability<K> getCapability();

    /**
     * Adapts resolved items or fluids to the sized API on the level thread. Each non-null entry is offered
     * once per port. The returned remainder includes any excess, even when the bounded request was accepted.
     * Borrows the recipe and entries. Simulation never changes storage. A shortage does not throw.
     */
    default List<Content> handleSized(IO io, GTRecipe recipe, List<Content> entries, boolean simulate) {
        var requests = new ObjectArrayList<>(entries.size());
        ObjectArrayList<Content> pending = null;
        for (var entry : entries) {
            if (entry.units == 1) {
                requests.add(entry.content);
            } else {
                requests.add(entry.withAmount(Integer.MAX_VALUE).content);
                if (pending == null) pending = new ObjectArrayList<>();
                pending.add(entry.withAmount(entry.amount() - Integer.MAX_VALUE));
            }
        }
        var left = handleRecipe(io, recipe, requests, simulate);
        if (!left.isEmpty()) {
            if (pending == null) pending = new ObjectArrayList<>(left.size());
            for (var resource : left) pending.add(new Content(resource, 1, 1, 0));
        }
        return pending == null ? List.of() : pending;
    }

    /**
     * Invoked on the owning level thread. The caller retains its request list. A handler may replace or remove
     * entries in its working list, but must treat shared ingredient values as read-only, including on simulation.
     * Entries come from the matching capability and the returned list contains the unhandled remainder.
     */
    @SuppressWarnings("unchecked") // The capability index couples this handler to the entry type.
    default @NotNull List<K> handleRecipe(IO io, GTRecipe recipe, List<?> left, boolean simulate) {
        return handleRecipeInner(io, recipe, new ObjectArrayList<>((List<K>) left), simulate);
    }
}
