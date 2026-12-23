package com.modularmc.gtpm.api.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTProgressBarElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableEnergyContainer;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.machine.trait.EnvironmentalExplosionTrait;

import com.lowdragmc.lowdraglib2.gui.ui.data.FillDirection;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

import lombok.Getter;

import java.util.function.Function;

public class TieredEnergyMachine extends MetaMachine implements ITieredMachine {

    public static final long DEFAULT_AMPERAGE = 1L;

    @SaveField
    @SyncToClient
    public final NotifiableEnergyContainer energyContainer;
    @Getter
    protected final EnvironmentalExplosionTrait environmentalExplosionTrait;
    private int comparatorSignal;

    public TieredEnergyMachine(BlockEntityCreationInfo info,
                               NotifiableEnergyContainer energyContainer) {
        this(info, machine -> energyContainer);
    }

    public TieredEnergyMachine(BlockEntityCreationInfo info,
                               Function<TieredEnergyMachine, NotifiableEnergyContainer> energyContainer) {
        super(info);
        this.energyContainer = attachTrait(energyContainer.apply(this));
        this.energyContainer.addChangedListener(this::updateComparator);
        int tier = getTier();
        environmentalExplosionTrait = attachTrait(new EnvironmentalExplosionTrait(tier, tier * 10,
                () -> this.energyContainer.getEnergyStored() > 0));
    }

    public TieredEnergyMachine(BlockEntityCreationInfo info) {
        this(info, TieredEnergyMachine::createContainer);
    }

    private NotifiableEnergyContainer createContainer() {
        long voltage = getTierVoltage();
        long amperage = getMaxInputOutputAmperage();
        return isEnergyEmitter() ?
                NotifiableEnergyContainer.emitterContainer(voltage * 64L, voltage, amperage) :
                NotifiableEnergyContainer.receiverContainer(voltage * 64L, voltage, amperage);
    }

    //////////////////////////////////////
    // ********** MISC ***********//
    //////////////////////////////////////
    @Override
    public void onLoad() {
        super.onLoad();
        comparatorSignal = getAnalogOutputSignal();
    }

    private void updateComparator() {
        if (!(getLevel() instanceof ServerLevel level)) return;
        int signal = getAnalogOutputSignal();
        if (signal == comparatorSignal) return;
        comparatorSignal = signal;
        level.updateNeighbourForOutputSignal(getBlockPos(), getBlockState().getBlock());
    }

    @Override
    public int getAnalogOutputSignal() {
        long energyStored = energyContainer.getEnergyStored();
        long energyCapacity = energyContainer.getEnergyCapacity();
        float f = energyCapacity == 0L ? 0.0f : energyStored / (energyCapacity * 1.0f);
        return Mth.floor(f * 14.0f) + (energyStored > 0 ? 1 : 0);
    }

    /**
     * Determines max input or output amperage used by this meta tile entity
     * if emitter, it determines size of energy packets it will emit at once
     * if receiver, it determines max input energy per request
     *
     * @return max amperage received or emitted by this machine
     */
    protected long getMaxInputOutputAmperage() {
        return DEFAULT_AMPERAGE;
    }

    /**
     * Determines if this meta tile entity is in energy receiver or emitter mode
     *
     * @return true if machine emits energy to network, false it it accepts energy from network
     */
    protected boolean isEnergyEmitter() {
        return false;
    }

    /**
     * Create an LDLib2 energy bar element.
     */
    protected GTProgressBarElement createEnergyBar() {
        var progressBar = bindEnergyBar(new GTProgressBarElement())
                .setProgressTexture(IGuiTexture.EMPTY, GuiTextures.ENERGY_BAR_BASE)
                .setFillDirection(FillDirection.DOWN_TO_UP);
        progressBar.style(style -> style.backgroundTexture(GuiTextures.ENERGY_BAR_BACKGROUND));
        return UITemplate.setBounds(progressBar, 0, 0, 18, 60);
    }

    /**
     * Binds a parsed LDLib2 energy bar to this machine's energy container.
     */
    protected GTProgressBarElement bindEnergyBar(GTProgressBarElement progressBar) {
        return progressBar.setProgressSupplier(this::getEnergyProgress);
    }

    private double getEnergyProgress() {
        long energyCapacity = energyContainer.getEnergyCapacity();
        if (energyCapacity == 0L) {
            return 0.0;
        }
        return energyContainer.getEnergyStored() * 1.0 / energyCapacity;
    }
}
