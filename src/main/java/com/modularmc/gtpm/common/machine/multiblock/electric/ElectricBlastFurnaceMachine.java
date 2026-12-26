package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.MachineFactory;
import com.modularmc.gtpm.api.machine.multiblock.ProcessingMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import java.util.List;

import static com.modularmc.gtpm.common.data.GTStructureTiers.COIL;

@NullMarked
public class ElectricBlastFurnaceMachine extends ProcessingMultiblockMachine {

    public static final MachineFactory FACTORY = new MachineFactory(ElectricBlastFurnaceMachine::new,
            ProcessingMultiblockMachine.FACTORY.overclock(), COIL.blastFurnace.tips());

    public ElectricBlastFurnaceMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public ModifierFunction overclockRecipe(GTRecipe recipe) {
        return COIL.blastOverclock(this, recipe);
    }

    @Trans(source = "Heat Capacity: %s",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "热容：%s"))
    private static final String MAX_TEMPERATURE_KEY = "gtpm.multiblock.blast_furnace.max_temperature";

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (isFormed()) {
            int heat = COIL.blastTemperature(this);
            textList.add(Component.translatable(MAX_TEMPERATURE_KEY,
                    Component.literal(NumberUtils.formatGrouped(heat) + " K").withStyle(ChatFormatting.RED)));
        }
    }
}
