package com.modularmc.gtpm.client.renderer.monitor;

import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.component.IMonitorModuleItem;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

/** A monitor module reads the current group on the client thread and publishes only its frame's contents. */
@FunctionalInterface
public interface IMonitorRenderer {

    /** Positions are relative to the full monitor. An unloaded image or empty group has no submission. */
    @Nullable ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick);

    /** A module stack may implement several layers, including modules embedded in a text placeholder. */
    static @Nullable ModelSubmission modules(ItemStack stack, CentralMonitorMachine machine,
                                              MonitorGroup group, float partialTick) {
        if (!(stack.getItem() instanceof IComponentItem item) || group.isEmpty()) return null;
        var layers = new ObjectArrayList<ModelSubmission>();
        for (var component : item.getComponents()) {
            if (component instanceof IMonitorModuleItem module) {
                var layer = module.getRenderer(stack).extract(machine, group, partialTick);
                if (layer != null) layers.add(layer);
            }
        }
        return ModelSubmission.sequence(layers);
    }
}
