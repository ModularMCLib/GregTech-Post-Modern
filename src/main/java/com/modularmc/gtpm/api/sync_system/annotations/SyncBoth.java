package com.modularmc.gtpm.api.sync_system.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Sends the server value to clients and accepts client menu updates under the same field key.
 * The field must satisfy the write contract of {@link SyncToServer}. Use this annotation alone
 * for both directions. A {@link ServerFieldNormalizer} can constrain incoming values.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface SyncBoth {}
