package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.common.machine.electric.TransformerMachine;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransPrefix(valuePrefix = "gtpm.top")
@VariantEnUS(id = "transform_down", value = "§aStep Down§r %s")
@VariantZhCN(id = "transform_down", value = "§a降压§r %s")
@VariantEnUS(id = "transform_input", value = "§6Input:§r %s")
@VariantZhCN(id = "transform_input", value = "§6输入：§r%s")
@VariantEnUS(id = "transform_output", value = "§9Output:§r %s")
@VariantZhCN(id = "transform_output", value = "§9输出：§r%s")
@VariantEnUS(id = "transform_up", value = "§cStep Up§r %s")
@VariantZhCN(id = "transform_up", value = "§c升压§r %s")
public class TransformerBlockProvider extends MachineInfoProvider<CompoundTag> {

    public TransformerBlockProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<TransformerMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("transformer"), TransformerMachine.class);
        }

        @Override
        protected CompoundTag write(TransformerMachine transformer) {
            var data = new CompoundTag();
            data.putInt("side", transformer.getFrontFacing().get3DDataValue());
            data.putBoolean("transformUp", transformer.isTransformUp());
            data.putInt("baseAmp", transformer.getBaseAmp());
            data.putInt("baseVoltage", transformer.getTier());
            return data;
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        boolean transformUp = data.getBooleanOr("transformUp", false);
        int voltage = data.getIntOr("baseVoltage", 0);
        int amp = data.getIntOr("baseAmp", 0);
        if (transformUp) {
            tooltip.add(Component.translatable("gtpm.top.transform_up",
                    (GTValues.VNF[voltage] + " §r(" + amp * 4 + "A) -> " + GTValues.VNF[voltage + 1] + " §r(" +
                            amp +
                            "A)")));
        } else {
            tooltip.add(Component.translatable("gtpm.top.transform_down",
                    (GTValues.VNF[voltage + 1] + " §r(" + amp + "A) -> " + GTValues.VNF[voltage] + " §r(" +
                            amp * 4 +
                            "A)")));
        }

        if (block.getHitResult().getDirection() == Direction.from3DDataValue(data.getIntOr("side", 0))) {
            tooltip.add(
                    Component.translatable(
                            (transformUp ? "gtpm.top.transform_output" : "gtpm.top.transform_input"),
                            (GTValues.VNF[voltage + 1] + " §r(" + amp + "A)")));
        } else {
            tooltip.add(
                    Component.translatable(
                            (transformUp ? "gtpm.top.transform_input" : "gtpm.top.transform_output"),
                            (GTValues.VNF[voltage] + " §r(" + amp * 4 + "A)")));
        }
    }
}
