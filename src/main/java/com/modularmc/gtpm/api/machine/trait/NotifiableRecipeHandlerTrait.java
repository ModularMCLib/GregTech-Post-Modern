package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.utils.ISubscription;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;

public abstract class NotifiableRecipeHandlerTrait<T> extends MachineTrait implements IRecipeHandlerTrait<T> {

    protected final ObjectArrayList<Runnable> listeners = new ObjectArrayList<>();
    private int transfers;
    private boolean changed;

    @SaveField
    @SyncToClient
    @Getter
    protected boolean isDistinct;

    public NotifiableRecipeHandlerTrait() {}

    public void setDistinct(boolean distinct) {
        isDistinct = distinct;
        syncDataHolder.markClientSyncFieldDirty("isDistinct");
    }

    @Override
    public ISubscription addChangedListener(Runnable listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /** Do not start another recipe in the middle of a multi-slot transfer. */
    protected final void beginTransfer() {
        transfers++;
    }

    protected final void endTransfer() {
        if (--transfers == 0 && changed) {
            changed = false;
            notifyListeners();
        }
    }

    public void notifyListeners() {
        if (transfers > 0) changed = true;
        else listeners.forEach(Runnable::run);
    }
}
