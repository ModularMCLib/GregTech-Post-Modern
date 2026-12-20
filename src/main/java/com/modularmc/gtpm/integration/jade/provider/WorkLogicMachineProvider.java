package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IWorkLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.integration.jade.recipe.ThreadProgress;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

@TransVariants(keyPrefix = "gtpm.jade",
               value = {
                       @Variant(id = "progress_computation",
                                source = "%s / %s CWU",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s / %s CWU")),
                       @Variant(id = "progress_sec",
                                source = "%s / %s s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s / %s s")),
                       @Variant(id = "progress_tick",
                                source = "%s / %s t",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s / %s t")),
               })
public class WorkLogicMachineProvider extends CapabilityBlockProvider<IWorkLogicMachine> {

    private static final String ACTIVE = "Active";
    private static final String PROGRESS = "Progress";
    private static final String MAX_PROGRESS = "MaxProgress";
    private static final String WORKING_ENABLED = "WorkingEnabled";
    private static final String RESEARCH = "Research";
    private static final String WAITING_REASON = "WaitingReason";

    private @Nullable ThreadProgress groups;

    public WorkLogicMachineProvider() {
        super(GTPM.id("workable_provider"));
    }

    @Override
    protected boolean allowDisplaying(IWorkLogicMachine machine) {
        // Independent jobs already arrive through the recipe logic's own synchronization.
        return !(machine.getWorkLogic() instanceof RecipeLogic logic && logic.hasMultipleThreads());
    }

    @Nullable
    @Override
    protected IWorkLogicMachine getCapability(Level level, BlockPos pos, @Nullable Direction side) {
        if (level.getBlockEntity(pos) instanceof MetaMachine machine &&
                machine instanceof IWorkLogicMachine workMachine) {
            return workMachine;
        }
        return null;
    }

    @Override
    protected void write(CompoundTag data, IWorkLogicMachine machine) {
        WorkLogic workLogic = machine.getWorkLogic();
        data.putBoolean(ACTIVE, machine.isActive());
        data.putBoolean(WORKING_ENABLED, machine.isWorkingEnabled());
        if (workLogic instanceof RecipeLogic logic && logic.thread(0).isResearch()) {
            var job = logic.thread(0);
            data.putBoolean(RESEARCH, true);
            data.putLong(PROGRESS, job.getProgress());
            data.putLong(MAX_PROGRESS, job.getDuration());
        } else {
            data.putInt(PROGRESS, machine.getProgress());
            data.putInt(MAX_PROGRESS, machine.getMaxProgress());
        }
        if (workLogic.isWaiting() && workLogic.getWaitingReason() != null) {
            data.put(WAITING_REASON, ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE,
                    workLogic.getWaitingReason()).getOrThrow());
        }
    }

    @Override
    protected void addTooltip(CompoundTag capData, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (blockEntity instanceof IWorkLogicMachine machine &&
                machine.getWorkLogic() instanceof RecipeLogic threads && threads.hasMultipleThreads()) {
            if (groups == null) groups = new ThreadProgress();
            for (var bar : groups.bars(threads)) {
                int color = bar.isSuspended() ? 0xFFBB1C28 : bar.isWaiting() ? 0xFFDA9820 : 0xFF4CBB17;
                var text = Component.literal(bar.labels()).append(" ")
                        .append(bar.isResearch() ? computation(bar.getProgress(), bar.getDuration()) :
                                time(bar.getProgress(), bar.getDuration()));
                addBar(tooltip, bar.getProgress(), bar.getDuration(), text, color);
            }
            for (long i = 0, count = threads.allocatedThreads(); i < count; i++) {
                var job = threads.thread(i);
                var reason = job.getWaitingReason();
                if (job.isWaiting() && reason != null) {
                    tooltip.add(Component.literal("#" + (i + 1) + " ").append(reason).withStyle(ChatFormatting.YELLOW));
                }
            }
            return;
        }
        if (capData.contains(WAITING_REASON)) {
            tooltip.add(ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, capData.get(WAITING_REASON))
                    .getOrThrow().copy().withStyle(ChatFormatting.YELLOW));
        }

        if (!capData.getBoolean(ACTIVE)) return;

        long currentProgress = capData.getLong(PROGRESS);
        long maxProgress = capData.getLong(MAX_PROGRESS);
        if (maxProgress <= 0) return;
        if (capData.getBoolean(RESEARCH)) {
            addBar(tooltip, currentProgress, maxProgress, computation(currentProgress, maxProgress), 0xFF006D6A);
        } else {
            int color = capData.getBoolean(WORKING_ENABLED) ? 0xFF4CBB17 : 0xFFBB1C28;
            addBar(tooltip, currentProgress, maxProgress, time(currentProgress, maxProgress), color);
        }
    }

    private static Component computation(long current, long maximum) {
        return Component.translatable("gtpm.jade.progress_computation", FormattingUtil.formatNumberReadable(current),
                FormattingUtil.formatNumberReadable(maximum));
    }

    private static Component time(long current, long maximum) {
        return maximum < 20 ? Component.translatable("gtpm.jade.progress_tick", current, maximum) :
                Component.translatable("gtpm.jade.progress_sec", Math.round(current / 20.0F),
                        Math.round(maximum / 20.0F));
    }

    private void addBar(ITooltip tooltip, long current, long maximum, Component text, int color) {
        tooltip.add(IElementHelper.get().progress(
                getProgress(current, maximum), text,
                IElementHelper.get().progressStyle().color(color).textColor(-1),
                Util.make(BoxStyle.GradientBorder.DEFAULT_NESTED_BOX,
                        style -> style.borderColor = new int[] { 0xFF555555, 0xFF555555, 0xFF555555, 0xFF555555 }),
                true));
    }
}
