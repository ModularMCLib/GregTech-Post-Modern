package com.modularmc.gtpm.api.sync_system.managed;

import org.jspecify.annotations.NullMarked;

/**
 * Directly owned storage whose contents can change without replacing the saved field.
 * The server binds it when the block entity joins a level, independently of gameplay callbacks.
 */
@NullMarked
public interface ManagedStorage {

    /** Replace the owner notification. Run it on the owning game thread after a committed change only. */
    void setChangeListener(Runnable listener);

    /** On the owner thread, can we skip rebuilding the encoding of an already empty inventory? */
    boolean isEmpty();
}
