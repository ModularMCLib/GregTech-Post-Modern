package com.modularmc.gtpm.common.item;

import com.modularmc.gtpm.api.block.PipeBlock;
import com.modularmc.gtpm.api.item.PipeBlockItem;
import com.modularmc.gtpm.common.block.LaserPipeBlock;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
public class LaserPipeBlockItem extends PipeBlockItem {

    public LaserPipeBlockItem(PipeBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    public LaserPipeBlock getBlock() {
        return (LaserPipeBlock) super.getBlock();
    }

}
