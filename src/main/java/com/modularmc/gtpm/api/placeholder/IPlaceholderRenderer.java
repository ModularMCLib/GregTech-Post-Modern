package com.modularmc.gtpm.api.placeholder;

import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.core.component.DataComponentMap;

import org.jspecify.annotations.Nullable;

/** Extract a monitor graphic from its data components before drawing a frame. */
@FunctionalInterface
public interface IPlaceholderRenderer {

    /** The caller positions the graphic. Return null when the component has no visible contents. */
    @Nullable ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick,
                                      DataComponentMap data);
}
