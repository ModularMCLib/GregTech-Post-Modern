package com.modularmc.gtpm.integration.jade.recipe;

import com.modularmc.gtpm.api.machine.trait.recipe.ThreadedRecipeLogic;
import com.modularmc.gtpm.api.recipe.delivery.RecipeProducts;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;

/** Groups only synchronized jobs whose product identities and progress agree. */
@NullMarked
public final class ThreadProgress {

    private final ObjectArrayList<Bar> bars = new ObjectArrayList<>();

    /** Reuse the small bar array across frames. The result is valid only until the next call on the client thread. */
    public ObjectList<Bar> bars(ThreadedRecipeLogic logic) {
        int used = 0;
        for (long i = 0, n = logic.threadCount(); i < n; i++) {
            var job = logic.thread(i);
            var output = job.displayedProducts();
            if (output == null) continue;
            int progress = job.getProgress();
            int duration = job.getMaxProgress();
            int index = 0;
            while (index < used && !bars.get(index).accepts(output, progress, duration)) index++;
            if (index == used) {
                if (used == bars.size()) bars.add(new Bar(output));
                bars.get(used++).begin(output, progress, duration);
            }
            bars.get(index).include(i + 1, progress, job.isWaiting(), job.isSuspend());
        }
        if (used < bars.size()) bars.removeElements(used, bars.size());
        return bars;
    }

    /** The entire group must fit in one tick. Comparing only adjacent jobs would merge 10, 11 and 12. */
    public static final class Bar {

        private RecipeProducts output;
        private final StringBuilder labels = new StringBuilder();
        @Getter
        private int progress;
        private int latest;
        @Getter
        private int duration;
        @Getter
        private boolean waiting;
        @Getter
        private boolean suspended;

        private Bar(RecipeProducts output) {
            this.output = output;
        }

        private void begin(RecipeProducts output, int progress, int duration) {
            this.output = output;
            this.duration = duration;
            this.progress = latest = progress;
            waiting = suspended = false;
            labels.setLength(0);
        }

        private boolean accepts(RecipeProducts other, int tick, int length) {
            return duration == length && Math.max(latest, tick) - Math.min(progress, tick) <= 1 &&
                    output.sameResources(other);
        }

        private void include(long number, int tick, boolean waiting, boolean suspended) {
            if (!labels.isEmpty()) labels.append(' ');
            labels.append('#').append(number);
            progress = Math.min(progress, tick);
            latest = Math.max(latest, tick);
            this.waiting |= waiting;
            this.suspended |= suspended;
        }

        public String labels() {
            return labels.toString();
        }
    }
}
