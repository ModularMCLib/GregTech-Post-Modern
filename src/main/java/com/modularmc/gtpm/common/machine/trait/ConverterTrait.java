package com.modularmc.gtpm.common.machine.trait;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.compat.FeCompat;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.machine.trait.MachineTrait;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.machine.trait.NotifiableEnergyContainer;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.machine.electric.ConverterMachine;

import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import lombok.Getter;

import java.util.List;

public class ConverterTrait extends NotifiableEnergyContainer {

    /**
     * If TRUE, the front facing of the machine will OUTPUT EU, other sides INPUT FE.
     * If FALSE, the front facing of the machine will OUTPUT FE, other sides INPUT EU.
     */
    @Getter
    @SaveField
    @SyncToClient
    @RerenderOnChanged
    private boolean feToEu;
    @Getter
    private final int amps;
    @Getter
    private final long voltage;
    @Getter
    private final FEContainer feContainer;

    public ConverterTrait(ConverterMachine machine, int tier, int amps) {
        super(GTValues.V[tier] * 16 * amps, GTValues.V[tier], amps,
                GTValues.V[tier], amps);
        this.amps = amps;
        this.voltage = GTValues.V[tier];
        setSideInputCondition(side -> !feToEu && side != getMachine().getFrontFacing());
        setSideOutputCondition(side -> feToEu && side == getMachine().getFrontFacing());
        this.feContainer = machine.attachTrait(new FEContainer());
    }

    @Override
    public ConverterMachine getMachine() {
        return (ConverterMachine) super.getMachine();
    }

    @Override
    protected List<Class<?>> validMachineClasses() {
        return List.of(ConverterMachine.class);
    }

    ////////////////////////////////
    // ***** Initialization ******//
    ////////////////////////////////

    public void setFeToEu(boolean feToEu) {
        this.feToEu = feToEu;
        setRenderState(getRenderState().setValue(GTMachineModelProperties.IS_FE_TO_EU, feToEu));
        getMachine().notifyBlockUpdate();
    }

    //////////////////////////////
    // ********* logic *********//
    //////////////////////////////
    public void checkOutputSubscription() {
        outputSubs = getMachine().subscribeServerTick(outputSubs, this::serverTick);
    }

    @Override
    public void serverTick() {
        if (feToEu) { // output eu
            super.serverTick();
        } else { // output fe
            var fontFacing = getMachine().getFrontFacing();
            var energyContainer = GTCapabilityHelper.getForgeEnergy(getLevel(),
                    getBlockPos().relative(fontFacing), fontFacing.getOpposite());
            if (energyContainer != null) {
                var energyUsed = FeCompat.insertEu(energyContainer,
                        Math.min(getEnergyStored(), voltage * amps), null);
                if (energyUsed > 0) {
                    setEnergyStored(getEnergyStored() - energyUsed);
                }
            }
        }
    }

    //////////////////////////////
    // ***** Forge Energy ******//
    //////////////////////////////

    public class FEContainer extends MachineTrait implements EnergyHandler {

        public static final MachineTraitType<FEContainer> TYPE = new MachineTraitType<>(FEContainer.class);

        @Override
        public MachineTraitType<FEContainer> getTraitType() {
            return TYPE;
        }

        private long pendingEu;
        private final SnapshotJournal<Long> journal = new SnapshotJournal<>() {

            @Override
            protected Long createSnapshot() {
                return pendingEu;
            }

            @Override
            protected void revertToSnapshot(Long previous) {
                pendingEu = previous;
            }

            @Override
            protected void onRootCommit(Long previous) {
                long amount = pendingEu;
                pendingEu = 0;
                addEnergy(amount);
            }
        };

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            if (!feToEu) return 0;
            int ratio = FeCompat.ratio(true);
            long accepted = Math.min(getEnergyCanBeInserted() - pendingEu, amount / ratio);
            if (accepted <= 0) return 0;
            journal.updateSnapshots(transaction);
            pendingEu += accepted;
            return (int) (accepted * ratio);
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            return 0;
        }

        @Override
        public long getAmountAsLong() {
            return FeCompat.toFeLong(getEnergyStored() + pendingEu, FeCompat.ratio(feToEu));
        }

        @Override
        public long getCapacityAsLong() {
            return FeCompat.toFeLong(getEnergyCapacity(), FeCompat.ratio(feToEu));
        }
    }
}
