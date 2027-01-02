package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockDisplayText;
import com.modularmc.gtpm.common.machine.multiblock.part.ParallelHatchPartMachine;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.mmclutils.utils.NumberUtils;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public class ParallelProvider extends MachineInfoProvider<CompoundTag> {

    public ParallelProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<MetaMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("parallel_info"), MetaMachine.class);
        }

        @Override
        protected CompoundTag write(MetaMachine machine) {
            var data = new CompoundTag();
            if (machine instanceof ParallelHatchPartMachine parallelHatch) {
                data.putLong("parallel", parallelHatch.getCurrentParallel());
            } else if (machine instanceof IRecipeLogicMachine host) {
                var logic = host.getRecipeLogic();
                var recipe = logic.getLastRecipe();
                if (host.getWorkLogic().isActive() && recipe != null) {
                    if (logic.hasMultipleThreads()) return data;
                    if (recipe.parallels > 1 || recipe.batchParallels > 1 || recipe.subtickParallels > 1) {
                        data.putLong("parallel", recipe.parallels);
                        data.putLong("batch", recipe.batchParallels);
                        data.putLong("subtickParallel", recipe.subtickParallels);
                        data.putBoolean("exact", true);
                    }
                } else {
                    long limit = host.getConfiguredParallelLimit();
                    if (limit > 1) data.putLong("parallel", limit);
                }
            }
            return data;
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        var parallelCount = data.getLong("parallel");
        if (parallelCount.isPresent()) {
            long parallel = parallelCount.get();
            if (!data.getBooleanOr("exact", false)) {
                if (parallel <= 1) return;
                Component parallels = Component.literal(NumberUtils.formatGrouped(parallel))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                tooltip.add(Component.translatable(MultiblockDisplayText.PARALLEL_LIMIT_KEY, parallels));
            } else {
                long batch = data.getLongOr("batch", 0);
                long subtickParallel = data.getLongOr("subtickParallel", 0);
                long totalRuns = MathUtils.saturatedMultiplyNonNegative(
                        MathUtils.saturatedMultiplyNonNegative(parallel, batch), subtickParallel);
                if (totalRuns == 1) return;
                Component runs = Component.literal(NumberUtils.formatGrouped(totalRuns))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                tooltip.add(Component.translatable("gtpm.multiblock.total_runs", runs));

                if (parallel > 1) {
                    Component parallels = Component.literal(NumberUtils.formatGrouped(parallel))
                            .withStyle(ChatFormatting.DARK_PURPLE);
                    tooltip.add(Component.translatable(MultiblockDisplayText.EXACT_PARALLEL_KEY, parallels));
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
