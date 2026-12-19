package com.modularmc.gtpm.integration.jade.recipe;

import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.recipe.ThreadedRecipeLogic;
import com.modularmc.gtpm.api.recipe.delivery.RecipeProducts;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Caches only the displayed products of the last set of jobs requested by Jade. */
@NullMarked
public final class ThreadOutputTotals {

    private static final RecipeProducts EMPTY = RecipeProducts.sum(ObjectList.of());

    private final ObjectArrayList<RecipeProducts> products = new ObjectArrayList<>();
    private @Nullable RecipeProducts total;

    /** Progress grouping has no effect on quantities. Refresh the sum only when a displayed job changes. */
    public RecipeProducts total(RecipeLogic logic) {
        if (!(logic instanceof ThreadedRecipeLogic threads)) {
            var single = logic.displayedProducts();
            return single != null ? single : EMPTY;
        }
        boolean changed = false;
        int jobs = 0;
        for (long i = 0, n = threads.threadCount(); i < n; i++) {
            var output = threads.thread(i).displayedProducts();
            if (output == null) continue;
            if (jobs == products.size()) {
                products.add(output);
                changed = true;
            } else if (products.set(jobs, output) != output) {
                changed = true;
            }
            jobs++;
        }
        if (jobs < products.size()) {
            products.removeElements(jobs, products.size());
            changed = true;
        }
        if (changed || total == null) total = RecipeProducts.sum(products);
        return total;
    }
}
