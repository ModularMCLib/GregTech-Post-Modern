package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public class MachineModeProvider extends MachineInfoProvider<MetaMachine, CompoundTag> {

    @Trans(source = "Machine Mode: ",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "机器模式："))
    private static final String MACHINE_MODE_KEY = "gtpm.top.machine_mode";

    public MachineModeProvider() {
        super(GTPM.id("machine_mode"), MetaMachine.class);
    }

    @Override
    protected CompoundTag write(MetaMachine machine) {
        var data = new CompoundTag();
        GTRecipeType[] recipeTypes = machine.getDefinition().getRecipeTypes();
        if (recipeTypes.length > 1 && machine instanceof IRecipeLogicMachine recipeLogicMachine) {
            ListTag recipeTypesTagList = new ListTag();
            GTRecipeType currentRecipeType = recipeLogicMachine.getRecipeType();
            int currentRecipeTypeIndex = -1;
            for (int i = 0; i < recipeTypes.length; i++) {
                if (recipeTypes[i] == currentRecipeType) {
                    currentRecipeTypeIndex = i;
                }
                recipeTypesTagList.add(StringTag.valueOf(recipeTypes[i].registryName.toString()));
            }
            data.put("RecipeTypes", recipeTypesTagList);
            data.putInt("CurrentRecipeType", currentRecipeTypeIndex);
        }
        return data;
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (data.contains("RecipeTypes") && data.contains("CurrentRecipeType")) {
            int currentRecipeTypeIndex = data.getInt("CurrentRecipeType");
            ListTag recipeTypesTagList = data.getList("RecipeTypes", StringTag.TAG_STRING);
            if (block.showDetails()) {
                tooltip.add(Component.translatable(MACHINE_MODE_KEY));
                for (int i = 0; i < recipeTypesTagList.size(); i++) {
                    ResourceLocation recipeType = ResourceLocation.parse(recipeTypesTagList.getString(i));
                    MutableComponent text;
                    if (currentRecipeTypeIndex == i) {
                        text = Component.literal(" > ").withStyle(ChatFormatting.BLUE);
                    } else {
                        text = Component.literal("   ");
                    }
                    text.append(
                            Component.translatable("%s.%s".formatted(recipeType.getNamespace(), recipeType.getPath())));
                    tooltip.add(text);
                }
            } else {
                ResourceLocation recipeType = ResourceLocation.parse(
                        recipeTypesTagList.getString(currentRecipeTypeIndex));
                tooltip.add(Component.translatable(MACHINE_MODE_KEY).append(
                        Component.translatable("%s.%s".formatted(recipeType.getNamespace(), recipeType.getPath()))));
            }
        }
    }
}
