package com.modularmc.gtpm.common.pipelike.duct;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.pipenet.LevelPipeNet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedDataType;

public class LevelDuctPipeNet extends LevelPipeNet<DuctPipeProperties, DuctPipeNet> {

    private static final SavedDataType<LevelDuctPipeNet> TYPE = levelType(GTPM.id("gtceu_duct_pipe_net"), LevelDuctPipeNet::new);

    public static LevelDuctPipeNet getOrCreate(ServerLevel serverLevel) {
        return serverLevel.getDataStorage().computeIfAbsent(TYPE);
    }

    public LevelDuctPipeNet(ServerLevel serverLevel) {
        super(serverLevel);
    }

    @Override
    protected DuctPipeNet createNetInstance() {
        return new DuctPipeNet(this);
    }
}
