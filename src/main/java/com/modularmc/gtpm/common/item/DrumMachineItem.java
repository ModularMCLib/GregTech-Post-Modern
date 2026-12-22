package com.modularmc.gtpm.common.item;

import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.properties.FluidPipeProperties;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.misc.forge.ThermalFluidHandlerItemStack;
import com.modularmc.gtpm.common.data.GTDataComponents;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

import org.jetbrains.annotations.NotNull;

public class DrumMachineItem extends MetaMachineItem {

    @NotNull
    private final Material mat;
    private final int capacity;

    public DrumMachineItem(MetaMachineBlock block, Properties properties, @NotNull Material mat, int capacity) {
        super(block, properties);
        this.mat = mat;
        this.capacity = capacity;
    }

    public void attachCapabilities(RegisterCapabilitiesEvent event) {
        if (mat.hasProperty(PropertyKey.FLUID_PIPE)) {
            FluidPipeProperties property = mat.getProperty(PropertyKey.FLUID_PIPE);
            event.registerItem(Capabilities.FluidHandler.ITEM,
                    (stack, ignored) -> new ThermalFluidHandlerItemStack(stack,
                            capacity,
                            property.getMaxFluidTemperature(), property.isGasProof(), property.isAcidProof(),
                            property.isCryoProof(),
                            property.isPlasmaProof()),
                    this);
        } else {
            event.registerItem(Capabilities.FluidHandler.ITEM,
                    (stack, ignored) -> new FluidHandlerItemStack(GTDataComponents.FLUID_CONTENT, stack,
                            capacity),
                    this);
        }
    }
}
