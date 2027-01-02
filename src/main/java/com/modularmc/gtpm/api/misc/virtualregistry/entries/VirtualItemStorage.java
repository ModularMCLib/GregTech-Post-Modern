package com.modularmc.gtpm.api.misc.virtualregistry.entries;

import com.modularmc.gtpm.api.misc.virtualregistry.EntryTypes;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEntry;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;

import lombok.Getter;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class VirtualItemStorage extends VirtualEntry {

    protected static final int DEFAULT_SLOT_AMOUNT = 1;

    @Getter
    @SaveField
    @SyncToClient
    private final CustomItemStackHandler handler;

    public VirtualItemStorage() {
        this(DEFAULT_SLOT_AMOUNT);
    }

    public VirtualItemStorage(int slots) {
        handler = new CustomItemStackHandler(slots);
    }

    @Override
    public EntryTypes<? extends VirtualEntry> getType() {
        return EntryTypes.ENDER_ITEM;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof VirtualItemStorage other)) return false;
        return other.handler == this.handler;
    }

    @Override
    public void copyFrom(VirtualEntry source) {
        super.copyFrom(source);
        handler.copyFrom(((VirtualItemStorage) source).handler);
    }

    @Override
    public boolean canRemove() {
        return super.canRemove() && isEmpty();
    }

    public boolean isEmpty() {
        return handler.isEmpty();
    }
}
