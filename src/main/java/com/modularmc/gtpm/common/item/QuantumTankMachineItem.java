package com.modularmc.gtpm.common.item;

import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.misc.forge.QuantumFluidHandlerItemStack;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public class QuantumTankMachineItem extends MetaMachineItem {

    public QuantumTankMachineItem(MetaMachineBlock block, Properties properties) {
        super(block, properties);
    }

    public static QuantumTankMachineItem create(MetaMachineBlock block, Properties props) {
        return new QuantumTankMachineItem(block, props);
    }

    public void attachCapabilities(RegisterCapabilitiesEvent event) {
        long capacity = QuantumTankMachine.TANK_CAPACITY.getLong(getDefinition());
        if (capacity == -1) return;
        event.registerItem(
                Capabilities.Fluid.ITEM,
                (stack, access) -> new QuantumFluidHandlerItemStack(access,
                        GTDataComponents.LARGE_FLUID_CONTENT.get(), capacity),
                this);
    }
}
