package com.modularmc.gtpm.api.sync_system.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Calls a no-argument instance method on the client after a field changes. Declare the method alongside
 * its {@link SyncToClient} or {@link SyncBoth} fields and return {@code void}. One batch may change
 * several targets, so the callback must tolerate repeated calls.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface ClientFieldChangeListener {

    /**
     * The fields to listen for changes on.
     */
    String[] fieldName();
}
