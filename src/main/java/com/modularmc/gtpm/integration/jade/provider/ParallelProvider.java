package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.trait.recipe.ThreadedRecipeLogic;
import com.modularmc.gtpm.common.machine.multiblock.part.ParallelHatchPartMachine;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@Trans(key = "gtpm.multiblock.parallel.exact",
       source = "- %dx from Parallels",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "- %dx 来自并行"))
public class ParallelProvider extends MachineInfoProvider<MetaMachine, CompoundTag> {

    public ParallelProvider() {
        super(GTPM.id("parallel_info"), MetaMachine.class);
    }

    @Override
    protected CompoundTag write(MetaMachine machine) {
        var data = new CompoundTag();
        if (machine instanceof ParallelHatchPartMachine parallelHatch) {
            data.putLong("parallel", parallelHatch.getCurrentParallel());
        } else if (machine instanceof MultiblockControllerMachine controller) {
            if (controller instanceof IRecipeLogicMachine rlm &&
                    rlm.getWorkLogic().isActive() &&
                    rlm.getRecipeLogic().getLastRecipe() != null) {
                // No single job's multiplier describes a machine with independent recipes.
                if (rlm.getRecipeLogic() instanceof ThreadedRecipeLogic threads && threads.threadCount() > 1)
                    return data;
                data.putLong("parallel", rlm.getRecipeLogic().getLastRecipe().parallels);
                data.putLong("batch", rlm.getRecipeLogic().getLastRecipe().batchParallels);
                data.putLong("subtickParallel", rlm.getRecipeLogic().getLastRecipe().subtickParallels);
                data.putBoolean("exact", true);
            } else {
                long limit = controller.getConfiguredParallelLimit();
                if (limit > 1) data.putLong("parallel", limit);
            }
        }
        return data;
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (data.contains("parallel")) {
            long parallel = data.getLong("parallel");
            if (!data.getBoolean("exact")) {
                if (parallel <= 1) return;
                Component parallels = Component.literal(NumberUtils.formatGrouped(parallel))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                tooltip.add(Component.translatable("gtpm.multiblock.parallel", parallels));
            } else {
                long batch = data.getLong("batch");
                long subtickParallel = data.getLong("subtickParallel");
                long totalRuns = MathUtils.saturatedMultiplyNonNegative(
                        MathUtils.saturatedMultiplyNonNegative(parallel, batch), subtickParallel);
                if (totalRuns == 1) return;
                Component runs = Component.literal(NumberUtils.formatGrouped(totalRuns))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                tooltip.add(Component.translatable("gtpm.multiblock.total_runs", runs));

                if (parallel > 1) {
                    Component parallels = Component.literal(NumberUtils.formatGrouped(parallel))
                            .withStyle(ChatFormatting.DARK_PURPLE);
                    tooltip.add(Component.translatable("gtpm.multiblock.parallel.exact", parallels));
                }
                if (batch > 1) {
                    Component batches = Component.literal(NumberUtils.formatGrouped(batch))
                            .withStyle(ChatFormatting.DARK_PURPLE);
                    tooltip.add(Component.translatable("gtpm.multiblock.batch_enabled", batches));
                }
                if (subtickParallel > 1) {
                    Component subticks = Component.literal(NumberUtils.formatGrouped(subtickParallel))
                            .withStyle(ChatFormatting.DARK_PURPLE);
                    tooltip.add(Component.translatable("gtpm.multiblock.subtick_parallels", subticks));
                }
            }
        }
    }
}
