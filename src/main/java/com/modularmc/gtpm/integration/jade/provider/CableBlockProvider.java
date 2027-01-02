package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.common.block.CableBlock;
import com.modularmc.gtpm.common.blockentity.CableBlockEntity;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static com.modularmc.gtpm.utils.FormattingUtil.DECIMAL_FORMAT_1F;

@TransPrefix(valuePrefix = "gtpm.top")
@VariantEnUS(id = "cable_amperage", value = "Amperage: ")
@VariantZhCN(id = "cable_amperage", value = "电流：")
@VariantEnUS(id = "cable_overloaded", value = "§4OVERHEATING: %s%%§r")
@VariantZhCN(id = "cable_overloaded", value = "§4过热：%s%%§r")
@VariantEnUS(id = "cable_voltage", value = "Voltage: ")
@VariantZhCN(id = "cable_voltage", value = "电压：")
public class CableBlockProvider implements IBlockComponentProvider {

    @Override
    public void appendTooltip(ITooltip iTooltip, BlockAccessor blockAccessor, IPluginConfig iPluginConfig) {
        BlockEntity be = blockAccessor.getBlockEntity();
        if (be != null) {
            CompoundTag data = blockAccessor.getServerData().getCompoundOrEmpty(getUid().toString());
            if (data.get("cableData") instanceof CompoundTag tag) {
                long voltage = tag.getLongOr("currentVoltage", 0);
                double amperage = tag.getDoubleOr("currentAmperage", 0);
                int temperature = tag.getIntOr("temperature", 0);
                iTooltip.add(Component.translatable("gtpm.top.cable_voltage"));
                if (voltage != 0) {
                    iTooltip.append(Component.literal(GTValues.VNF[GTUtil.getTierByVoltage(voltage)]));
                    iTooltip.append(Component.literal(" / "));
                }
                iTooltip.append(Component.literal(GTValues.VNF[GTUtil.getTierByVoltage(tag.getLongOr("maxVoltage", 0))]));

                iTooltip.add(Component.translatable("gtpm.top.cable_amperage"));
                if (amperage != 0) {
                    iTooltip.append(Component.literal(DECIMAL_FORMAT_1F.format(amperage) + "A / "));
                }
                iTooltip.append(Component.translatable("gtpm.jade.amperage_use",
                        DECIMAL_FORMAT_1F.format(tag.getDoubleOr("maxAmperage", 0))));

                if (temperature != CableBlockEntity.getDefaultTemp()) {
                    iTooltip.add(Component.translatable("gtpm.top.cable_overloaded", progressToFailure(
                            CableBlockEntity.getDefaultTemp(), CableBlockEntity.getMeltTemp(), temperature)));
                }
            }
        }
    }

    @Override
    public Identifier getUid() {
        return ServerData.UID;
    }

    public static final class ServerData implements IServerDataProvider<BlockAccessor> {

        private static final Identifier UID = GTPM.id("cable_info");

        @Override
        public Identifier getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag compoundTag, BlockAccessor blockAccessor) {
            CompoundTag data = compoundTag.getCompoundOrEmpty(getUid().toString());
            if (blockAccessor.getBlock() instanceof CableBlock cableBlock) {
                CableBlockEntity cable = (CableBlockEntity) cableBlock.getPipeTile(blockAccessor.getLevel(),
                        blockAccessor.getPosition());
                if (cable != null) {
                    var cableData = new CompoundTag();
                    cableData.putLong("maxVoltage", cable.getMaxVoltage());
                    cableData.putLong("currentVoltage", cable.getCurrentMaxVoltage());
                    cableData.putDouble("maxAmperage", cable.getMaxAmperage());
                    cableData.putDouble("currentAmperage", cable.getAverageAmperage());
                    cableData.putInt("temperature", cable.getTemperature());
                    data.put("cableData", cableData);
                }
            }
            compoundTag.put(getUid().toString(), data);
        }
    }

    private int progressToFailure(int base, int melt, int current) {
        return (100 * (current - base)) / (melt - base);
    }
}
