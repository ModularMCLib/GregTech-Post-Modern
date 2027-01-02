package com.modularmc.gtpm.api.placeholder;

import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import lombok.With;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

@NullMarked
public record PlaceholderContext(Level level,
                                 BlockPos pos,
                                 @Nullable Direction side,
                                 @Nullable CustomItemStackHandler itemStackHandler,
                                 @Nullable CoverBehavior cover,
                                 @Nullable MultiLineComponent previousText,
                                 UUID uuid,
                                 @With int index,
                                 Level monitorLevel,
                                 @Nullable MonitorGroup monitorGroup) {

    public PlaceholderContext(Level level,
                              BlockPos pos,
                              @Nullable Direction side,
                              @Nullable CustomItemStackHandler itemStackHandler,
                              @Nullable CoverBehavior cover,
                              @Nullable MultiLineComponent previousText,
                              UUID uuid,
                              int index) {
        this(level, pos, side, itemStackHandler, cover, previousText, uuid, index, level, null);
    }

    public PlaceholderContext(Level level,
                              BlockPos pos,
                              @Nullable Direction side,
                              @Nullable CustomItemStackHandler itemStackHandler,
                              @Nullable CoverBehavior cover,
                              @Nullable MultiLineComponent previousText,
                              UUID uuid) {
        this(level, pos, side, itemStackHandler, cover, previousText, uuid, 0);
    }
}
