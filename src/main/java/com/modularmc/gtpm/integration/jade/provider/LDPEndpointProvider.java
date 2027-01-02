package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.storage.LongDistanceEndpointMachine;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransPrefix(valuePrefix = "gtpm.top.ldp_endpoint")
@VariantEnUS(id = "io_type", value = "IO Type: %s")
@VariantZhCN(id = "io_type", value = "IO类型：%s")
@VariantEnUS(id = "is_formed", value = "§aPipeline Formed§r")
@VariantZhCN(id = "is_formed", value = "§a管路已成型§r")
@VariantEnUS(id = "not_formed", value = "§cPipeline Incomplete§r")
@VariantZhCN(id = "not_formed", value = "§c管路未连接§r")
@VariantEnUS(id = "output_direction", value = "Output Direction: %s")
@VariantZhCN(id = "output_direction", value = "输出方向：%s")
public class LDPEndpointProvider extends MachineInfoProvider<CompoundTag> {

    public LDPEndpointProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<LongDistanceEndpointMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("ldp_endpoint"), LongDistanceEndpointMachine.class);
        }

        @Override
        protected CompoundTag write(LongDistanceEndpointMachine machine) {
            var data = new CompoundTag();
            data.putBoolean("isFormed", machine.getLink() != null);
            data.putString("ioType", machine.getIoType().getTooltip());
            data.putString("outputDirection", machine.getOutputFacing().getName());
            return data;
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        boolean isFormed = data.getBooleanOr("isFormed", false);
        String ioType = data.getStringOr("ioType", "");
        String outputDirection = data.getStringOr("outputDirection", "");

        tooltip.add(Component.translatable(
                isFormed ? "gtpm.top.ldp_endpoint.is_formed" : "gtpm.top.ldp_endpoint.not_formed"));
        tooltip.add(Component.translatable("gtpm.top.ldp_endpoint.io_type", Component.translatable(ioType)
                .withStyle(ioType.contains("import") ? ChatFormatting.GREEN : ChatFormatting.RED)));
        tooltip.add(Component.translatable("gtpm.top.ldp_endpoint.output_direction",
                FormattingUtil.toEnglishName((outputDirection))));
    }
}
