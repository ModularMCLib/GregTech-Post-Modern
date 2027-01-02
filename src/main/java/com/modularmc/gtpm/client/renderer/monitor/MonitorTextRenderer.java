package com.modularmc.gtpm.client.renderer.monitor;

import com.modularmc.gtpm.api.placeholder.MultiLineComponent;
import com.modularmc.gtpm.api.placeholder.PlaceholderHandler;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

public class MonitorTextRenderer implements IMonitorRenderer {

    private static final float TEXT_SCALE = 1 / 144f;
    private final MultiLineComponent text;
    private final float scale;

    public MonitorTextRenderer(MultiLineComponent text, double scale) {
        this.text = text;
        this.scale = (float) scale;
    }

    @Override
    public @Nullable ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick) {
        var positions = new LongOpenHashSet();
        var rows = new Int2ObjectAVLTreeMap<ObjectArrayList<BlockPos>>();
        for (var pos : group.getMonitorPositions()) {
            var relative = machine.toRelative(pos);
            positions.add(relative.asLong());
            rows.computeIfAbsent(relative.getY(), key -> new ObjectArrayList<>()).add(relative);
        }
        var lines = rows.values().iterator();
        var row = lines.next();
        var origin = leftmost(row);
        var commands = new ObjectArrayList<ModelSubmission>();
        for (var graphic : text.getGraphics()) {
            if (graphic.x() < 0 || graphic.y() < 0) continue;
            var corner = origin.offset(Mth.ceil(graphic.x2()) - 1, Mth.ceil(graphic.y2()) - 1, 0);
            if (!positions.contains(corner.asLong())) continue;
            var renderer = PlaceholderHandler.getRenderer(graphic.rendererId());
            if (renderer == null) continue;
            var layer = renderer.extract(machine, group, partialTick, graphic.renderData());
            if (layer == null) continue;
            float x = origin.getX() + graphic.x();
            float y = origin.getY() + graphic.y();
            float z = origin.getZ() + commands.size() * .001f;
            commands.add((pose, collector, light, overlay) -> {
                pose.pushPose();
                pose.translate(x, y, z);
                layer.submit(pose, collector, light, overlay);
                pose.popPose();
            });
        }

        var font = Minecraft.getInstance().font;
        float depth = commands.size() * .001f;
        float size = TEXT_SCALE * scale;
        float y = 9;
        for (var component : text) {
            var wrapped = font.split(component, Math.round(row.size() * 135 / scale));
            if (wrapped.isEmpty()) y += font.lineHeight * scale;
            for (var line : wrapped) {
                while (y >= 144) {
                    if (!lines.hasNext()) return ModelSubmission.sequence(commands);
                    row = lines.next();
                    origin = leftmost(row);
                    y -= 144;
                }
                var at = origin;
                float baseline = y;
                commands.add((pose, collector, light, overlay) -> {
                    pose.pushPose();
                    pose.translate(at.getX(), at.getY(), at.getZ() + depth);
                    pose.scale(size, size, size);
                    collector.submitText(pose, 9, baseline, line, false, Font.DisplayMode.NORMAL,
                            LightCoordsUtil.FULL_BRIGHT, -1, 0, 0);
                    pose.popPose();
                });
                y += font.lineHeight * scale;
            }
        }
        return ModelSubmission.sequence(commands);
    }

    private static BlockPos leftmost(ObjectArrayList<BlockPos> row) {
        var left = row.getFirst();
        for (var pos : row) if (pos.getX() < left.getX()) left = pos;
        return left;
    }
}
