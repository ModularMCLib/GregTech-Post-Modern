package com.modularmc.gtpm.api.sync_system.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Allows the active client menu to submit a value to the server. Use a writable instance field or an
 * initialized mutable container that supports in-place updates. Use {@link SyncBoth} when the client
 * needs the authoritative value back.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface SyncToServer {}
