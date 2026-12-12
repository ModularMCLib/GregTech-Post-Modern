package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Cell;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongList;
import org.jspecify.annotations.NullMarked;

/** World-space outlines share the preview's depth buffer. Selection changes never recompile the block mesh. */
@NullMarked
public final class PreviewOutlines {

    private final LongList hatches = new LongArrayList();
    private final LongList removals = new LongArrayList();
    private final LongList conflicts = new LongArrayList();
    private final PoseStack pose = new PoseStack();

    public void clear() {
        hatches.clear();
        removals.clear();
        conflicts.clear();
    }

    public void add(long pos, Cell cell) {
        if (cell.conflict()) conflicts.add(pos);
        else if (cell.demolitionTarget()) removals.add(pos);
        else {
            for (var part : cell.contributions()) {
                if (part.hatchReplaceable()) {
                    hatches.add(pos);
                    break;
                }
            }
        }
    }

    public void draw(PreviewSelection selection, boolean ports) {
        if (selection.positions().isEmpty() && removals.isEmpty() && conflicts.isEmpty() &&
                (!ports || hatches.isEmpty()))
            return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var lines = buffers.getBuffer(RenderType.lines());
        if (ports) boxes(lines, hatches, 0x3edcff, 0.002);
        boxes(lines, removals, 0xff564b, 0.003);
        boxes(lines, conflicts, 0xff48cc, 0.003);
        if (!selection.positions().isEmpty()) {
            boxes(lines, selection.positions(), 0x54f79d, 0.009);
            box(lines, selection.primary(), 0xffca4f, 0.016);
        }
        buffers.endBatch(RenderType.lines());
    }

    private void boxes(VertexConsumer lines, LongCollection positions, int color, double offset) {
        var iterator = positions.iterator();
        while (iterator.hasNext()) box(lines, iterator.nextLong(), color, offset);
    }

    private void box(VertexConsumer lines, long pos, int color, double offset) {
        double x = BlockPos.getX(pos), y = BlockPos.getY(pos), z = BlockPos.getZ(pos);
        LevelRenderer.renderLineBox(pose, lines, x - offset, y - offset, z - offset,
                x + 1 + offset, y + 1 + offset, z + 1 + offset,
                (color >> 16) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
    }
}
