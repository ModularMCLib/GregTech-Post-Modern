package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import com.modularmc.mmclutils.utils.NumberUtils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import java.util.List;

@NullMarked
public class ElectricBlastFurnaceMachine extends CoilWorkableElectricMultiblockMachine {

    public ElectricBlastFurnaceMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public ModifierFunction overclockRecipe(GTRecipe recipe) {
        return getCoilType().blastOverclock(this, recipe);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (isFormed()) {
            int heat = getCoilType().blastTemperature(getTier());
            textList.add(Component.translatable("gtpm.multiblock.blast_furnace.max_temperature",
                    Component.literal(NumberUtils.formatGrouped(heat) + " K").withStyle(ChatFormatting.RED)));
        }
    }
}
