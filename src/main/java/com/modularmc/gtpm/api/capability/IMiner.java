package com.modularmc.gtpm.api.capability;

import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

@TransPrefix(valuePrefix = "gtpm")
@VariantEnUS(id = "machine.miner.startx", value = "sX: %d")
@VariantZhCN(id = "machine.miner.startx", value = "sX：%d")
@VariantEnUS(id = "machine.miner.starty", value = "sY: %d")
@VariantZhCN(id = "machine.miner.starty", value = "sY：%d")
@VariantEnUS(id = "machine.miner.startz", value = "sZ: %d")
@VariantZhCN(id = "machine.miner.startz", value = "sZ：%d")
@VariantEnUS(id = "machine.miner.minex", value = "mX: %d")
@VariantZhCN(id = "machine.miner.minex", value = "mX：%d")
@VariantEnUS(id = "machine.miner.miney", value = "mY: %d")
@VariantZhCN(id = "machine.miner.miney", value = "mY：%d")
@VariantEnUS(id = "machine.miner.minez", value = "mZ: %d")
@VariantZhCN(id = "machine.miner.minez", value = "mZ：%d")
@VariantEnUS(id = "machine.miner.radius", value = "Radius: %d")
@VariantZhCN(id = "machine.miner.radius", value = "半径：%d")
@VariantEnUS(id = "machine.miner.chunkradius", value = "Chunk Radius: %d")
@VariantZhCN(id = "machine.miner.chunkradius", value = "区块半径：%d")
@VariantEnUS(id = "multiblock.large_miner.done", value = "Done!")
@VariantZhCN(id = "multiblock.large_miner.done", value = "完成！")
@VariantEnUS(id = "multiblock.large_miner.working", value = "Working...")
@VariantZhCN(id = "multiblock.large_miner.working", value = "工作中……")
@VariantEnUS(id = "multiblock.large_miner.invfull", value = "Inventory Full!")
@VariantZhCN(id = "multiblock.large_miner.invfull", value = "存储空间已满！")
@VariantEnUS(id = "multiblock.large_miner.radius", value = "Radius: §a%d§r Blocks")
@VariantZhCN(id = "multiblock.large_miner.radius", value = "半径：§a%d§r格")
@VariantEnUS(id = "multiblock.large_miner.errorradius", value = "§cCannot change radius while working!")
@VariantZhCN(id = "multiblock.large_miner.errorradius", value = "§c工作中不能调整半径！")
@VariantEnUS(id = "multiblock.large_miner.needsfluid", value = "Needs Drilling Fluid")
@VariantZhCN(id = "multiblock.large_miner.needsfluid", value = "需要钻井液")
public interface IMiner extends IRecipeLogicMachine {

    boolean drainInput(boolean simulate);

    static int getWorkingArea(int maximumRadius) {
        return maximumRadius * 2 + 1;
    }
}
