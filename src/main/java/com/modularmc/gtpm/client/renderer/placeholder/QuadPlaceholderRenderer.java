package com.modularmc.gtpm.client.renderer.placeholder;

import com.modularmc.gtpm.api.placeholder.IPlaceholderRenderer;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.core.component.DataComponentMap;

public class QuadPlaceholderRenderer implements IPlaceholderRenderer {

    @Override
    public ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick, DataComponentMap data) {
        var quad = data.get(GTDataComponents.PLACEHOLDER_QUAD_RENDER_DATA.get());
        return (pose, collector, light, overlay) -> collector.submitCustomGeometry(pose, GTRenderTypes.getMonitor(),
                (matrix, vertices) -> {
                    vertices.addVertex(matrix.pose(), quad.x1(), quad.y1(), 0).setColor(quad.color1());
                    vertices.addVertex(matrix.pose(), quad.x2(), quad.y2(), 0).setColor(quad.color2());
                    vertices.addVertex(matrix.pose(), quad.x3(), quad.y3(), 0).setColor(quad.color3());
                    vertices.addVertex(matrix.pose(), quad.x4(), quad.y4(), 0).setColor(quad.color4());
                });
    }
}
