package com.modularmc.gtpm.client.gui.multiblock.selection;

import net.minecraft.core.BlockPos;

import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.NullMarked;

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

    public LongSet positions() {
        return view;
    }

    public long primary() {
        return positions.lastLong();
    }

    public void clear() {
        positions.clear();
    }

    public void retainVisible(LongList visible) {
        if (positions.isEmpty()) return;
        var retained = new LongLinkedOpenHashSet(positions.size());
        for (int i = 0; i < visible.size(); i++) {
            long pos = visible.getLong(i);
            if (positions.contains(pos)) retained.add(pos);
        }
        if (retained.size() < positions.size()) positions.retainAll(retained);
    }

    public void select(LongCollection hits, Mode mode) {
        if (mode == Mode.REPLACE) positions.clear();
        var iterator = hits.iterator();
        while (iterator.hasNext()) include(iterator.nextLong(), mode);
    }

    /** Right-click inside a group moves its anchor without losing the rest of the selection. */
    public void focus(long pos) {
        if (!positions.contains(pos)) positions.clear();
        positions.addAndMoveToLast(pos);
    }

    private void include(long pos, Mode mode) {
        if (mode == Mode.TOGGLE && positions.remove(pos)) return;
        positions.addAndMoveToLast(pos);
    }

    /** Top-left normalized viewport coordinates. A box selects projected centers on all currently visible layers. */
    public void box(Matrix4fc camera, LongList visible, float x0, float y0, float x1, float y1, Mode mode) {
        float left = 2 * Math.max(0, Math.min(x0, x1)) - 1;
        float right = 2 * Math.min(1, Math.max(x0, x1)) - 1;
        float bottom = 1 - 2 * Math.min(1, Math.max(y0, y1));
        float top = 1 - 2 * Math.max(0, Math.min(y0, y1));
        if (mode == Mode.REPLACE) positions.clear();
        var clip = new Vector4f();
        for (int i = 0; i < visible.size(); i++) {
            long pos = visible.getLong(i);
            camera.transform(BlockPos.getX(pos) + 0.5f, BlockPos.getY(pos) + 0.5f, BlockPos.getZ(pos) + 0.5f, 1, clip);
            if (clip.w <= 0 || Math.abs(clip.z) > clip.w) continue;
            if (clip.x >= left * clip.w && clip.x <= right * clip.w &&
                    clip.y >= bottom * clip.w && clip.y <= top * clip.w)
                include(pos, mode);
        }
    }
}
