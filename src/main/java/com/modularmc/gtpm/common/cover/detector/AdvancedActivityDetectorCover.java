package com.modularmc.gtpm.common.cover.detector;

import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.cover.CoverDefinition;

import com.modularmc.mmclutils.utils.RedstoneUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.Direction;

@TransPrefix(valuePrefix = "gtpm.cover.activity_detector_advanced")
@VariantEnUS(id = "message_activity_inverted", value = "Monitoring Inverted Progress Status")
@VariantZhCN(id = "message_activity_inverted", value = "正在以反相模式监控处理状态")
@VariantEnUS(id = "message_activity_normal", value = "Monitoring Normal Progress Status")
@VariantZhCN(id = "message_activity_normal", value = "正在以普通模式监控处理状态")
public class AdvancedActivityDetectorCover extends ActivityDetectorCover {

    public AdvancedActivityDetectorCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide) {
        super(definition, coverHolder, attachedSide);
    }

    @Override
    protected void update() {
        if (this.coverHolder.getOffsetTimer() % 20 != 0)
            return;

        var workable = GTCapabilityHelper.getWorkable(coverHolder.getLevel(), coverHolder.getBlockPos(), attachedSide);
        int maxProgress = workable == null ? 0 : workable.getMaxProgress();
        if (workable == null || maxProgress == 0) {
            setRedstoneSignalOutput(0);
            return;
        }

        int outputAmount = RedstoneUtils.computeRedstoneValue(workable.getProgress(), maxProgress, isInverted());

        // nonstandard logic for handling off state
        if (!workable.isWorkingEnabled() || !workable.isActive())
            outputAmount = 0;

        setRedstoneSignalOutput(outputAmount);
    }
}
