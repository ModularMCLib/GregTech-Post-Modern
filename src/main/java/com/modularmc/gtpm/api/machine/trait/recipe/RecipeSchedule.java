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
    private long vacancies;
    private int assigned;
    private int reusable;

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

    /** Reserve capacity and power once, counting paid jobs above a lowered limit as occupied. */
    public boolean beginDispatch() {
        vacancies = limit;
        reusable = 0;
        long budget = owner.getRLMachine().getRecipePowerBudget();
        for (int i = 0; i < jobs.size(); i++) {
            var job = jobs.get(i);
            if (!job.isActive()) {
                if (i < limit) reusable++;
                continue;
            }
            vacancies--;
            budget = Math.max(0, budget - job.reservedEUt());
        }
        if (vacancies <= 0) return false;
        running = true;
        availableEUt = budget;
        return true;
    }

    /** Called only after a match. Reuse a free job before allocating another. */
    public RecipeJob vacancy() {
        if (reusable == 0) {
            assigned = jobs.size();
            return new RecipeJob(owner);
        }
        int count = (int) Math.min(limit, jobs.size());
        assigned = next < count ? (int) next : 0;
        while (true) {
            var job = jobs.get(assigned);
            if (!job.isActive()) return job;
            if (++assigned == count) assigned = 0;
        }
    }

    /** Commit the selected slot only after the input debit succeeded. */
    public void assigned(RecipeJob job) {
        if (assigned == jobs.size()) {
            jobs.add(job);
            changed = true;
        } else {
            reusable--;
        }
        availableEUt -= job.reservedEUt();
        next = assigned + 1L;
        vacancies--;
    }

    public boolean hasVacancy() {
        return vacancies > 0;
    }

    public void endDispatch() {
        availableEUt = Long.MAX_VALUE;
        running = false;
    }

    /** The source may have disappeared while some paid jobs are still blocked on delivery. */
    private void trim() {
        int size = jobs.size();
        while (size > limit && !jobs.get(size - 1).isActive()) size--;
        if (size < jobs.size()) {
            jobs.removeElements(size, jobs.size());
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
            public boolean tracksChanges() {
                return true;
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
            SyncFieldData fields;
            if (context.readOnly()) fields = holder.getClientData(context.lookup());
            else if (!client) fields = holder.serializeToSaveFieldData(context.lookup());
            else if (full || holder.isFullSyncPending()) fields = holder.serializeFullClientSyncData(context.lookup());
            else fields = holder.getPendingChanges();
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
            if (fields == null) {
                if (i < jobs.size()) continue;
                throw new IllegalArgumentException("Missing recipe thread " + i);
            }
            if (i == jobs.size()) jobs.add(new RecipeJob(owner));
            jobs.get(i).getSyncDataHolder().deserializeFieldData(context.lookup(), fields, context.isClientSync(),
                    true, context.isClientFullSyncUpdate(), false);
        }
        return value;
    }
}
