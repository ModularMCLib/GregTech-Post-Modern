package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.capability.IOpticalComputationProvider;
import com.modularmc.gtpm.api.computation.ComputationConsumer;
import com.modularmc.gtpm.api.computation.ComputationPort;
import com.modularmc.gtpm.api.computation.ComputationPortPolicy;
import com.modularmc.gtpm.api.computation.ComputationProducer;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.common.computation.ComputationNetworkManager;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class ComputationPortTrait extends MachineTrait implements ComputationPort, IOpticalComputationProvider,
                                  Comparable<ComputationPortTrait> {

    public static final MachineTraitType<ComputationPortTrait> TYPE = new MachineTraitType<>(
            ComputationPortTrait.class);

    private final ComputationPortPolicy policy;
    private final @Nullable ComputationProducer producer;
    private final @Nullable ComputationConsumer consumer;

    public ComputationPortTrait(MetaMachine machine, ComputationPortPolicy policy) {
        this(machine, policy, null, null);
    }

    public ComputationPortTrait(MetaMachine machine, ComputationPortPolicy policy,
                                @Nullable ComputationProducer producer, @Nullable ComputationConsumer consumer) {
        super(machine);
        this.policy = policy;
        this.producer = producer;
        this.consumer = consumer;
    }

    @Override
    public MachineTraitType<?> getTraitType() {
        return TYPE;
    }

    @Override
    public ComputationPortPolicy getComputationPortPolicy() {
        return policy;
    }

    @Override
    public Optional<ComputationProducer> getComputationProducer() {
        return Optional.ofNullable(producer);
    }

    @Override
    public Optional<ComputationConsumer> getComputationConsumer() {
        return Optional.ofNullable(consumer);
    }

    @Override
    public long requestCWUt(long cwut, boolean simulate) {
        return getLevel() instanceof ServerLevel level ?
                ComputationNetworkManager.get(level).requestCWUt(this, cwut, simulate) : 0;
    }

    @Override
    public long getMaxCWUt() {
        return getLevel() instanceof ServerLevel level ? ComputationNetworkManager.get(level).getMaxCWUt(this) : 0;
    }

    @Override
    public boolean canBridge() {
        return getComputationProducer().map(ComputationProducer::canBridgeComputation).orElse(true);
    }

    public BlockPos getPortPos() {
        return getBlockPos();
    }

    @Override
    public void onOpticalRouteChanged() {
        if (getLevel() instanceof ServerLevel serverLevel) {
            ComputationNetworkManager.get(serverLevel).markTopologyDirty();
        }
    }

    @Override
    public void onMachineLoad() {
        if (getLevel() instanceof ServerLevel serverLevel) {
            ComputationNetworkManager.get(serverLevel).registerPort(this);
        }
    }

    @Override
    public void onMachineUnload() {
        if (getLevel() instanceof ServerLevel serverLevel) {
            ComputationNetworkManager.get(serverLevel).unregisterPort(this);
        }
    }

    @Override
    public int compareTo(@NotNull ComputationPortTrait other) {
        return Long.compare(getBlockPos().asLong(), other.getBlockPos().asLong());
    }
}
