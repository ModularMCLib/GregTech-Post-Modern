package com.modularmc.gtpm.common.pipelike.optical;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.pipenet.LevelPipeNet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedDataType;

public class LevelOpticalPipeNet extends LevelPipeNet<OpticalPipeProperties, OpticalPipeNet> {

    private static final SavedDataType<LevelOpticalPipeNet> TYPE = levelType(GTPM.id("gtceu_optical_pipe_net"), LevelOpticalPipeNet::new);

    private ResearchNetwork research;

    public ResearchNetwork research() {
        if (research == null) research = new ResearchNetwork();
        return research;
    }

    public void invalidateResearch() {
        if (research != null) research.invalidate(null);
    }

    public static LevelOpticalPipeNet getOrCreate(ServerLevel serverLevel) {
        return serverLevel.getDataStorage().computeIfAbsent(TYPE);
    }

    public LevelOpticalPipeNet(ServerLevel level) {
        super(level);
    }

    @Override
    protected OpticalPipeNet createNetInstance() {
        return new OpticalPipeNet(this);
    }
}
