package com.modularmc.gtpm.client.gui.multiblock.selection;

import net.minecraft.core.BlockPos;

import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** One preview's selection, in packed scene coordinates. The last selected block anchors contextual actions. */
@NullMarked
public final class PreviewSelection {

    public enum Mode {
        REPLACE,
        ADD,
        TOGGLE
    }

    private final LongLinkedOpenHashSet positions = new LongLinkedOpenHashSet();
    private final LongSet view = LongSets.unmodifiable(positions);
    private @Nullable SelectionVolume volume;

    public static long scenePosition(BlockPos relative) {
        return BlockPos.offset(relative.asLong(), 0, 64, 0);
    }

    public @Nullable SelectionVolume volume() {
        return volume;
    }

    public void copyFrom(PreviewSelection other) {
        select(other.positions(), Mode.REPLACE);
        volume = other.volume();
    }

    public LongSet positions() {
        return view;
    }

    public long primary() {
        return positions.lastLong();
    }

    public void clear() {
        volume = null;
        positions.clear();
    }

    public void retainVisible(LongList visible) {
        if (positions.isEmpty()) return;
        var retained = new LongLinkedOpenHashSet(positions.size());
        for (int i = 0; i < visible.size(); i++) {
            long pos = visible.getLong(i);
            if (positions.contains(pos)) retained.add(pos);
        }
        if (retained.size() < positions.size()) {
            positions.retainAll(retained);
            volume = null;
        }
    }

    public void select(LongCollection hits, Mode mode) {
        volume = null;
        if (mode == Mode.REPLACE) positions.clear();
        var iterator = hits.iterator();
        while (iterator.hasNext()) include(iterator.nextLong(), mode);
    }

    /** Right-click inside a group moves its anchor without losing the rest of the selection. */
    public void focus(long pos) {
        if (!positions.contains(pos)) clear();
        positions.addAndMoveToLast(pos);
    }

    private void include(long pos, Mode mode) {
        if (mode == Mode.TOGGLE && positions.remove(pos)) return;
        positions.addAndMoveToLast(pos);
    }

    /** Test actual scene coordinates, including the depth interval, only once on release. */
    public void box(SelectionVolume bounds, long anchor, LongList visible, Mode mode) {
        if (mode == Mode.REPLACE) positions.clear();
        for (int i = 0; i < visible.size(); i++) {
            long pos = visible.getLong(i);
            if (bounds.contains(pos)) include(pos, mode);
        }
        if (positions.contains(anchor)) positions.addAndMoveToLast(anchor);
        volume = mode == Mode.REPLACE && !positions.isEmpty() ? bounds : null;
    }
}
