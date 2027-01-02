package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.electric.ConverterMachine;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.nbt.ByteTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransPrefix(valuePrefix = "gtpm.top")
@VariantEnUS(id = "convert_eu", value = "Converting §eEU§r -> §cFE§r")
@VariantZhCN(id = "convert_eu", value = "转换模式：§eEU§r ->§cFE§r")
@VariantEnUS(id = "convert_fe", value = "Converting §cFE§r -> §eEU§r")
@VariantZhCN(id = "convert_fe", value = "转换模式：§cFE§r ->§eEU§r")
public class EnergyConverterModeProvider extends MachineInfoProvider<ByteTag> {

    public EnergyConverterModeProvider() {
        super(new ServerData(), ByteTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<ConverterMachine, ByteTag> {

        public ServerData() {
            super(GTPM.id("energy_converter_provider"), ConverterMachine.class);
        }

        @Override
        protected ByteTag write(ConverterMachine machine) {
            return ByteTag.valueOf(machine.isFeToEu());
        }
    }

    @Override
    protected void addTooltip(ByteTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (data.value() == 1) {
            tooltip.add(Component.translatable("gtpm.top.convert_fe"));
        } else {
            tooltip.add(Component.translatable("gtpm.top.convert_eu"));
        }
    }
}
