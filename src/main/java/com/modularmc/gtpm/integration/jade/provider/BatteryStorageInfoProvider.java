package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IElectricItem;
import com.modularmc.gtpm.api.capability.IEnergyContainer;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.common.machine.electric.BatteryBufferMachine;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.JadeUI;

import java.util.List;

import static com.modularmc.gtpm.utils.GTUtil.formatLongNumber;
import static com.modularmc.gtpm.utils.GTUtil.getStringRemainTime;

@TransPrefix(valuePrefix = "gtpm.jade")
@VariantEnUS(id = "changes_eu_sec", value = "%s EU/s")
@VariantZhCN(id = "changes_eu_sec", value = "%sEU/s")
@VariantEnUS(id = "remaining_charge_time", value = "Until charged: %s")
@VariantZhCN(id = "remaining_charge_time", value = "预计充满时间：%s")
@VariantEnUS(id = "remaining_discharge_time", value = "Until empty: %s")
@VariantZhCN(id = "remaining_discharge_time", value = "预计耗空时间：%s")
public class BatteryStorageInfoProvider extends MachineInfoProvider<CompoundTag> {

    public BatteryStorageInfoProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<MetaMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("battery_info"), MetaMachine.class);
        }

        @Override
        protected CompoundTag write(MetaMachine machine) {
            CompoundTag tag = new CompoundTag();
            if (machine instanceof BatteryBufferMachine buffer) {
                tag.put("energy", getEnergyData(buffer.energyContainer));
                var inventory = buffer.getBatteryInventory();
                var batteries = new ObjectArrayList<ItemStack>(inventory.size());
                for (int i = 0; i < inventory.size(); i++) {
                    batteries.add(inventory.getResource(i).toStack(inventory.getAmountAsInt(i)));
                }
                tag.store("storage", ItemStack.OPTIONAL_CODEC.listOf(),
                        machine.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), batteries);
            }
            return tag;
        }

        private CompoundTag getEnergyData(IEnergyContainer container) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("changed", container.getInputPerSec() - container.getOutputPerSec());
            tag.putLong("capacity", container.getEnergyCapacity());
            tag.putLong("stored", container.getEnergyStored());
            return tag;
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (data.isEmpty()) return;

        CompoundTag container = data.getCompoundOrEmpty("energy");
        long changed = container.getLongOr("changed", 0), stored = container.getLongOr("stored", 0),
                capacity = container.getLongOr("capacity", 0);
        tooltip.add(Component.translatable("gtpm.jade.changes_eu_sec", formatLongNumber(changed)));
        if (changed > 0L) {
            tooltip.add(Component
                    .translatable("gtpm.jade.remaining_charge_time",
                            getStringRemainTime((capacity - stored) / changed)));
        } else if (changed < 0L) {
            tooltip.add(Component.translatable("gtpm.jade.remaining_discharge_time",
                    getStringRemainTime((stored) / -changed)));
        }
        if (GTUtil.isShiftDown()) {
            var batteries = data.read("storage", ItemStack.OPTIONAL_CODEC.listOf(),
                    block.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE));
            for (ItemStack stack : batteries.orElse(List.of())) {
                if (stack.isEmpty()) continue;
                tooltip.add(JadeUI.smallItem(stack));
                IElectricItem item = GTCapabilityHelper.getElectricItem(stack);
                if (item == null) continue;
                tooltip.append(Component.literal(
                        GTValues.VNF[item.getTier()] + "§r " + formatLongNumber(item.getCharge()) +
                                " / " + formatLongNumber(item.getMaxCharge()) + " EU"));
            }
        }
    }
}
