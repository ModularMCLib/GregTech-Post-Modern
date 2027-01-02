package com.modularmc.gtpm.api.item;

import com.modularmc.gtpm.api.block.MaterialPipeBlock;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class MaterialPipeBlockItem extends PipeBlockItem {

    public MaterialPipeBlockItem(MaterialPipeBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    public MaterialPipeBlock getBlock() {
        return (MaterialPipeBlock) super.getBlock();
    }

    @Override
    public Component getName(ItemStack stack) {
        return getBlock().getName();
    }
}
