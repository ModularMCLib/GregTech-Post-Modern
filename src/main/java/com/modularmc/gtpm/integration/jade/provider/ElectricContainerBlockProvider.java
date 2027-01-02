package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IEnergyInfoProvider;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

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
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.JadeUI;
import snownee.jade.api.view.ProgressView;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;

@TransKey("gtpm.jade.energy_stored")
@EnUS("%d / %d EU")
@ZhCN("%d / %d EU")
public class ElectricContainerBlockProvider extends CapabilityBlockProvider {

    public ElectricContainerBlockProvider() {
        super(new ServerData());
    }

    public static final class ServerData extends CapabilityBlockProvider.Data<IEnergyInfoProvider> {

        public ServerData() {
            super(GTPM.id("electric_container_provider"));
        }

        @Override
        protected @Nullable IEnergyInfoProvider getCapability(Level level, BlockPos pos, @Nullable Direction side) {
            return GTCapabilityHelper.getEnergyInfoProvider(level, pos, side);
        }

        @Override
        protected void write(CompoundTag data, IEnergyInfoProvider capability) {
            data.putByteArray("Energy", capability.getEnergyInfo().stored().toByteArray());
            data.putByteArray("MaxEnergy", capability.getEnergyInfo().capacity().toByteArray());
        }

        @Override
        protected boolean allowDisplaying(IEnergyInfoProvider capability) {
            return !capability.isOneProbeHidden();
        }
    }

    @Override
    protected void addTooltip(CompoundTag capData, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        var stored = capData.getByteArray("Energy").orElse(null);
        var capacity = capData.getByteArray("MaxEnergy").orElse(null);
        if (stored == null || capacity == null || stored.length == 0 || capacity.length == 0) return;
        var energy = new BigInteger(stored);
        var maxEnergy = new BigInteger(capacity);
        if (maxEnergy.compareTo(BigInteger.ZERO) <= 0) return;
        var threshold = BigInteger.valueOf((long) 1e12);
        var energyStr = FormattingUtil.formatNumberOrSic(energy, threshold);
        var maxEnergyStr = FormattingUtil.formatNumberOrSic(maxEnergy, threshold);
        var progress = getProgress(energy, maxEnergy);

        var part = ProgressView.Part.of(progress, 0xFFEEE600);
        var text = Component.translatable("gtpm.jade.energy_stored", energyStr, maxEnergyStr).withColor(0xFFFFFF);
        tooltip.add(JadeUI.progress(new ProgressView(part, text, JadeUI.progressStyle(), BoxStyle.viewGroup())));
    }

    protected float getProgress(BigInteger progress, BigInteger maxProgress) {
        return new BigDecimal(progress).divide(new BigDecimal(maxProgress), MathContext.DECIMAL32).floatValue();
    }
}
