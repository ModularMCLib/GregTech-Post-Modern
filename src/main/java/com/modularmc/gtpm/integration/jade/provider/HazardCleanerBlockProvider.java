package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.trait.hazard.EnvironmentalHazardCleanerTrait;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.nbt.FloatTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransKey("gtpm.jade.cleaned_this_second")
@EnUS("Cleaned hazard: %s/s")
@ZhCN("污染清理速率：%s/s")
public class HazardCleanerBlockProvider extends
                                        MachineTraitProvider.WithServerData<EnvironmentalHazardCleanerTrait, FloatTag> {

    public HazardCleanerBlockProvider() {
        super(new ServerData());
    }

    public static final class ServerData extends MachineTraitProvider.Data<EnvironmentalHazardCleanerTrait, FloatTag> {

        public ServerData() {
            super(GTPM.id("hazard_cleaner_provider"), EnvironmentalHazardCleanerTrait.TYPE, FloatTag.class);
        }

        @Override
        protected FloatTag write(EnvironmentalHazardCleanerTrait capability) {
            return FloatTag.valueOf(capability.getRemovedLastSecond());
        }
    }

    @Override
    protected void addTooltip(FloatTag capData, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        float cleaned = capData.value();
        if (cleaned > 0) {
            tooltip.add(Component.translatable("gtpm.jade.cleaned_this_second", cleaned));
        }
    }
}
