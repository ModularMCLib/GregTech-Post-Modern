package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.multiblock.primitive.PrimitivePumpMachine;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.nbt.LongTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransKey("gtpm.top.primitive_pump_production")
@EnUS("Production: %s mB/s")
@ZhCN("产出：%s mB/s")
public class PrimitivePumpBlockProvider extends MachineInfoProvider<LongTag> {

    public PrimitivePumpBlockProvider() {
        super(new ServerData(), LongTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<PrimitivePumpMachine, LongTag> {

        public ServerData() {
            super(GTPM.id("primitive_pump"), PrimitivePumpMachine.class);
        }

        @Override
        protected LongTag write(PrimitivePumpMachine machine) {
            return LongTag.valueOf(machine.getFluidProduction());
        }
    }

    @Override
    protected void addTooltip(LongTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        tooltip.add(Component.translatable("gtpm.top.primitive_pump_production",
                NumberUtils.formatGrouped(data.value())));
    }
}
