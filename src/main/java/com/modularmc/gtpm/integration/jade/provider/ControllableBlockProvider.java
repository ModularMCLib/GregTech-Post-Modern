package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IControllable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public class ControllableBlockProvider extends CapabilityBlockProvider {

    public ControllableBlockProvider() {
        super(new ServerData());
    }

    public static final class ServerData extends CapabilityBlockProvider.Data<IControllable> {

        public ServerData() {
            super(GTPM.id("controllable_provider"));
        }

        @Nullable
        @Override
        protected IControllable getCapability(Level level, BlockPos pos, @Nullable Direction side) {
            return GTCapabilityHelper.getControllable(level, pos, side);
        }

        @Override
        protected void write(CompoundTag data, IControllable capability) {
            data.putBoolean("WorkingEnabled", capability.isWorkingEnabled());
            data.putBoolean("SuspendAfter", capability.isSuspendAfterFinish());
        }
    }

    @Override
    protected void addTooltip(CompoundTag capData, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (capData.getBooleanOr("SuspendAfter", false)) {
            tooltip.add(
                    Component.translatable("behaviour.soft_hammer.disabled_cycle").withStyle(ChatFormatting.YELLOW));
        } else if (!capData.getBooleanOr("WorkingEnabled", true)) {
            tooltip.add(Component.translatable("behaviour.soft_hammer.disabled").withStyle(ChatFormatting.YELLOW));
        }
    }
}
