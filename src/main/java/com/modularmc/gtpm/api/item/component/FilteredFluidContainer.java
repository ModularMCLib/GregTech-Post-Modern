package com.modularmc.gtpm.api.item.component;

import com.modularmc.gtpm.api.misc.forge.FilteredFluidHandlerItemStack;
import com.modularmc.gtpm.common.data.tooltip.GTTooltips;

import com.modularmc.mmclutils.utils.NumberUtils;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.List;
import java.util.function.Predicate;

public class FilteredFluidContainer implements IItemComponent, IComponentCapability, IAddInformation {

    public final long capacity;
    public final boolean allowPartialFill;
    public Predicate<FluidStack> filter;

    public FilteredFluidContainer(long capacity, boolean allowPartialFill, Predicate<FluidStack> filter) {
        this.allowPartialFill = allowPartialFill;
        this.capacity = capacity;
        this.filter = filter;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        var handler = ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM);
        if (handler != null && !handler.getResource(0).isEmpty()) {
            tooltipComponents.add(GTTooltips.FLUID_STORED.component(handler.getResource(0).getHoverName(),
                    NumberUtils.formatGrouped(handler.getAmountAsLong(0))));
        }
    }

    @Override
    public void attachCapabilities(RegisterCapabilitiesEvent event, Item item) {
        event.registerItem(Capabilities.Fluid.ITEM, (stack, access) ->
                new FilteredFluidHandlerItemStack(access, capacity, allowPartialFill, filter), item);
    }
}
