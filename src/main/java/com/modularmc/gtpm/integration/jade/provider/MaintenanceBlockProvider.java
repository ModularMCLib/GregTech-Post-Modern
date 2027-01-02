package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMaintenanceMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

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
import snownee.jade.api.ui.JadeUI;

@TransPrefix(valuePrefix = "gtpm.top")
@VariantEnUS(id = "maintenance_broken", value = "Needs Maintenance")
@VariantZhCN(id = "maintenance_broken", value = "需要维护")
@VariantEnUS(id = "maintenance_fixed", value = "Maintenance Fine")
@VariantZhCN(id = "maintenance_fixed", value = "无需维护")
public class MaintenanceBlockProvider extends CapabilityBlockProvider {

    public MaintenanceBlockProvider() {
        super(new ServerData());
    }

    public static final class ServerData extends CapabilityBlockProvider.Data<IMaintenanceMachine> {

        public ServerData() {
            super(GTPM.id("maintenance_info"));
        }

        @Nullable
        @Override
        protected IMaintenanceMachine getCapability(Level level, BlockPos blockPos, @Nullable Direction direction) {
            var cap = GTCapabilityHelper.getMaintenanceMachine(level, blockPos, direction);
            if (cap != null) {
                return cap;
            }
            if (MetaMachine.getMachine(level, blockPos) instanceof MultiblockControllerMachine controller) {
                for (var part : controller.getParts()) {
                    if (part instanceof IMaintenanceMachine maintenanceMachine) {
                        return maintenanceMachine;
                    }
                }
            }
            return null;
        }

        @Override
        protected void write(CompoundTag compoundTag, IMaintenanceMachine maintenanceMachine) {
            compoundTag.putBoolean("hasProblems", maintenanceMachine.hasMaintenanceProblems());
            if (maintenanceMachine.hasMaintenanceProblems()) {
                compoundTag.putInt("maintenanceProblems", maintenanceMachine.getMaintenanceProblems());
            }
        }
    }

    @Override
    protected void addTooltip(CompoundTag compoundTag, ITooltip iTooltip, Player player, BlockAccessor blockAccessor,
                              BlockEntity blockEntity, IPluginConfig iPluginConfig) {
        var hasProblems = compoundTag.getBoolean("hasProblems");
        if (hasProblems.isPresent()) {
            if (hasProblems.get()) {
                if (blockAccessor.showDetails()) {
                    int problems = compoundTag.getIntOr("maintenanceProblems", 0);
                    for (byte i = 0; i < 6; i++) {
                        if (((problems >> i) & 1) == 0) {
                            var tuple = GTUtil.getMaintenanceText(i);
                            iTooltip.add(JadeUI.smallItem(tuple.getA()));
                            iTooltip.append(tuple.getB());
                        }
                    }
                } else {
                    iTooltip.add(Component.translatable("gtpm.top.maintenance_broken").withStyle(ChatFormatting.RED));
                }
            } else {
                iTooltip.add(Component.translatable("gtpm.top.maintenance_fixed").withStyle(ChatFormatting.GREEN));
            }
        }
    }
}
