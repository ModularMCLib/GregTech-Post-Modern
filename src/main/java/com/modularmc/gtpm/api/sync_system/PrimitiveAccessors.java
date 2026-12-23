package com.modularmc.gtpm.api.sync_system;

import it.unimi.dsi.fastutil.ints.AbstractIntList;
import it.unimi.dsi.fastutil.objects.AbstractObject2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import org.jspecify.annotations.Nullable;

/** Keep the primitive fastutil signatures. Kotlin generates boxed bridges for Map.put, List.set and Entry.setValue. */
final class PrimitiveAccessors {

    private PrimitiveAccessors() {}

    abstract static class Counts extends AbstractObject2LongMap<@Nullable Object> {

        @Override
        public final long put(@Nullable Object key, long value) {
            return putLong(key, value);
        }

        protected abstract long putLong(@Nullable Object key, long value);
    }

    abstract static class Ints extends AbstractIntList {

        @Override
        public final int set(int index, int value) {
            return setInt(index, value);
        }

        protected abstract int setInt(int index, int value);
    }

    abstract static class Count implements Object2LongMap.Entry<@Nullable Object> {

        @Override
        public final long setValue(long value) {
            return setLong(value);
        }

        protected abstract long setLong(long value);
    }
}
