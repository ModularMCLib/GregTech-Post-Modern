package com.modularmc.gtpm.client.renderer.placeholder;

import com.modularmc.gtpm.api.placeholder.IPlaceholderRenderer;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.core.component.DataComponentMap;

public class RectPlaceholderRenderer implements IPlaceholderRenderer {

    @Override
    public ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick, DataComponentMap data) {
        var rect = data.get(GTDataComponents.PLACEHOLDER_RECT_RENDER_DATA.get());
        return (pose, collector, light, overlay) -> collector.submitCustomGeometry(pose, GTRenderTypes.getMonitor(),
                (matrix, vertices) -> {
                    vertices.addVertex(matrix.pose(), 0, rect.height(), 0).setColor(rect.color());
                    vertices.addVertex(matrix.pose(), rect.width(), rect.height(), 0).setColor(rect.color());
                    vertices.addVertex(matrix.pose(), rect.width(), 0, 0).setColor(rect.color());
                    vertices.addVertex(matrix.pose(), 0, 0, 0).setColor(rect.color());
                });
    }
}
