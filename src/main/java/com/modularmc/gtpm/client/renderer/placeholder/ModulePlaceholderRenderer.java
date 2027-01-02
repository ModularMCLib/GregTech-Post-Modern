package com.modularmc.gtpm.client.renderer.placeholder;

import com.modularmc.gtpm.api.placeholder.IPlaceholderRenderer;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.renderer.monitor.IMonitorRenderer;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

public class ModulePlaceholderRenderer implements IPlaceholderRenderer {

    @Override
    public @Nullable ModelSubmission extract(CentralMonitorMachine machine, MonitorGroup group, float partialTick,
                                             DataComponentMap data) {
        ItemStack stack = data.getOrDefault(GTDataComponents.PLACEHOLDER_ITEM_STACK.get(), ItemStack.EMPTY);
        return IMonitorRenderer.modules(stack, machine, group, partialTick);
    }
}
