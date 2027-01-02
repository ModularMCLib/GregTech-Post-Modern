package com.modularmc.gtpm.common.pipelike.laser;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.pipenet.LevelPipeNet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedDataType;

public class LevelLaserPipeNet extends LevelPipeNet<LaserPipeProperties, LaserPipeNet> {

    private static final SavedDataType<LevelLaserPipeNet> TYPE = levelType(GTPM.id("gtceu_laser_pipe_net"), LevelLaserPipeNet::new);

    public static LevelLaserPipeNet getOrCreate(ServerLevel serverLevel) {
        return serverLevel.getDataStorage().computeIfAbsent(TYPE);
    }

    public LevelLaserPipeNet(ServerLevel serverLevel) {
        super(serverLevel);
    }

    @Override
    protected LaserPipeNet createNetInstance() {
        return new LaserPipeNet(this);
    }
}
