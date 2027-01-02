package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.steam.SteamBoilerMachine;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransPrefix(valuePrefix = "gtpm.machine.boiler.info")
@VariantEnUS(id = "cooling.down", value = "§9Cooling§r")
@VariantZhCN(id = "cooling.down", value = "§9冷却中§r")
@VariantEnUS(id = "heating.up", value = "§cHeating§r")
@VariantZhCN(id = "heating.up", value = "§c加热中§r")
@VariantEnUS(id = "production.data", value = "§aProducing %s§a mB/t")
@VariantZhCN(id = "production.data", value = "§a产出速率：%s§a mB/t")
public class SteamBoilerBlockProvider extends MachineInfoProvider<CompoundTag> {

    public SteamBoilerBlockProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<SteamBoilerMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("steam_boiler_info"), SteamBoilerMachine.class);
        }

        @Override
        protected CompoundTag write(SteamBoilerMachine machine) {
            CompoundTag data = new CompoundTag();
            data.putBoolean("isBurning", machine.getWorkLogic().isWorking());
            data.putBoolean("hasWater", !machine.isHasNoWater());
            data.putLong("steamProduction", machine.getTotalSteamOutput());
            data.putInt("currentTemperature", machine.getCurrentTemperature());
            data.putInt("maxTemperature", machine.getMaxTemperature());
            return data;
        }
    }

    @Override
    protected void addTooltip(CompoundTag capData, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        boolean isBurning = capData.getBooleanOr("isBurning", false);
        boolean hasWater = capData.getBooleanOr("hasWater", false);
        long production = capData.getLongOr("steamProduction", 0);
        int temperature = capData.getIntOr("currentTemperature", 0);
        int maxTemperature = capData.getIntOr("maxTemperature", 0);

        boolean makingSteam = hasWater && temperature >= 100;

        // Determine the first section
        MutableComponent root;
        if (isBurning && temperature < maxTemperature) {
            // Heating up
            root = Component.translatable("gtpm.machine.boiler.info.heating.up");
        } else if (!isBurning && temperature > 0) {
            // Cooling down
            root = Component.translatable("gtpm.machine.boiler.info.cooling.down");
        } else {
            root = null; // neither heating nor cooling, is either max temperature or temperature of zero
        }

        // Determine the second section
        MutableComponent extra;
        if (makingSteam) {
            // Producing some amount of steam
            extra = Component.translatable("gtpm.machine.boiler.info.production.data",
                    Component.literal(NumberUtils.formatGrouped(production / 10))
                            .withStyle(ChatFormatting.GREEN));
            if (root != null) {
                // append some nice separation here to the root
                extra = Component.literal(" | ").append(extra);
            }
        } else if (temperature > 0 && temperature < 100) {
            // Still warming up (or cooling down)
            extra = Component.literal(String.format(" (%s%%)", temperature))
                    // Either heating up or cooling down
                    .withStyle(isBurning ? ChatFormatting.RED : ChatFormatting.BLUE);
        } else {
            // Nothing to add
            extra = null;
        }

        if (root != null && extra != null) {
            tooltip.add(root.append(extra));
        } else if (root != null) {
            tooltip.add(root);
        } else if (extra != null) {
            tooltip.add(extra);
        }
    }
}
