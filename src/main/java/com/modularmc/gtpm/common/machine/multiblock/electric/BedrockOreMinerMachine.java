package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.data.worldgen.bedrockore.WeightedMaterial;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.machine.fancyconfigurator.VoidingModeConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockDisplayText;
import com.modularmc.gtpm.common.machine.trait.BedrockOreMinerLogic;
import com.modularmc.gtpm.common.machine.trait.FluidDrillLogic;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.NotNull;

import java.util.List;

@TransVariants(keyPrefix = "gtpm.multiblock.ore_rig",
               value = {
                       @Variant(id = "drilled_ore_entry",
                                source = " - %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = " - %s")),
                       @Variant(id = "drilled_ores_list",
                                source = "Ores:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "矿石：")),
                       @Variant(id = "ore_amount",
                                source = "Drilling Rate: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "钻进速率：%s")),
               })
public class BedrockOreMinerMachine extends MiningMultiblockMachine {

    public BedrockOreMinerMachine(BlockEntityCreationInfo info) {
        super(info, new BedrockOreMinerLogic());
    }

    @NotNull
    @Override
    public BedrockOreMinerLogic getRecipeLogic() {
        return (BedrockOreMinerLogic) super.getRecipeLogic();
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        if (!isFormed()) {
            MultiblockDisplayText.builder(textList, false);
            return;
        }
        addMiningPowerLine(textList);
        textList.add(Component.translatable("gtpm.multiblock.ore_rig.drilled_ores_list")
                .withStyle(ChatFormatting.GREEN));

        var logic = getRecipeLogic();
        List<WeightedMaterial> veinMaterials = logic.getVeinMaterials();
        if (veinMaterials == null) {
            Component noOre = Component.translatable("gtpm.multiblock.fluid_rig.no_fluid_in_area")
                    .withStyle(ChatFormatting.RED);
            textList.add(Component.translatable("gtpm.multiblock.ore_rig.drilled_ore_entry", noOre)
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        for (WeightedMaterial entry : veinMaterials) {
            Component oreInfo = entry.material().getLocalizedName().withStyle(ChatFormatting.GREEN);
            textList.add(Component.translatable("gtpm.multiblock.ore_rig.drilled_ore_entry", oreInfo)
                    .withStyle(ChatFormatting.GRAY));
        }
        float tickRate = getLevel().tickRateManager().tickrate();
        float orePerSecond = Mth.floor(logic.getOreToProduce() * tickRate / FluidDrillLogic.MAX_PROGRESS);
        Component amountInfo = Component.literal(NumberUtils.formatGrouped(orePerSecond) + "/s")
                .withStyle(ChatFormatting.BLUE);
        textList.add(Component.translatable("gtpm.multiblock.ore_rig.ore_amount", amountInfo)
                .withStyle(ChatFormatting.GRAY));
    }

    public static int getRigMultiplier(int tier) {
        if (tier == GTValues.MV)
            return 1;
        if (tier == GTValues.HV)
            return 4;
        if (tier == GTValues.EV)
            return 16;
        return 1;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        VoidingModeConfigurator.attachConfigurators(configuratorPanel,
                BedrockOreMinerMachine.this);
        configuratorPanel.attachConfigurators(new WorkingEnabledConfigurator(
                BedrockOreMinerMachine.this));
    }
}
