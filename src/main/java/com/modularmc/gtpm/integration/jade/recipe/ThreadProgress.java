package com.modularmc.gtpm.integration.jade.recipe;

import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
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
    public ObjectList<Bar> bars(RecipeLogic logic) {
        int used = 0;
        for (long i = 0, n = logic.allocatedThreads(); i < n; i++) {
            var job = logic.thread(i);
            var output = job.displayedProducts();
            if (output == null) continue;
            long progress = job.getProgress();
            long duration = job.getDuration();
            boolean research = job.isResearch();
            int index = 0;
            while (index < used && !bars.get(index).accepts(output, progress, duration, research)) index++;
            if (index == used) {
                if (used == bars.size()) bars.add(new Bar(output));
                bars.get(used++).begin(output, progress, duration, research);
            }
            bars.get(index).include(i + 1, progress, job.isWaiting(), job.isSuspend());
        }
        if (used < bars.size()) bars.removeElements(used, bars.size());
        for (int index = 0; index < used; index++) bars.get(index).appendRange();
        return bars;
    }

    /** The entire group must fit in one tick. Comparing only adjacent jobs would merge 10, 11 and 12. */
    public static final class Bar {

        private RecipeProducts output;
        private final StringBuilder labels = new StringBuilder();
        private long first;
        private long last;
        @Getter
        private long progress;
        private long latest;
        @Getter
        private long duration;
        @Getter
        private boolean research;
        @Getter
        private boolean waiting;
        @Getter
        private boolean suspended;

        private Bar(RecipeProducts output) {
            this.output = output;
        }

        private void begin(RecipeProducts output, long progress, long duration, boolean research) {
            this.research = research;
            this.output = output;
            this.duration = duration;
            this.progress = latest = progress;
            waiting = suspended = false;
            labels.setLength(0);
            first = 0;
        }

        private boolean accepts(RecipeProducts other, long tick, long length, boolean computation) {
            return research == computation && duration == length &&
                    Math.max(latest, tick) - Math.min(progress, tick) <= 1 &&
                    output.sameResources(other);
        }

        private void include(long number, long tick, boolean waiting, boolean suspended) {
            if (first == 0) {
                first = number;
            } else if (number != last + 1) {
                appendRange();
                first = number;
            }
            last = number;
            progress = Math.min(progress, tick);
            latest = Math.max(latest, tick);
            this.waiting |= waiting;
            this.suspended |= suspended;
        }

        /** Keep short and nonconsecutive labels explicit. A full MAX hatch still fits on a single bar. */
        private void appendRange() {
            if (!labels.isEmpty()) labels.append(' ');
            labels.append('#').append(first);
            if (last - first >= 4) {
                labels.append("–#").append(last);
            } else {
                for (long id = first + 1; id <= last; id++) labels.append(" #").append(id);
            }
        }

        public String labels() {
            return labels.toString();
        }
    }
}
