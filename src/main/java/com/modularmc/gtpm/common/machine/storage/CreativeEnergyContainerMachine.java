package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IEnergyContainer;
import com.modularmc.gtpm.api.capability.ILaserContainer;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IFancyUIMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.common.gui.creative.CreativeEnergyPage;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

@TransVariants(keyPrefix = "gtpm.creative.energy",
               value = {
                       @Variant(id = "amperage",
                                source = "Amperage (A)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "电流（A）")),
                       @Variant(id = "sink",
                                source = "Sink",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "吸收")),
                       @Variant(id = "source",
                                source = "Source",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "输出")),
                       @Variant(id = "voltage",
                                source = "Voltage (EU)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "电压（EU）")),
                       @Variant(id = "tier",
                                source = "Voltage Tier",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选择电压等级")),
                       @Variant(id = "average",
                                source = "Average Power",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "平均功率")),
               })
public class CreativeEnergyContainerMachine extends MetaMachine
                                            implements ITieredMachine, ILaserContainer, IFancyUIMachine {

    @SaveField
    @SyncToClient
    private long voltage = 0;
    @SaveField
    @SyncBoth
    private int amps = 1;
    @SaveField
    @SyncToClient
    private int setTier = 0;
    @SaveField
    @SyncBoth
    private boolean active = false;
    @SaveField
    @SyncBoth
    private boolean source = true;
    @SaveField
    private long energyIOPerSec = 0;
    @SyncToClient
    private long lastAverageEnergyIOPerTick = 0;
    private long ampsReceived = 0;
    private boolean doExplosion = false;

    public CreativeEnergyContainerMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    //////////////////////////////////////
    // ***** Initialization ******//
    //////////////////////////////////////

    @Override
    public void onLoad() {
        super.onLoad();
        subscribeServerTick(this::updateEnergyTick);
    }

    //////////////////////////////////////
    // ********** MISC ***********//
    //////////////////////////////////////

    protected void updateEnergyTick() {
        if (getOffsetTimer() % 20 == 0) {
            this.setIOSpeed(energyIOPerSec / 20);
            energyIOPerSec = 0;
            if (doExplosion) {
                getLevel().explode(null, getBlockPos().getX() + 0.5, getBlockPos().getY() + 0.5,
                        getBlockPos().getZ() + 0.5,
                        1, Level.ExplosionInteraction.NONE);
                doExplosion = false;
            }
        }
        ampsReceived = 0;
        if (!active || !source || voltage <= 0 || amps <= 0) return;
        long ampsUsed = 0;
        for (var facing : GTUtil.DIRECTIONS) {
            var opposite = facing.getOpposite();
            IEnergyContainer container = GTCapabilityHelper.getEnergyContainer(getLevel(),
                    getBlockPos().relative(facing),
                    opposite);
            // Try to get laser capability
            if (container == null)
                container = GTCapabilityHelper.getLaser(getLevel(), getBlockPos().relative(facing), opposite);

            if (container != null && container.inputsEnergy(opposite) && container.getEnergyCanBeInserted() > 0) {
                ampsUsed += container.acceptEnergyFromNetwork(opposite, voltage, amps - ampsUsed);
                if (ampsUsed >= amps) {
                    break;
                }
            }
        }
        energyIOPerSec += ampsUsed * voltage;
    }

    @Override
    public long acceptEnergyFromNetwork(Direction side, long voltage, long amperage) {
        if (source || !active || ampsReceived >= amps) {
            return 0;
        }
        if (voltage > this.voltage) {
            if (doExplosion)
                return 0;
            doExplosion = true;
            return Math.min(amperage, getInputAmperage() - ampsReceived);
        }
        long amperesAccepted = Math.min(amperage, getInputAmperage() - ampsReceived);
        if (amperesAccepted > 0) {
            ampsReceived += amperesAccepted;
            energyIOPerSec += amperesAccepted * voltage;
            return amperesAccepted;
        }
        return 0;
    }

    @Override
    public boolean inputsEnergy(Direction side) {
        return !source;
    }

    @Override
    public boolean outputsEnergy(Direction side) {
        return source;
    }

    @Override
    public long changeEnergy(long differenceAmount) {
        if (source || !active) {
            return 0;
        }
        energyIOPerSec += differenceAmount;
        return differenceAmount;
    }

    @Override
    public long getEnergyStored() {
        return 69;
    }

    @Override
    public long getEnergyCapacity() {
        return 420;
    }

    @Override
    public long getInputAmperage() {
        return source ? 0 : amps;
    }

    @Override
    public long getInputVoltage() {
        return source ? 0 : voltage;
    }

    @Override
    public long getOutputVoltage() {
        return source ? voltage : 0;
    }

    @Override
    public long getOutputAmperage() {
        return source ? amps : 0;
    }

    public void setIOSpeed(long energyIOPerSec) {
        if (this.lastAverageEnergyIOPerTick != energyIOPerSec) {
            this.lastAverageEnergyIOPerTick = energyIOPerSec;
            syncDataHolder.markClientSyncFieldDirty("lastAverageEnergyIOPerTick");
        }
    }

    @RPCMethod
    public void setCreativeEnergyVoltage(long voltage) {
        this.voltage = voltage;
        this.setTier = GTUtil.getTierByVoltage(voltage);
        syncDataHolder.markClientSyncFieldDirty("voltage");
        syncDataHolder.markClientSyncFieldDirty("setTier");
    }

    private void setSource(boolean source) {
        if (this.source == source) {
            return;
        }
        this.source = source;
        applySourceMode();
    }

    @ServerFieldChangeListener(fieldName = "source")
    private void applySourceMode() {
        if (source) {
            this.voltage = 0;
            this.amps = 0;
            this.setTier = 0;
        } else {
            this.voltage = GTValues.V[14];
            this.amps = Integer.MAX_VALUE;
            this.setTier = 14;
        }
    }

    @RPCMethod
    public void setCreativeEnergyTier(int tier) {
        setTier = tier;
        voltage = GTValues.VEX[tier];
        syncDataHolder.markClientSyncFieldDirty("setTier");
        syncDataHolder.markClientSyncFieldDirty("voltage");
    }

    //////////////////////////////////////
    // *********** GUI ***********//
    //////////////////////////////////////

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        var page = new CreativeEnergyPage(() -> active, value -> active = value, () -> source, this::setSource);
        page.voltage(() -> voltage, value -> {
            setCreativeEnergyVoltage(value);
            shell.getHolder(this).getMachine().rpcToServer("setCreativeEnergyVoltage", value);
        });
        page.tiers(shell, () -> setTier, tier -> {
            setCreativeEnergyTier(tier);
            shell.getHolder(this).getMachine().rpcToServer("setCreativeEnergyTier", tier);
        });
        page.amperage(() -> amps, value -> amps = value);
        page.average(() -> lastAverageEnergyIOPerTick);
        return page;
    }

    @Override
    public int getPageWidth() {
        return CreativeEnergyPage.LONG_WIDTH;
    }

    @Override
    public int getPageHeight() {
        return CreativeEnergyPage.HEIGHT;
    }

    @Override
    public boolean hasPlayerInventory() {
        return false;
    }
}
