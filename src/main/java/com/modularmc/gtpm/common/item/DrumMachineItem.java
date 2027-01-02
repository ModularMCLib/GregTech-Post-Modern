package com.modularmc.gtpm.common.item;

import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.properties.FluidPipeProperties;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.misc.forge.ThermalFluidHandlerItemStack;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.machines.GTMachineUtils;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;

import org.jspecify.annotations.NullMarked;

@NullMarked
public class DrumMachineItem extends MetaMachineItem {

    private final Material mat;

    protected DrumMachineItem(MetaMachineBlock block, Properties properties, Material mat) {
        super(block, properties);
        this.mat = mat;
    }

    public static DrumMachineItem create(MetaMachineBlock block, Properties properties, Material mat) {
        return new DrumMachineItem(block, properties, mat);
    }

    public void attachCapabilities(RegisterCapabilitiesEvent event) {
        if (mat.hasProperty(PropertyKey.FLUID_PIPE)) {
            FluidPipeProperties property = mat.getProperty(PropertyKey.FLUID_PIPE);
            event.registerItem(Capabilities.Fluid.ITEM,
                    (stack, access) -> new ThermalFluidHandlerItemStack(access,
                            GTMachineUtils.DRUM_CAPACITY.getInt(getDefinition()),
                            property.getMaxFluidTemperature(), property.isGasProof(), property.isAcidProof(),
                            property.isCryoProof(), property.isPlasmaProof(), true),
                    this);
        } else {
            event.registerItem(Capabilities.Fluid.ITEM,
                    (stack, access) -> new ItemAccessFluidHandler(access, GTDataComponents.FLUID_CONTENT.get(),
                            GTMachineUtils.DRUM_CAPACITY.getInt(getDefinition())),
                    this);
        }
    }
}
