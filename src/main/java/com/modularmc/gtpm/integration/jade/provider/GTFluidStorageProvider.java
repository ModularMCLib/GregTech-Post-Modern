package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.storage.CreativeTankMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferProxyPartMachine;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidStack;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;
import snownee.jade.addon.universal.FluidStorageProvider;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;
import snownee.jade.impl.BlockAccessorImpl;
import snownee.jade.util.JadeForgeUtils;

import java.util.Collections;
import java.util.List;

/**
 * Custom FluidView info provider for any machines that require it
 * Currently: Quantum Tanks, Pattern Buffer Proxies
 * Defaults to Jade's normal FluidView provider
 */
public enum GTFluidStorageProvider implements IServerExtensionProvider<FluidView.Data>,
        IClientExtensionProvider<FluidView.Data, FluidView> {

    INSTANCE;

    @Override
    public Identifier getUid() {
        return GTPM.id("custom_fluid_storage");
    }

    @Override
    public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor,
                                                            List<ViewGroup<FluidView.Data>> groups) {
        return FluidStorageProvider.Extension.INSTANCE.getClientGroups(accessor, groups);
    }

    @Override
    public @Nullable List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
        if (accessor.getTarget() instanceof QuantumTankMachine qtm) {
            FluidStack stored = qtm.getStored();
            if (stored.isEmpty() && qtm instanceof CreativeTankMachine) return Collections.emptyList();

            JadeFluidObject fluidObject = JadeFluidObject.of(stored.getFluid(), qtm.getStoredAmount(),
                    stored.getComponentsPatch());
            return List.of(new ViewGroup<>(List.of(new FluidView.Data(fluidObject, qtm.getMaxAmount()))));
        } else if (GTPM.MODS.AE2.isLoaded() && accessor.getTarget() instanceof MEPatternBufferPartMachine buffer) {
            var tanks = buffer.getShareTank().getStorages();
            var list = new ObjectArrayList<FluidView.Data>(tanks.length);
            for (var tank : tanks) {
                var resource = tank.getResource(0);
                if (resource.isEmpty()) continue;
                var fluid = JadeForgeUtils.fromFluidResource(resource, tank.getAmountAsLong(0));
                list.add(new FluidView.Data(fluid, tank.getCapacityAsLong(0, resource)));
            }
            return list.isEmpty() ? Collections.emptyList() : Collections.singletonList(new ViewGroup<>(list));
        } else if (GTPM.MODS.AE2.isLoaded() && accessor.getTarget() instanceof MEPatternBufferProxyPartMachine proxy) {
            var buffer = proxy.getBuffer();
            if (buffer == null) return Collections.emptyList();

            Accessor<?> accessor1 = new BlockAccessorImpl.Builder().from((BlockAccessor) accessor)
                    .blockEntity(buffer.self())
                    .build();
            return FluidStorageProvider.Extension.INSTANCE.getGroups(accessor1);
        }
        return FluidStorageProvider.Extension.INSTANCE.getGroups(accessor);
    }
}
