package com.modularmc.gtpm.common.cover.detector;

import com.google.common.math.LongMath;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.cover.CoverDefinition;

import com.modularmc.mmclutils.utils.RedstoneUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

@TransPrefix(valuePrefix = "gtpm.cover.fluid_detector")
@VariantEnUS(id = "message_fluid_storage_inverted", value = "Monitoring Inverted Fluid Storage")
@VariantZhCN(id = "message_fluid_storage_inverted", value = "正在以反相模式监控流体存储")
@VariantEnUS(id = "message_fluid_storage_normal", value = "Monitoring Normal Fluid Storage")
@VariantZhCN(id = "message_fluid_storage_normal", value = "正在以普通模式监控流体存储")
public class FluidDetectorCover extends DetectorCover {

    public FluidDetectorCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide) {
        super(definition, coverHolder, attachedSide);
    }

    @Override
    public boolean canAttach() {
        return super.canAttach() && getFluidHandler() != null;
    }

    @Override
    protected void update() {
        if (this.coverHolder.getOffsetTimer() % 20 != 0)
            return;

        ResourceHandler<FluidResource> fluidHandler = getFluidHandler();
        if (fluidHandler == null)
            return;

        long storedFluid = 0;
        long fluidCapacity = 0;
        for (int tank = 0; tank < fluidHandler.size(); tank++) {
            storedFluid = LongMath.saturatedAdd(storedFluid, fluidHandler.getAmountAsLong(tank));
            fluidCapacity = LongMath.saturatedAdd(fluidCapacity, fluidHandler.getCapacityAsLong(tank, FluidResource.EMPTY));
        }

        if (fluidCapacity == 0)
            return;

        setRedstoneSignalOutput(RedstoneUtils.computeRedstoneValue(storedFluid, fluidCapacity, isInverted()));
    }

    protected ResourceHandler<FluidResource> getFluidHandler() {
        return GTCapabilityHelper.getFluidHandler(coverHolder.getLevel(), coverHolder.getBlockPos(), attachedSide);
    }
}
