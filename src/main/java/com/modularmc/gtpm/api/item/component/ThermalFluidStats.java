package com.modularmc.gtpm.api.item.component;

import com.modularmc.gtpm.api.data.chemical.material.properties.FluidPipeProperties;
import com.modularmc.gtpm.api.misc.forge.ThermalFluidHandlerItemStack;
import com.modularmc.gtpm.api.tooltip.TipLine;
import com.modularmc.gtpm.api.tooltip.TipMeter;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.client.TooltipsHandler;
import com.modularmc.gtpm.common.data.tooltip.GTTooltips;
import com.modularmc.gtpm.utils.FormattingUtil;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.utils.NumberUtils;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import org.jspecify.annotations.NullMarked;

import java.util.List;

@NullMarked
public class ThermalFluidStats implements IItemComponent, IComponentCapability, IAddInformation {

    public final long capacity;
    public final int maxFluidTemperature;
    public final boolean gasProof;
    public final boolean acidProof;
    public final boolean cryoProof;
    public final boolean plasmaProof;
    public final boolean allowPartialFill;

    protected ThermalFluidStats(long capacity, int maxFluidTemperature, boolean gasProof, boolean acidProof,
                                boolean cryoProof, boolean plasmaProof, boolean allowPartialFill) {
        this.capacity = capacity;
        this.maxFluidTemperature = maxFluidTemperature;
        this.gasProof = gasProof;
        this.acidProof = acidProof;
        this.cryoProof = cryoProof;
        this.plasmaProof = plasmaProof;
        this.allowPartialFill = allowPartialFill;
    }

    public static ThermalFluidStats create(long capacity, int maxFluidTemperature, boolean gasProof, boolean acidProof,
                                           boolean cryoProof, boolean plasmaProof, boolean allowPartialFill) {
        return new ThermalFluidStats(capacity, maxFluidTemperature, gasProof, acidProof, cryoProof, plasmaProof,
                allowPartialFill);
    }

    public static ThermalFluidStats create(long capacity, FluidPipeProperties properties,
                                           boolean allowPartialFill) {
        return new ThermalFluidStats(capacity, properties.getMaxFluidTemperature(), properties.isGasProof(),
                properties.isAcidProof(), properties.isCryoProof(), properties.isPlasmaProof(), allowPartialFill);
    }

    @Override
    public void attachCapabilities(RegisterCapabilitiesEvent event, Item item) {
        event.registerItem(Capabilities.Fluid.ITEM, (stack, access) ->
                new ThermalFluidHandlerItemStack(access, capacity, maxFluidTemperature, gasProof, acidProof,
                        cryoProof, plasmaProof, allowPartialFill), item);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        var handler = ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM);
        if (handler != null && !handler.getResource(0).isEmpty()) {
            var tank = FluidUtil.getStack(handler, 0);
            long amount = handler.getAmountAsLong(0);
            tooltipComponents.add(new TipLine(
                    GTTooltips.FLUID_STORED.component(tank.getHoverName(), amount),
                    TipRole.STAT, TipMeter.of(amount, capacity, TipMeter.FLUID_START, TipMeter.FLUID_END)));
            TooltipsHandler.appendFluidTooltips(tank, tooltipComponents::add, isAdvanced, context);
        } else {
            tooltipComponents.add(new TipLine(GTTooltips.FLUID_STORAGE_CAPACITY.component(
                    NumberUtils.formatGrouped(capacity)), TipRole.STAT,
                    TipMeter.of(0, capacity, TipMeter.FLUID_START, TipMeter.FLUID_END)));
        }
        if (GTUtil.isShiftDown()) {
            tooltipComponents.add(Component.translatable("gtpm.fluid_pipe.max_temperature",
                    FormattingUtil.formatTemperature(maxFluidTemperature)));
            if (gasProof) tooltipComponents.add(Component.translatable("gtpm.fluid_pipe.gas_proof"));
            else tooltipComponents.add(Component.translatable("gtpm.fluid_pipe.not_gas_proof"));
            if (plasmaProof) tooltipComponents.add(Component.translatable("gtpm.fluid_pipe.plasma_proof"));
            if (cryoProof) tooltipComponents.add(Component.translatable("gtpm.fluid_pipe.cryo_proof"));
            if (acidProof) tooltipComponents.add(Component.translatable("gtpm.fluid_pipe.acid_proof"));
        } else if (gasProof || cryoProof || plasmaProof || acidProof) {
            tooltipComponents.add(Component.translatable("gtpm.tooltip.fluid_pipe_hold_shift"));
        }
    }
}
