package com.modularmc.gtpm.common.pipelike.cable;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.properties.WireProperties;
import com.modularmc.gtpm.api.pipenet.LevelPipeNet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedDataType;

public class LevelEnergyNet extends LevelPipeNet<WireProperties, EnergyNet> {

    private static final SavedDataType<LevelEnergyNet> TYPE = levelType(GTPM.id("gtceu_energy_net"), LevelEnergyNet::new);

    public static LevelEnergyNet getOrCreate(ServerLevel serverLevel) {
        return serverLevel.getDataStorage().computeIfAbsent(TYPE);
    }

    public LevelEnergyNet(ServerLevel serverLevel) {
        super(serverLevel);
    }

    @Override
    protected EnergyNet createNetInstance() {
        return new EnergyNet(this);
    }
}
