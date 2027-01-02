package com.modularmc.gtpm.client.renderer.monitor;

import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.util.ClientImageCache;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.util.LightCoordsUtil;

import org.jspecify.annotations.Nullable;

public class MonitorImageRenderer implements IMonitorRenderer {

    private final String url;

    public MonitorImageRenderer(String url) {
        this.url = url;
    }

    @Override
    public @Nullable ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick) {
        var texture = ClientImageCache.getOrLoadTexture(url);
        if (texture == null) return null;
        var type = GTRenderTypes.guiTexture(texture);
        var origin = group.getRow(0, machine::toRelative).getFirst();
        var end = group.getRow(-1, machine::toRelative).getLast();
        int width = end.getX() - origin.getX() + 1;
        int height = end.getY() - origin.getY() + 1;
        return (pose, collector, light, overlay) -> {
            pose.pushPose();
            pose.translate(origin.getX(), origin.getY(), origin.getZ());
            collector.submitCustomGeometry(pose, type, (matrix, vertices) -> {
                vertices.addVertex(matrix.pose(), 0, height, 0).setColor(-1).setUv(0, 1).setLight(LightCoordsUtil.FULL_BRIGHT);
                vertices.addVertex(matrix.pose(), width, height, 0).setColor(-1).setUv(1, 1).setLight(LightCoordsUtil.FULL_BRIGHT);
                vertices.addVertex(matrix.pose(), width, 0, 0).setColor(-1).setUv(1, 0).setLight(LightCoordsUtil.FULL_BRIGHT);
                vertices.addVertex(matrix.pose(), 0, 0, 0).setColor(-1).setUv(0, 0).setLight(LightCoordsUtil.FULL_BRIGHT);
            });
            pose.popPose();
        };
    }
}
