package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IWorkLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.integration.jade.recipe.ThreadProgress;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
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
import snownee.jade.api.ui.JadeUI;
import snownee.jade.api.view.ProgressView;

@TransPrefix(valuePrefix = "gtpm.jade")
@VariantEnUS(id = "progress_computation", value = "%s / %s CWU")
@VariantZhCN(id = "progress_computation", value = "%s / %s CWU")
@VariantEnUS(id = "progress_sec", value = "%s / %s s")
@VariantZhCN(id = "progress_sec", value = "%s / %s s")
@VariantEnUS(id = "progress_tick", value = "%s / %s t")
@VariantZhCN(id = "progress_tick", value = "%s / %s t")
public class WorkLogicMachineProvider extends CapabilityBlockProvider {

    private static final String ACTIVE = "Active";
    private static final String PROGRESS = "Progress";
    private static final String MAX_PROGRESS = "MaxProgress";
    private static final String WORKING_ENABLED = "WorkingEnabled";
    private static final String RESEARCH = "Research";
    private static final String WAITING_REASON = "WaitingReason";

    private @Nullable ThreadProgress groups;

    public WorkLogicMachineProvider() {
        super(new ServerData());
    }

    public static final class ServerData extends CapabilityBlockProvider.Data<IWorkLogicMachine> {

        public ServerData() {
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
                data.store(WAITING_REASON, ComponentSerialization.CODEC, workLogic.getWaitingReason());
            }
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
        capData.read(WAITING_REASON, ComponentSerialization.CODEC)
                .ifPresent(reason -> tooltip.add(reason.copy().withStyle(ChatFormatting.YELLOW)));

        if (!capData.getBooleanOr(ACTIVE, false)) return;

        long currentProgress = capData.getLongOr(PROGRESS, 0);
        long maxProgress = capData.getLongOr(MAX_PROGRESS, 0);
        if (maxProgress <= 0) return;
        if (capData.getBooleanOr(RESEARCH, false)) {
            addBar(tooltip, currentProgress, maxProgress, computation(currentProgress, maxProgress), 0xFF006D6A);
        } else {
            int color = capData.getBooleanOr(WORKING_ENABLED, false) ? 0xFF4CBB17 : 0xFFBB1C28;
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
        var part = ProgressView.Part.of(getProgress(current, maximum), color);
        tooltip.add(JadeUI.progress(new ProgressView(part, text.copy().withColor(0xFFFFFF),
                JadeUI.progressStyle(), BoxStyle.nestedBox())));
    }
}
