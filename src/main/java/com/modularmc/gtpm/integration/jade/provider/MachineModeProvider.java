package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.List;

public class MachineModeProvider extends MachineInfoProvider<CompoundTag> {

    @EnUS("Machine Mode: ")
    @ZhCN("机器模式：")
    private static final String MACHINE_MODE_KEY = "gtpm.top.machine_mode";

    public MachineModeProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<MetaMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("machine_mode"), MetaMachine.class);
        }

        @Override
        protected CompoundTag write(MetaMachine machine) {
            var data = new CompoundTag();
            GTRecipeType[] recipeTypes = machine.getDefinition().getRecipeTypes();
            if (recipeTypes.length > 1 && machine instanceof IRecipeLogicMachine recipeLogicMachine) {
                var ids = new ObjectArrayList<Identifier>(recipeTypes.length);
                GTRecipeType currentRecipeType = recipeLogicMachine.getRecipeType();
                int currentRecipeTypeIndex = -1;
                for (int i = 0; i < recipeTypes.length; i++) {
                    if (recipeTypes[i] == currentRecipeType) {
                        currentRecipeTypeIndex = i;
                    }
                    ids.add(recipeTypes[i].registryName);
                }
                data.store("RecipeTypes", Identifier.CODEC.listOf(), ids);
                data.putInt("CurrentRecipeType", currentRecipeTypeIndex);
            }
            return data;
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        var ids = data.read("RecipeTypes", Identifier.CODEC.listOf()).orElse(List.of());
        int currentRecipeTypeIndex = data.getIntOr("CurrentRecipeType", -1);
        if (currentRecipeTypeIndex >= 0 && currentRecipeTypeIndex < ids.size()) {
            if (block.showDetails()) {
                tooltip.add(Component.translatable(MACHINE_MODE_KEY));
                for (int i = 0; i < ids.size(); i++) {
                    Identifier recipeType = ids.get(i);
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
                Identifier recipeType = ids.get(currentRecipeTypeIndex);
                tooltip.add(Component.translatable(MACHINE_MODE_KEY).append(
                        Component.translatable("%s.%s".formatted(recipeType.getNamespace(), recipeType.getPath()))));
            }
        }
    }
}
