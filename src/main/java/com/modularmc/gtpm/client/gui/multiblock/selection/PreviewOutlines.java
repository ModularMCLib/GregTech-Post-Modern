package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Cell;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.LongCollection;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** World-space outlines share the preview's depth buffer. Selection changes never recompile the block mesh. */
@NullMarked
public final class PreviewOutlines {

    private final OutlineBoxes selected = new OutlineBoxes();
    private final OutlineBoxes linked = new OutlineBoxes();
    private final OutlineBoxes hatches = new OutlineBoxes();
    private final OutlineBoxes removals = new OutlineBoxes();
    private final OutlineBoxes conflicts = new OutlineBoxes();
    private final PoseStack pose = new PoseStack();

    public void clear() {
        selected.clear();
        linked.clear();
        hatches.clear();
        removals.clear();
        conflicts.clear();
    }

    public void select(LongCollection positions) {
        selected.set(positions);
        linked.clear();
    }

    public void link(long pos) {
        linked.add(pos);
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

    public void draw(PreviewSelection selection, boolean ports, @Nullable SelectionVolume dragging,
                     PreviewSelection.Mode mode) {
        if (dragging == null && selection.positions().isEmpty() && removals.isEmpty() && conflicts.isEmpty() &&
                (!ports || hatches.isEmpty()))
            return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var volume = dragging == null ? selection.volume() : dragging;
        int color = dragging == null ? 0x54f79d : switch (mode) {
            case REPLACE -> 0x54f79d;
            case ADD -> 0x4bbaff;
            case TOGGLE -> 0xffa047;
        };
        float red = (color >> 16) / 255f;
        float green = (color >> 8 & 255) / 255f;
        float blue = (color & 255) / 255f;
        if (volume != null) {
            var fill = buffers.getBuffer(RenderType.debugFilledBox());
            var min = volume.min();
            var max = volume.max();
            LevelRenderer.addChainedFilledBoxVertices(pose, fill,
                    min.getX() - 0.012, min.getY() - 0.012, min.getZ() - 0.012,
                    max.getX() + 1.012, max.getY() + 1.012, max.getZ() + 1.012, red, green, blue,
                    dragging == null ? 0.09f : 0.24f);
            buffers.endBatch(RenderType.debugFilledBox());
        }
        var lines = buffers.getBuffer(RenderType.lines());
        if (ports) boxes(lines, hatches, 0x3edcff, 0.002);
        boxes(lines, removals, 0xff564b, 0.003);
        boxes(lines, conflicts, 0xff48cc, 0.003);
        if (!selection.positions().isEmpty()) {
            boxes(lines, linked, 0xc28aff, 0.008);
            boxes(lines, selected, 0x54f79d, 0.009);
            box(lines, selection.primary(), selection.primary(), 0xffca4f, 0.016);
        }
        if (volume != null) {
            var min = volume.min();
            var max = volume.max();
            LevelRenderer.renderLineBox(pose, lines, min.getX() - 0.02, min.getY() - 0.02, min.getZ() - 0.02,
                    max.getX() + 1.02, max.getY() + 1.02, max.getZ() + 1.02, red, green, blue, 1);
        }
        buffers.endBatch(RenderType.lines());
    }

    private void boxes(VertexConsumer lines, OutlineBoxes group, int color, double offset) {
        group.prepare();
        for (int i = 0; i < group.size(); i++) box(lines, group.min(i), group.max(i), color, offset);
    }

    private void box(VertexConsumer lines, long min, long max, int color, double offset) {
        LevelRenderer.renderLineBox(pose, lines, BlockPos.getX(min) - offset, BlockPos.getY(min) - offset,
                BlockPos.getZ(min) - offset, BlockPos.getX(max) + 1 + offset, BlockPos.getY(max) + 1 + offset,
                BlockPos.getZ(max) + 1 + offset,
                (color >> 16) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
    }
}
