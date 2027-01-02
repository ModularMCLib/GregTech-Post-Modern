package com.modularmc.gtpm.api.item;

import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.block.PipeBlock;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.pipenet.IPipeNode;
import com.modularmc.gtpm.common.machine.owner.MachineOwner;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class MetaMachineItem extends BlockItem {

    public MetaMachineItem(MetaMachineBlock block, Properties properties) {
        super(block, properties);
    }

    public MachineDefinition getDefinition() {
        return ((MetaMachineBlock) getBlock()).getDefinition();
    }

    @Override
    @SuppressWarnings({ "rawtypes", "unchecked" })
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null && !MachineOwner.canPlace(context.getPlayer())) return false;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = context.getClickedFace();

        boolean superVal = super.placeBlock(context, state);

        if (superVal && !level.isClientSide()) {
            BlockPos possiblePipe = pos.offset(side.getOpposite().getUnitVec3i());
            Block block = level.getBlockState(possiblePipe).getBlock();
            if (block instanceof PipeBlock<?, ?, ?>) {
                IPipeNode pipeTile = ((PipeBlock<?, ?, ?>) block).getPipeTile(level, possiblePipe);
                if (pipeTile != null && ((PipeBlock<?, ?, ?>) block).canPipeConnectToBlock(pipeTile,
                        side.getOpposite(), level, pos)) {
                    pipeTile.setConnection(side, true, false);
                }
            }
        }
        return superVal;
    }
}
