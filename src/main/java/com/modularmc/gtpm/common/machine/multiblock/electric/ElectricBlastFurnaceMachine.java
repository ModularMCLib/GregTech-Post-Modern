package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.MachineFactory;
import com.modularmc.gtpm.api.machine.multiblock.ProcessingMultiblockMachine;
import com.modularmc.gtpm.api.multiblock.StructureTier;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import com.modularmc.mmclutils.utils.NumberUtils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import java.util.List;

@NullMarked
public class ElectricBlastFurnaceMachine extends ProcessingMultiblockMachine {

    public static final MachineFactory FACTORY = new MachineFactory(ElectricBlastFurnaceMachine::new,
            ProcessingMultiblockMachine.FACTORY.overclock(), ICoilType.BLAST_FURNACE);

    public ElectricBlastFurnaceMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public ModifierFunction overclockRecipe(GTRecipe recipe) {
        return getTier(StructureTier.COIL).blastOverclock(this, recipe);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (isFormed()) {
            int heat = getTier(StructureTier.COIL).blastTemperature(getVoltageTier());
            textList.add(Component.translatable("gtpm.multiblock.blast_furnace.max_temperature",
                    Component.literal(NumberUtils.formatGrouped(heat) + " K").withStyle(ChatFormatting.RED)));
        }
    }
}
