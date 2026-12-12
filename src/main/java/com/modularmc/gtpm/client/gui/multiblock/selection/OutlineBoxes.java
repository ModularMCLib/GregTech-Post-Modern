package com.modularmc.gtpm.client.gui.multiblock.selection;

import net.minecraft.core.BlockPos;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.jspecify.annotations.NullMarked;

/** Keep individual outlines on small builds. Coalesce large groups once, without enclosing any missing cells. */
@NullMarked
final class OutlineBoxes {

    private static final int GRID_LIMIT = 256;
    private final LongArrayList starts = new LongArrayList();
    private final LongArrayList ends = new LongArrayList();

    void clear() {
        starts.clear();
        ends.clear();
    }

    void add(long position) {
        if (!ends.isEmpty())
            throw new IllegalStateException("Clear the previous outline before collecting a new group");
        starts.add(position);
    }

    void set(LongCollection positions) {
        clear();
        starts.addAll(positions);
    }

    boolean isEmpty() {
        return starts.isEmpty();
    }

    void prepare() {
        if (starts.size() > GRID_LIMIT && ends.isEmpty()) merge();
    }

    int size() {
        return starts.size();
    }

    long min(int index) {
        return starts.getLong(index);
    }

    long max(int index) {
        return ends.isEmpty() ? starts.getLong(index) : ends.getLong(index);
    }

    private void merge() {
        var remaining = new LongOpenHashSet(starts);
        for (int i = 0; i < starts.size(); i++) {
            long pos = starts.getLong(i);
            if (!remaining.remove(pos)) continue;
            int x = BlockPos.getX(pos), y = BlockPos.getY(pos), z = BlockPos.getZ(pos);
            int left = x, right = x, front = z, back = z, bottom = y, top = y;
            while (takeX(remaining, left - 1, y, z)) left--;
            while (takeX(remaining, right + 1, y, z)) right++;
            while (take(remaining, y, left, right, front - 1, front - 1)) front--;
            while (take(remaining, y, left, right, back + 1, back + 1)) back++;
            while (take(remaining, bottom - 1, left, right, front, back)) bottom--;
            while (take(remaining, top + 1, left, right, front, back)) top++;
            // At most one box per input position, so only the consumed prefix is overwritten.
            starts.set(ends.size(), BlockPos.asLong(left, bottom, front));
            ends.add(BlockPos.asLong(right, top, back));
        }
        starts.size(ends.size());
    }

    private static boolean takeX(LongSet remaining, int x, int y, int z) {
        long pos = BlockPos.asLong(x, y, z);
        return BlockPos.getX(pos) == x && remaining.remove(pos);
    }

    private static boolean take(LongSet remaining, int y, int left, int right, int front, int back) {
        // A neighbour outside the packed coordinate range would wrap to the opposite edge.
        long corner = BlockPos.asLong(left, y, front);
        if (BlockPos.getY(corner) != y || BlockPos.getZ(corner) != front) return false;
        for (int z = front; z <= back; z++) {
            for (int x = left; x <= right; x++) {
                if (!remaining.contains(BlockPos.asLong(x, y, z))) return false;
            }
        }
        for (int z = front; z <= back; z++) {
            for (int x = left; x <= right; x++) remaining.remove(BlockPos.asLong(x, y, z));
        }
        return true;
    }
}
