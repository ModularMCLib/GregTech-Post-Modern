package com.modularmc.gtpm.api.sync_system.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Persists an instance field with its holder. Use {@link ItemSave} for a machine's dropped item.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface SaveField {

    /**
     * Shared persistence and synchronization key. Defaults to the field name and must be unique
     * within each channel, including inherited fields.
     */
    String nbtKey() default "";
}
