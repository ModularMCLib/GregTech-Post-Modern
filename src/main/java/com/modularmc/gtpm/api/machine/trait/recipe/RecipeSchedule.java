package com.modularmc.gtpm.api.machine.trait.recipe;

import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.WorkLogic.Status;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;

import net.minecraft.resources.ResourceLocation;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Additional jobs on the controller's tick. Slot zero always refers to the owner's existing job.
 * Only admitted jobs need storage. Shrinking the limit never shifts a live job to a different index.
 */
@NullMarked
public final class RecipeSchedule {

    private final RecipeLogic owner;
    private final ObjectArrayList<RecipeJob> jobs = new ObjectArrayList<>(2);
    private long limit;
    private long next;
    private long availableEUt = Long.MAX_VALUE;
    private boolean running;
    private boolean changed;
    private @Nullable RecipeJob spare;

    public RecipeSchedule(RecipeLogic owner, RecipeJob first, long limit) {
        this.owner = owner;
        jobs.add(first);
        this.limit = limit;
    }

    public long size() {
        return jobs.size();
    }

    public RecipeJob job(long index) {
        return jobs.get(Math.toIntExact(index));
    }

    public long limit() {
        return limit;
    }

    public void limit(long value) {
        if (limit != value) {
            limit = value;
            changed = true;
            trim();
        }
    }

    public boolean running() {
        return running;
    }

    public long availableEUt() {
        return availableEUt;
    }

    public boolean contains(GTRecipe recipe) {
        for (int i = 0; i < jobs.size(); i++) {
            var job = jobs.get(i);
            if (job.isActive() && job.matches(recipe)) return true;
        }
        return false;
    }

    /** Advance before admitting new jobs, so none can run twice in the same tick. */
    public void advance() {
        running = true;
        try {
            for (int i = 0; i < jobs.size(); i++) {
                var job = jobs.get(i);
                if (job.isActive() && !job.isSuspend()) owner.advance(job);
            }
        } finally {
            running = false;
        }
        trim();
    }

    /** Fill existing vacancies first, then grow one slot per successful start. */
    public boolean admit(@Nullable GTRecipe requested, boolean prepared) {
        long count = Math.min(limit, jobs.size());
        long index = next < count ? next : 0;
        boolean admitted = false;
        long free = limit;
        boolean budgetReady = false;
        running = true;
        try {
            for (long attempted = 0; attempted < limit; attempted++) {
                boolean grow = attempted >= count;
                if (grow) {
                    index = jobs.size();
                    if (spare == null) spare = new RecipeJob(owner);
                }
                var candidate = grow ? spare : job(index);
                long slot = index;
                index = index + 1 == count ? 0 : index + 1;
                if (candidate.isActive() || candidate.isSuspend()) continue;
                if (!budgetReady) {
                    long budget = owner.getRLMachine().getRecipePowerBudget();
                    for (int i = 0; i < jobs.size(); i++) {
                        var job = jobs.get(i);
                        if (!job.isActive()) continue;
                        free--;
                        budget = Math.max(0, budget - job.reservedEUt());
                    }
                    // An older job above the new limit still consumes a slot until its final delivery.
                    if (free <= 0) break;
                    availableEUt = budget;
                    budgetReady = true;
                }

                // Every free slot sees the same inventory, remaining power and occupied recipe IDs.
                if (!owner.start(candidate, requested, prepared)) break;
                if (grow) {
                    jobs.add(candidate);
                    spare = null;
                    changed = true;
                }
                availableEUt -= candidate.reservedEUt();
                next = slot + 1;
                admitted = true;
                if (--free == 0 || requested != null || owner.isSuspendAfterFinish()) break;
            }
        } finally {
            running = false;
            availableEUt = Long.MAX_VALUE;
        }
        return admitted;
    }

    /** The source may have disappeared while some paid jobs are still blocked on delivery. */
    private void trim() {
        int size = jobs.size();
        while (size > limit && !jobs.get(size - 1).isActive()) size--;
        if (size < jobs.size()) {
            jobs.removeElements(size, jobs.size());
            jobs.trim();
            changed = true;
        }
    }

    public RecipeJob focus() {
        RecipeJob selected = jobs.getFirst();
        for (int i = 0; i < jobs.size(); i++) {
            var job = jobs.get(i);
            if (job.isWorking()) return job;
            if (job.isWaiting() || !selected.isActive() && job.isActive()) selected = job;
        }
        return selected;
    }

    public void interrupt() {
        running = true;
        try {
            for (int i = 0; i < jobs.size(); i++) {
                var job = jobs.get(i);
                if (job.isActive()) owner.interrupt(job);
            }
        } finally {
            running = false;
        }
        trim();
    }

    public void resume() {
        for (int i = 0; i < jobs.size(); i++) {
            var job = jobs.get(i);
            if (job.isSuspend() && !job.isUncertainDelivery()) {
                job.setStatus(job.isActive() ? Status.WORKING : Status.IDLE);
            }
        }
    }

    private static final ResourceLocation LIMIT = SyncFieldData.key("limit");
    private static final ResourceLocation COUNT = SyncFieldData.key("count");
    private static final ResourceLocation NEXT = SyncFieldData.key("next");

    // Index child deltas by slot, outside the machine's fixed trait and RPC lists.
    static {
        FieldCodecs.registerContextual(RecipeSchedule.class, new ContextualFieldCodec<RecipeSchedule>() {

            @Override
            public Codec<RecipeSchedule> codec(Context<RecipeSchedule> context) {
                return SyncFieldData.CODEC.xmap(data -> read(context, data), value -> value.write(context));
            }

            @Override
            public boolean shouldSyncField(RecipeSchedule value, Context<RecipeSchedule> context, boolean fullSync,
                                           boolean manuallyDirty) {
                boolean dirty = value.changed;
                for (int i = 1; i < value.jobs.size(); i++) {
                    dirty |= value.jobs.get(i).getSyncDataHolder().scanAndMarkChanges(context.lookup());
                }
                return dirty;
            }
        });
    }

    private SyncFieldData write(ContextualFieldCodec.Context<RecipeSchedule> context) {
        boolean client = context.isClientSync();
        boolean full = context.isClientFullSyncUpdate();
        var data = SyncFieldData.builder().put(LIMIT, limit).put(COUNT, jobs.size());
        if (!client) data.put(NEXT, next);
        for (int i = 1; i < jobs.size(); i++) {
            var holder = jobs.get(i).getSyncDataHolder();
            var fields = context.readOnly() ? holder.getClientData(context.lookup()) :
                    holder.serializeToFieldData(context.lookup(), client, full);
            if (!fields.isEmpty()) data.put(SyncFieldData.key(Integer.toString(i)), fields);
        }
        if (client && !context.readOnly()) changed = false;
        return data.build();
    }

    private static RecipeSchedule read(ContextualFieldCodec.Context<RecipeSchedule> context, SyncFieldData data) {
        var owner = (RecipeLogic) context.holder();
        long limit = data.read(LIMIT, Codec.LONG);
        int count = data.read(COUNT, Codec.INT);
        RecipeSchedule value = context.currentValue();
        if (value == null || !context.isClientSync() || context.isClientFullSyncUpdate()) {
            value = new RecipeSchedule(owner, owner.thread(0), limit);
        }
        var jobs = value.jobs;
        if (limit < 1 || count < 1 || count - jobs.size() > data.fields().size() - 2) {
            throw new IllegalArgumentException("Invalid recipe thread count " + count);
        }
        value.limit = limit;
        if (!context.isClientSync()) value.next = data.read(NEXT, Codec.LONG);
        if (count < jobs.size()) jobs.removeElements(count, jobs.size());
        for (int i = 1; i < count; i++) {
            var fields = data.read(SyncFieldData.key(Integer.toString(i)), SyncFieldData.CODEC);
            if (fields == null && i < jobs.size()) continue;
            if (i == jobs.size()) jobs.add(new RecipeJob(owner));
            jobs.get(i).getSyncDataHolder().deserializeFieldData(context.lookup(), fields, context.isClientSync(),
                    true, context.isClientFullSyncUpdate(), false);
        }
        return value;
    }
}
