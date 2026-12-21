package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.fancy.TooltipsPanel;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMaintenanceMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockDisplayText;
import com.modularmc.gtpm.common.machine.trait.FluidDrillLogic;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.Fluid;

import org.jetbrains.annotations.NotNull;

import java.util.List;

@TransVariants(keyPrefix = "gtpm.multiblock.fluid_rig",
               value = {
                       @Variant(id = "drilled_fluid",
                                source = "Fluid: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "流体：%s")),
                       @Variant(id = "fluid_amount",
                                source = "Pumping Rate: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "抽取速率：%s")),
                       @Variant(id = "no_fluid_in_area",
                                source = "None in Area.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "区域内没有。")),
                       @Variant(id = "vein_depletion",
                                source = "Vein Size: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "矿脉大小：%s")),
                       @Variant(id = "vein_depleted",
                                source = "Vein Depleted.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "矿脉已枯竭")),
               })
public class FluidDrillMachine extends MiningMultiblockMachine {

    public FluidDrillMachine(BlockEntityCreationInfo info) {
        super(info, new FluidDrillLogic());
    }

    @NotNull
    @Override
    public FluidDrillLogic getRecipeLogic() {
        return (FluidDrillLogic) super.getRecipeLogic();
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        if (!isFormed()) {
            MultiblockDisplayText.builder(textList, false);
            return;
        }
        addMiningPowerLine(textList);
        var logic = getRecipeLogic();
        Fluid veinFluid = logic.getVeinFluid();
        Component fluidInfo = veinFluid == null ?
                Component.translatable("gtpm.multiblock.fluid_rig.no_fluid_in_area").withStyle(ChatFormatting.RED) :
                veinFluid.getFluidType().getDescription().copy().withStyle(ChatFormatting.GREEN);
        textList.add(Component.translatable("gtpm.multiblock.fluid_rig.drilled_fluid", fluidInfo)
                .withStyle(ChatFormatting.GRAY));
        if (veinFluid != null) {
            float tickRate = getLevel().tickRateManager().tickrate();
            float fluidPerSecond = Mth.floor(logic.getFluidToProduce() * tickRate / FluidDrillLogic.MAX_PROGRESS);
            Component amountInfo = Component.literal(NumberUtils.formatGrouped(fluidPerSecond) + " mB/s")
                    .withStyle(ChatFormatting.BLUE);
            textList.add(Component.translatable("gtpm.multiblock.fluid_rig.fluid_amount", amountInfo)
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    public static int getRigMultiplier(int tier) {
        if (tier == GTValues.MV)
            return 1;
        if (tier == GTValues.HV)
            return 16;
        if (tier == GTValues.EV)
            return 64;
        return 1;
    }

    @Override
    public void attachTooltips(TooltipsPanel tooltipsPanel) {
        for (IMultiPart part : getParts()) {
            if (part instanceof IMaintenanceMachine maintenanceMachine) {
                maintenanceMachine.attachMaintenanceTooltips(tooltipsPanel);
            }
        }
    }
}
