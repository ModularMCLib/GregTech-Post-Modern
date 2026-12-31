package com.modularmc.gtpm.api.machine.multiblock;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.machine.trait.recipe.RecipeJob;
import com.modularmc.gtpm.api.misc.EnergyContainerList;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.delivery.OutputEstimate;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.FormattingUtil;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.function.Consumer;

// Preserve the translation keys for earlier multiblock screens.
@VariantEnUS(id = "gtpm.multiblock.validation_failed", value = "Invalid amount of inputs/outputs.")
@VariantZhCN(id = "gtpm.multiblock.validation_failed", value = "输入仓/输出仓数量无效。")
@VariantEnUS(id = "gtpm.multiblock.multiple_recipemaps.header", value = "Machine Mode:")
@VariantZhCN(id = "gtpm.multiblock.multiple_recipemaps.header", value = "机器模式：")
@VariantEnUS(id = "gtpm.multiblock.multiple_recipemaps.tooltip",
             value = "Screwdriver the controller to change which machine mode to use.")
@VariantZhCN(id = "gtpm.multiblock.multiple_recipemaps.tooltip", value = "使用螺丝刀右键控制器以更改机器模式。")
@VariantEnUS(id = "gtpm.multiblock.multiple_recipemaps_recipes.tooltip", value = "Machine Modes: §e%s§r")
@VariantZhCN(id = "gtpm.multiblock.multiple_recipemaps_recipes.tooltip", value = "机器模式：§e%s§r")
@VariantEnUS(id = "gtpm.multiblock.multiple_recipemaps.switch_message",
             value = "The machine must be off to switch modes!")
@VariantZhCN(id = "gtpm.multiblock.multiple_recipemaps.switch_message", value = "机器必须关闭才能切换模式！")
@VariantEnUS(id = "gtpm.multiblock.generation_eu", value = "Outputting: §a%s EU/t")
@VariantZhCN(id = "gtpm.multiblock.generation_eu", value = "输出功率：§a%s EU/t")
@VariantEnUS(id = "gtpm.multiblock.universal.distinct.info",
             value = "If enabled, each Item Input Bus will be treated as fully distinct from each other for recipe lookup. Useful for things like Programmed Circuits, Extruder Shapes, etc.")
@VariantZhCN(id = "gtpm.multiblock.universal.distinct.info",
             value = "启用时，每个物品总线将在配方识别中被视为完全独立。对于消耗材料相同，使用的非消耗材料（模头、透镜等）不同则产物也不同的配方来说作用显著。")
@VariantEnUS(id = "gtpm.multiblock.universal.no_problems", value = "No Maintenance Problems!")
@VariantZhCN(id = "gtpm.multiblock.universal.no_problems", value = "无故障！")
public class MultiblockDisplayText {

    @EnUS("Providing data.")
    @ZhCN("提供数据。")
    public static final String PROVIDING_DATA_KEY = "gtpm.multiblock.data_bank.providing";

    @EnUS("Performing up to %d Recipes in Parallel")
    @ZhCN("同时处理至多%d个配方")
    public static final String PARALLEL_LIMIT_KEY = "gtpm.multiblock.parallel";

    @EnUS("- %dx from Parallels")
    @ZhCN("- %dx 来自并行")
    public static final String EXACT_PARALLEL_KEY = "gtpm.multiblock.parallel.exact";

    @EnUS("WARNING: Machine is waiting.")
    @ZhCN("警告：机器待机")
    public static final String WAITING_KEY = "gtpm.multiblock.waiting";

    private static final Component EMPTY_COMPONENT = Component.empty();

    /**
     * Construct a new Multiblock Display Text builder.
     * <br>
     * Automatically adds the "Invalid Structure" line if the structure is not formed.
     */
    public static Builder builder(List<Component> textList, boolean isStructureFormed) {
        return builder(textList, isStructureFormed, true);
    }

    public static Builder builder(List<Component> textList, boolean isStructureFormed,
                                  boolean showIncompleteStructureWarning) {
        return new Builder(textList, isStructureFormed, showIncompleteStructureWarning);
    }

    @SuppressWarnings("UnusedReturnValue")
    public static class Builder {

        private final List<Component> textList;
        private final boolean isStructureFormed;

        private boolean isWorkingEnabled, isActive;

        @EnUS("§6Idling.")
        @ZhCN("§6待机。")
        private static final String IDLING_KEY = "gtpm.multiblock.idling";

        @EnUS("Work Paused.")
        @ZhCN("暂停。")
        private static final String WORK_PAUSED_KEY = "gtpm.multiblock.work_paused";

        @EnUS("Running perfectly.")
        @ZhCN("运行正常。")
        private static final String RUNNING_KEY = "gtpm.multiblock.running";

        // Keys for the three-state working system, can be set custom by multiblocks.
        private String idlingKey = IDLING_KEY;
        private String pausedKey = WORK_PAUSED_KEY;
        private String runningKey = RUNNING_KEY;

        @EnUS("Invalid structure.")
        @ZhCN("结构无效。")
        private static final String INVALID_STRUCTURE_KEY = "gtpm.multiblock.invalid_structure";

        @EnUS("This block is a controller of the multiblock structure. For building help, see structure template in JEI.")
        @ZhCN("该方块是多方块结构的控制器，请查看该方块的JEI界面以获取搭建图示。")
        private static final String INVALID_STRUCTURE_TOOLTIP_KEY = "gtpm.multiblock.invalid_structure.tooltip";

        private Builder(List<Component> textList, boolean isStructureFormed,
                        boolean showIncompleteStructureWarning) {
            this.textList = textList;
            this.isStructureFormed = isStructureFormed;

            if (!isStructureFormed && showIncompleteStructureWarning) {
                MutableComponent base = Component.translatable(INVALID_STRUCTURE_KEY)
                        .withStyle(ChatFormatting.RED);
                Component hover = Component.translatable(INVALID_STRUCTURE_TOOLTIP_KEY)
                        .withStyle(ChatFormatting.GRAY);
                textList.add(base
                        .withStyle(style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))));
            }
        }

        /**
         * Set the current working enabled and active status of this multiblock, used by many line addition calls.
         */
        public Builder setWorkingStatus(boolean isWorkingEnabled, boolean isActive) {
            this.isWorkingEnabled = isWorkingEnabled;
            this.isActive = isActive;
            return this;
        }

        /**
         * Set custom translation keys for the three-state "Idling", "Paused", "Running" display text.
         * <strong>You still must call {@link Builder#addWorkingStatusLine()} for these to appear!</strong>
         * <br>
         * Pass any key as null for it to continue to use the default key.
         *
         * @param idlingKey  The translation key for the Idle state, or "!isActive && isWorkingEnabled".
         * @param pausedKey  The translation key for the Paused state, or "!isWorkingEnabled".
         * @param runningKey The translation key for the Running state, or "isActive".
         */
        public Builder setWorkingStatusKeys(String idlingKey, String pausedKey, String runningKey) {
            if (idlingKey != null)
                this.idlingKey = idlingKey;
            if (pausedKey != null)
                this.pausedKey = pausedKey;
            if (runningKey != null)
                this.runningKey = runningKey;
            return this;
        }

        @EnUS("Max EU/t: §a%s (%s§r)")
        @ZhCN("最大功率：§a%s EU/t（%s§r）")
        private static final String MAX_ENERGY_PER_TICK_KEY = "gtpm.multiblock.max_energy_per_tick";

        @EnUS("The maximum EU/t available for running recipes or overclocking")
        @ZhCN("可用于运行配方或超频的最大EU/t")
        private static final String MAX_ENERGY_PER_TICK_HOVER_KEY = "gtpm.multiblock.max_energy_per_tick_hover";

        /**
         * Adds the max EU/t that this multiblock can use.
         * <br>
         * Added if the structure is formed and if the passed energy container has greater than zero capacity.
         */
        public Builder addEnergyUsageLine(EnergyContainerList energyContainer) {
            if (!isStructureFormed)
                return this;
            if (energyContainer != null && energyContainer.getEnergyCapacity() > 0) {
                long maxVoltage = energyContainer.getTotalEUt();

                String energyFormatted = NumberUtils.formatGrouped(maxVoltage);
                // wrap in text component to keep it from being formatted
                byte voltageTier = GTUtil.getFloorTierByVoltage(maxVoltage);
                Component voltageName = Component.literal(
                        GTValues.VNF[voltageTier]);

                MutableComponent bodyText = Component.translatable(MAX_ENERGY_PER_TICK_KEY,
                        energyFormatted, voltageName).withStyle(ChatFormatting.GRAY);
                Component hoverText = Component.translatable(MAX_ENERGY_PER_TICK_HOVER_KEY)
                        .withStyle(ChatFormatting.GRAY);
                textList.add(bodyText.withStyle(
                        style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText))));
            }
            return this;
        }

        @EnUS("Max Recipe Tier: %s")
        @ZhCN("最大配方等级：%s")
        private static final String MAX_RECIPE_TIER_KEY = "gtpm.multiblock.max_recipe_tier";

        @EnUS("The maximum tier of recipes that can be run")
        @ZhCN("可运行配方的最大等级")
        private static final String MAX_RECIPE_TIER_HOVER_KEY = "gtpm.multiblock.max_recipe_tier_hover";

        /**
         * Adds the max Recipe Tier that this multiblock can use for recipe lookup.
         * <br>
         * Added if the structure is formed and if the passed tier is a valid energy tier index for
         * {@link GTValues#VNF}.
         */
        public Builder addEnergyTierLine(int tier) {
            if (!isStructureFormed)
                return this;
            if (tier < GTValues.ULV || tier >= GTValues.VNF.length)
                return this;

            Component voltageName = Component.literal(GTValues.VNF[tier]);
            MutableComponent bodyText = Component.translatable(
                    MAX_RECIPE_TIER_KEY,
                    voltageName).withStyle(ChatFormatting.GRAY);
            Component hoverText = Component.translatable(MAX_RECIPE_TIER_HOVER_KEY)
                    .withStyle(ChatFormatting.GRAY);
            textList.add(bodyText
                    .withStyle(style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText))));
            return this;
        }

        @EnUS("Energy Usage: %s EU/t (%s)")
        @ZhCN("能量消耗：%s EU/t（%s）")
        private static final String ENERGY_CONSUMPTION_KEY = "gtpm.multiblock.energy_consumption";

        /**
         * Adds the exact EU/t that this multiblock needs to run.
         * <br>
         * Added if the structure is formed and if the passed value is greater than zero.
         */
        public Builder addEnergyUsageExactLine(long energyUsage) {
            if (!isStructureFormed)
                return this;
            if (energyUsage > 0) {
                String energyFormatted = NumberUtils.formatGrouped(energyUsage);
                // wrap in text component to keep it from being formatted
                Component voltageName = Component.literal(
                        GTValues.VNF[GTUtil.getFloorTierByVoltage(energyUsage)]);

                textList.add(Component.translatable(ENERGY_CONSUMPTION_KEY,
                        energyFormatted, voltageName).withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        /**
         * Adds the max EU/t that this multiblock can produce.
         * <br>
         * Added if the structure is formed and if the max voltage is greater than zero and the recipe EU/t.
         */
        public Builder addEnergyProductionLine(long maxVoltage, long recipeEUt) {
            if (!isStructureFormed)
                return this;
            if (maxVoltage != 0 && maxVoltage >= -recipeEUt) {
                String energyFormatted = NumberUtils.formatGrouped(maxVoltage);
                // wrap in text component to keep it from being formatted
                Component voltageName = Component.literal(
                        GTValues.VNF[GTUtil.getFloorTierByVoltage(maxVoltage)]);

                textList.add(Component.translatable(MAX_ENERGY_PER_TICK_KEY,
                        energyFormatted, voltageName).withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("Max EU/t: %s (%sA %s)")
        @ZhCN("最大功率：%s（%sA %s）")
        private static final String MAX_ENERGY_PER_TICK_AMPS_KEY = "gtpm.multiblock.max_energy_per_tick_amps";

        /**
         * Adds the max EU/t that this multiblock can produce, including how many amps. Recommended for multi-amp
         * outputting multis.
         * <br>
         * Added if the structure is formed, if the amperage is greater than zero and if the max voltage is greater than
         * zero.
         */
        public Builder addEnergyProductionAmpsLine(long maxVoltage, int amperage) {
            if (!isStructureFormed)
                return this;
            if (maxVoltage != 0 && amperage != 0) {
                String energyFormatted = NumberUtils.formatGrouped(maxVoltage);
                // wrap in text component to keep it from being formatted
                Component voltageName = Component.literal(
                        GTValues.VNF[GTUtil.getFloorTierByVoltage(maxVoltage)]);

                textList.add(Component.translatable(MAX_ENERGY_PER_TICK_AMPS_KEY,
                        energyFormatted, amperage, voltageName).withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("Max CWU/t: %s")
        @ZhCN("最大算力：%s")
        private static final String MAX_COMPUTATION_KEY = "gtpm.multiblock.computation.max";

        /**
         * Adds the max CWU/t that this multiblock can use.
         * <br>
         * Added if the structure is formed and if the max CWU/t is greater than zero.
         */
        public Builder addComputationUsageLine(long maxCWUt) {
            if (!isStructureFormed)
                return this;
            if (maxCWUt > 0) {
                Component computation = Component.literal(NumberUtils.formatGrouped(maxCWUt))
                        .withStyle(ChatFormatting.AQUA);
                textList.add(Component.translatable(MAX_COMPUTATION_KEY,
                        computation).withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("Using: %s")
        @ZhCN("使用：%s")
        private static final String COMPUTATION_USAGE_KEY = "gtpm.multiblock.computation.usage";

        /**
         * Adds a currently used CWU/t line.
         * <br>
         * Added if the structure is formed, the machine is active, and the current CWU/t is greater than zero.
         */
        public Builder addComputationUsageExactLine(long currentCWUt) {
            if (!isStructureFormed)
                return this;
            if (isActive && currentCWUt > 0) {
                Component computation = Component.literal(NumberUtils.formatGrouped(currentCWUt) + " CWU/t")
                        .withStyle(ChatFormatting.AQUA);
                textList.add(Component.translatable(
                        COMPUTATION_USAGE_KEY,
                        computation).withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        /**
         * Adds a three-state indicator line, showing if the machine is running, paused, or idling.
         * <br>
         * Added if the structure is formed.
         */
        public Builder addWorkingStatusLine() {
            if (!isStructureFormed)
                return this;

            if (!isWorkingEnabled) {
                return addWorkPausedLine(false);
            } else if (isActive) {
                return addRunningPerfectlyLine(false);
            } else {
                return addIdlingLine(false);
            }
        }

        /**
         * Adds the "Work Paused." line.
         * <br>
         * Added if working is not enabled, or if the checkState passed parameter is false.
         * Also added only if formed.
         */
        public Builder addWorkPausedLine(boolean checkState) {
            if (!isStructureFormed)
                return this;
            if (!checkState || !isWorkingEnabled) {
                textList.add(Component.translatable(pausedKey).withStyle(ChatFormatting.GOLD));
            }
            return this;
        }

        /**
         * Adds the "Running Perfectly." line.
         * <br>
         * Added if machine is active, or if the checkState passed parameter is false.
         * Also added only if formed.
         */
        public Builder addRunningPerfectlyLine(boolean checkState) {
            if (!isStructureFormed)
                return this;
            if (!checkState || isActive) {
                textList.add(Component.translatable(runningKey).withStyle(ChatFormatting.GREEN));
            }
            return this;
        }

        /**
         * Adds the "Idling." line.
         * <br>
         * Added if the machine is not active and working is enabled, or if the checkState passed parameter is false.
         * Also added only if formed.
         */
        public Builder addIdlingLine(boolean checkState) {
            if (!isStructureFormed)
                return this;
            if (!checkState || (isWorkingEnabled && !isActive)) {
                textList.add(Component.translatable(idlingKey).withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("Progress: %s%%")
        @ZhCN("进度：%s%%")
        private static final String PROGRESS_PERCENT_KEY = "gtpm.multiblock.progress_percent";

        public Builder addProgressLineOnlyPercent(double progressPercent) {
            if (!isStructureFormed || !isActive)
                return this;
            int currentProgress = (int) (progressPercent * 100);
            textList.add(Component.translatable(PROGRESS_PERCENT_KEY, currentProgress));
            return this;
        }

        /**
         * Adds a progress line based on the recipe logic.
         *
         * @param recipeLogic The recipe logic that provides the progress info
         *
         * @see #addProgressLine(double, double, double)
         * @see #addCustomProgressLine(RecipeLogic)
         */
        public Builder addProgressLine(RecipeLogic recipeLogic) {
            if (recipeLogic.hasCustomProgressLine()) {
                return this.addCustomProgressLine(recipeLogic);
            } else {
                return this.addProgressLine(recipeLogic.getProgress(), recipeLogic.getMaxProgress(),
                        recipeLogic.getProgressPercent());
            }
        }

        @EnUS("Progress: %ss / %ss (%s%%)")
        @ZhCN("进度：%ss / %ss（%s%%）")
        private static final String PROGRESS_KEY = "gtpm.multiblock.progress";

        /**
         * Adds a simple progress line that displays the current time of a recipe and its progress as a percentage.
         * <br>
         * Added if structure is formed and the machine is active.
         *
         * @param currentDuration The current duration of the recipe in ticks
         * @param maxDuration     The max duration of the recipe in ticks
         * @param progressPercent Progress formatted as a range of [0,1] representing the progress of the recipe.
         */
        public Builder addProgressLine(double currentDuration, double maxDuration, double progressPercent) {
            if (!isStructureFormed || !isActive)
                return this;
            int currentProgress = (int) (progressPercent * 100);
            double currentInSec = currentDuration / 20.0;
            double maxInSec = maxDuration / 20.0;
            textList.add(Component.translatable(PROGRESS_KEY,
                    String.format("%.2f", (float) currentInSec),
                    String.format("%.2f", (float) maxInSec), currentProgress));
            return this;
        }

        /**
         * Adds a customized progress line that is often used to display the current time of a recipe and its progress
         * as a percentage.
         * <p>
         * Added if structure if formed and the machine is active.
         *
         * @param recipeLogic The recipe logic that provides the line
         */
        public Builder addCustomProgressLine(RecipeLogic recipeLogic) {
            if (!isStructureFormed || !isActive)
                return this;
            Component line = recipeLogic.getCustomProgressLine();
            if (line != null) {
                textList.add(line);
            }
            return this;
        }

        public Builder addRecipeFailReasonLine(RecipeLogic recipeLogic) {
            if (!isStructureFormed || !recipeLogic.isIdle())
                return this;
            var reasons = recipeLogic.getFailureReasons();
            if (!reasons.isEmpty()) {
                textList.add(Component.translatable("gtpm.recipe_logic.setup_fail").withStyle(ChatFormatting.RED));
                for (var reason : reasons) {
                    textList.add(Component.literal(" - ").append(reason));
                }
            }
            return this;
        }

        @EnUS("- %dx from Batching")
        @ZhCN("- %dx 来自批处理")
        private static final String BATCH_ENABLED_KEY = "gtpm.multiblock.batch_enabled";

        public Builder addBatchModeLine(boolean batchEnabled, long batchAmount) {
            if (batchEnabled && batchAmount > 0) {
                Component runs = Component.literal(NumberUtils.formatGrouped(batchAmount))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                String key = BATCH_ENABLED_KEY;
                textList.add(Component.translatable(key, runs)
                        .withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("- %dx from Overclocking")
        @ZhCN("- %dx 来自超频")
        private static final String SUBTICK_PARALLELS_KEY = "gtpm.multiblock.subtick_parallels";

        public Builder addSubtickParallelsLine(long subtickParallels) {
            if (subtickParallels > 1) {
                Component runs = Component.literal(NumberUtils.formatGrouped(subtickParallels))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                String key = SUBTICK_PARALLELS_KEY;
                textList.add(Component.translatable(key, runs)
                        .withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("Performing %d Recipes at once")
        @ZhCN("同时处理%d个配方")
        private static final String TOTAL_RUNS_KEY = "gtpm.multiblock.total_runs";

        public Builder addTotalRunsLine(long totalRuns) {
            if (totalRuns > 1) {
                Component runs = Component.literal(NumberUtils.formatGrouped(totalRuns))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                String key = TOTAL_RUNS_KEY;
                textList.add(Component.translatable(key, runs)
                        .withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        /** The controller keeps one scrollable list. Jobs are never grouped in the machine's own display. */
        public Builder addRecipeLines(RecipeLogic logic, long configuredParallel, boolean batchEnabled) {
            if (!isStructureFormed) return this;
            if (logic.hasMultipleThreads()) {
                addWorkingStatusLine();
                addRecipeFailReasonLine(logic);
                long count = logic.allocatedThreads();
                for (long index = 0; index < count; index++) {
                    var job = logic.thread(index);
                    var label = Component.literal("#" + (index + 1)).withStyle(ChatFormatting.DARK_AQUA);
                    if (!job.isActive()) {
                        textList.add(label.append(" ").append(Component.translatable(idlingKey)));
                        continue;
                    }
                    if (job.isWaiting() && job.getWaitingReason() != null) {
                        label.append(" ").append(job.getWaitingReason().copy().withStyle(ChatFormatting.GOLD));
                    } else if (job.isSuspend()) {
                        label.append(" ").append(Component.translatable(pausedKey));
                    }
                    textList.add(label);
                    addRuns(job, configuredParallel, batchEnabled);
                    addProgressLine(job.getProgress(), job.getDuration(), job.getProgressPercent());
                    addOutputLines(job);
                }
            } else {
                addRuns(logic.thread(0), configuredParallel, batchEnabled);
                addWorkingStatusLine();
                addProgressLine(logic);
                addRecipeFailReasonLine(logic);
                addOutputLines(logic.thread(0));
            }
            return this;
        }

        private void addRuns(RecipeJob logic, long configuredParallel, boolean batchEnabled) {
            var recipe = logic.isActive() ? logic.getLastRecipe() : null;
            if (recipe == null) {
                addParallelsLine(configuredParallel, false);
                return;
            }
            addTotalRunsLine(recipe.getTotalRuns());
            addParallelsLine(recipe.parallels, true);
            addSubtickParallelsLine(recipe.subtickParallels);
            addBatchModeLine(batchEnabled, recipe.batchParallels);
        }

        private void addOutputLines(RecipeJob job) {
            var products = job.displayedProducts();
            if (products == null) return;
            double seconds = job.getDuration() / 20.0;
            products.forEachItem((stack, output) -> addOutputLine(stack.getHoverName(), output, seconds));
            products.forEachFluid((stack, output) -> addOutputLine(stack.getHoverName(), output, seconds));
        }

        @TransPrefix(valuePrefix = "gtpm.multiblock.output_line")
        @VariantEnUS(id = "0", value = "%s x §e%s§r (%ss/ea)")
        @VariantZhCN(id = "0", value = "%s x §e%s§r（%ss/ea）")
        @VariantEnUS(id = "1", value = "%s x §e%s§r (%s/s)")
        @VariantZhCN(id = "1", value = "%s x §e%s§r（%s/s）")
        @VariantEnUS(id = "2", value = "%s ≈ §e%s§r (%ss/ea)")
        @VariantZhCN(id = "2", value = "%s ≈ §e%s§r（%ss/ea）")
        @VariantEnUS(id = "3", value = "%s ≈ §e%s§r (%s/s)")
        @VariantZhCN(id = "3", value = "%s ≈ §e%s§r （%s/s）")
        private static final String OUTPUT_LINE_PREFIX = "gtpm.multiblock.output_line.";

        private void addOutputLine(Component name, OutputEstimate output, double seconds) {
            double average = output.expected();
            if (average <= 0 || seconds <= 0) return;
            Component count = average < 1 ? Component.literal("<1") :
                    output.minimum() == output.maximum() ?
                            Component.literal(Long.toString(output.maximum())) :
                            Component.translatable("gtpm.gui.content.range", output.minimum(), output.maximum());
            boolean perSecond = average >= seconds;
            String key = OUTPUT_LINE_PREFIX + ((output.approximate() ? 2 : 0) + (perSecond ? 1 : 0));
            String rate = FormattingUtil.formatNumber2Places(perSecond ? average / seconds : seconds / average);
            textList.add(Component.translatable(key, name, count, rate));
        }

        @EnUS("Active Machine Mode: %s")
        @ZhCN("当前机器模式：%s")
        private static final String MACHINE_MODE_KEY = "gtpm.gui.machinemode";

        /**
         * Adds a line indicating the current mode of the multi
         */
        public Builder addMachineModeLine(GTRecipeType recipeType, boolean hasMultipleModes) {
            if (!isStructureFormed || !hasMultipleModes)
                return this;
            textList.add(Component
                    .translatable(MACHINE_MODE_KEY, recipeType.getName())
                    .withStyle(ChatFormatting.AQUA));
            return this;
        }

        public Builder addParallelsLine(long numParallels) {
            return addParallelsLine(numParallels, false);
        }

        /**
         * Adds a line indicating how many parallels this multi can potentially perform.
         * <br>
         * Added if structure is formed and the number of parallels is greater than one.
         */
        public Builder addParallelsLine(long numParallels, boolean exact) {
            if (!isStructureFormed)
                return this;
            if (numParallels > 1) {
                Component parallels = Component.literal(NumberUtils.formatGrouped(numParallels))
                        .withStyle(ChatFormatting.DARK_PURPLE);
                String key = exact ? EXACT_PARALLEL_KEY : PARALLEL_LIMIT_KEY;
                textList.add(Component.translatable(key, parallels)
                        .withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("WARNING: Machine needs more energy.")
        @ZhCN("警告：能量不足。")
        private static final String NOT_ENOUGH_ENERGY_KEY = "gtpm.multiblock.not_enough_energy";

        /**
         * Adds a warning line when the machine is low on power.
         * <br>
         * Added if the structure is formed and if the passed parameter is true.
         */
        public Builder addLowPowerLine(boolean isLowPower) {
            if (!isStructureFormed)
                return this;
            if (isLowPower) {
                textList.add(
                        Component.translatable(NOT_ENOUGH_ENERGY_KEY).withStyle(ChatFormatting.YELLOW));
            }
            return this;
        }

        @EnUS("Machine needs more computation!")
        @ZhCN("机器需要更多算力！")
        private static final String NOT_ENOUGH_COMPUTATION_KEY = "gtpm.multiblock.computation.not_enough_computation";

        /**
         * Adds a warning line when the machine is low on computation.
         * <br>
         * Added if the structure is formed and if the passed parameter is true.
         */
        public Builder addLowComputationLine(boolean isLowComputation) {
            if (!isStructureFormed)
                return this;
            if (isLowComputation) {
                textList.add(Component.translatable(NOT_ENOUGH_COMPUTATION_KEY)
                        .withStyle(ChatFormatting.YELLOW));
            }
            return this;
        }

        @EnUS("WARNING: Energy Dynamo Tier Too Low!")
        @ZhCN("警告：能源/动力仓等级过低！")
        private static final String LOW_DYNAMO_TIER_KEY = "gtpm.multiblock.not_enough_energy_output";

        /**
         * Adds a warning line when the machine's dynamo tier is too low for current conditions.
         * <br>
         * Added if the structure is formed and if the passed parameter is true.
         */
        public Builder addLowDynamoTierLine(boolean isTooLow) {
            if (!isStructureFormed)
                return this;
            if (isTooLow) {
                textList.add(Component.translatable(LOW_DYNAMO_TIER_KEY)
                        .withStyle(ChatFormatting.YELLOW));
            }
            return this;
        }

        @TransPrefix(valuePrefix = "gtpm.multiblock.universal.problem")
        @VariantEnUS(id = "crowbar", value = "§7That doesn't belong there. (§aCrowbar§7)")
        @VariantZhCN(id = "crowbar", value = "§7这东西不属于这儿。（§a撬棍§7）")
        @VariantEnUS(id = "hard_hammer", value = "§7Plating is dented. (§aHard Hammer§7)")
        @VariantZhCN(id = "hard_hammer", value = "§7外壳有些凹痕。（§a锻造锤§7）")
        @VariantEnUS(id = "screwdriver", value = "§7Screws are loose. (§aScrewdriver§7)")
        @VariantZhCN(id = "screwdriver", value = "§7螺丝没拧紧。（§a螺丝刀§7）")
        @VariantEnUS(id = "soft_mallet", value = "§7Something is stuck. (§aSoft Mallet§7)")
        @VariantZhCN(id = "soft_mallet", value = "§7有什么东西卡住了。（§a软锤§7）")
        @VariantEnUS(id = "wire_cutter", value = "§7Wires burned out. (§aWire Cutter§7)")
        @VariantZhCN(id = "wire_cutter", value = "§7有几根线烧焦了（§a剪线钳§7）")
        @VariantEnUS(id = "wrench", value = "§7Pipe is loose. (§aWrench§7)")
        @VariantZhCN(id = "wrench", value = "§7管道松动了。（§a扳手§7）")
        private static final String MAINTENANCE_PROBLEM_PREFIX = "gtpm.multiblock.universal.problem.";

        /**
         * Adds warning line(s) when the machine has maintenance problems.
         * <br>
         * Added if there are any maintenance problems, one line per problem as well as a header. <br>
         * Will check the config setting for if maintenance is enabled automatically.
         */
        public Builder addMaintenanceProblemLines(byte maintenanceProblems) {
            if (!isStructureFormed || !GTPMConfigHolder.INSTANCE.machines.enableMaintenance)
                return this;
            if (maintenanceProblems >= 0 && maintenanceProblems < 0b111111) {
                addMaintenanceProblemHeader();

                // Wrench
                if ((maintenanceProblems & 1) == 0) {
                    textList.add(Component.translatable(MAINTENANCE_PROBLEM_PREFIX + "wrench")
                            .withStyle(ChatFormatting.GRAY));
                }

                // Screwdriver
                if (((maintenanceProblems >> 1) & 1) == 0) {
                    textList.add(Component.translatable(MAINTENANCE_PROBLEM_PREFIX + "screwdriver")
                            .withStyle(ChatFormatting.GRAY));
                }

                // Soft Mallet
                if (((maintenanceProblems >> 2) & 1) == 0) {
                    textList.add(Component.translatable(MAINTENANCE_PROBLEM_PREFIX + "soft_mallet")
                            .withStyle(ChatFormatting.GRAY));
                }

                // Hammer
                if (((maintenanceProblems >> 3) & 1) == 0) {
                    textList.add(Component.translatable(MAINTENANCE_PROBLEM_PREFIX + "hard_hammer")
                            .withStyle(ChatFormatting.GRAY));
                }

                // Wire Cutters
                if (((maintenanceProblems >> 4) & 1) == 0) {
                    textList.add(Component.translatable(MAINTENANCE_PROBLEM_PREFIX + "wire_cutter")
                            .withStyle(ChatFormatting.GRAY));
                }

                // Crowbar
                if (((maintenanceProblems >> 5) & 1) == 0) {
                    textList.add(Component.translatable(MAINTENANCE_PROBLEM_PREFIX + "crowbar")
                            .withStyle(ChatFormatting.GRAY));
                }
            }
            return this;
        }

        @EnUS("Has Maintenance Problems!")
        @ZhCN("存在故障！")
        private static final String HAS_MAINTENANCE_PROBLEMS_KEY = "gtpm.multiblock.universal.has_problems";

        private void addMaintenanceProblemHeader() {
            textList.add(
                    Component.translatable(HAS_MAINTENANCE_PROBLEMS_KEY).withStyle(ChatFormatting.YELLOW));
        }

        @EnUS("Muffler Hatch is Obstructed!")
        @ZhCN("消声仓受阻！")
        private static final String MUFFLER_OBSTRUCTED_KEY = "gtpm.multiblock.universal.muffler_obstructed";

        @EnUS("Muffler Hatch must have a block of airspace in front of it.")
        @ZhCN("消音仓口前方必须有一格空气。")
        private static final String MUFFLER_OBSTRUCTED_TOOLTIP_KEY = "gtpm.multiblock.universal.muffler_obstructed.tooltip";

        /**
         * Adds two error lines when the machine's muffler hatch is obstructed.
         * <br>
         * Added if the structure is formed and if the passed parameter is true.
         */
        public Builder addMufflerObstructedLine(boolean isObstructed) {
            if (!isStructureFormed)
                return this;
            if (isObstructed) {
                textList.add(Component.translatable(MUFFLER_OBSTRUCTED_KEY)
                        .withStyle(ChatFormatting.RED));
                textList.add(Component.translatable(MUFFLER_OBSTRUCTED_TOOLTIP_KEY)
                        .withStyle(ChatFormatting.GRAY));
            }
            return this;
        }

        @EnUS("Consumes %s per %s ticks")
        @ZhCN("消耗量：%s / %s ticks")
        private static final String FUEL_NEEDED_KEY = "gtpm.multiblock.turbine.fuel_needed";

        /**
         * Adds a fuel consumption line showing the fuel name and the number of ticks per recipe run.
         * <br>
         * Added if structure is formed, the machine is active, and the passed fuelName parameter is not null.
         */
        public Builder addFuelNeededLine(String fuelName, int previousRecipeDuration) {
            if (!isStructureFormed || !isActive || fuelName == null)
                return this;
            Component fuelNeeded = Component.literal(fuelName).withStyle(ChatFormatting.RED);
            Component numTicks = Component.literal(NumberUtils.formatGrouped(previousRecipeDuration))
                    .withStyle(ChatFormatting.AQUA);
            textList.add(Component.translatable(
                    FUEL_NEEDED_KEY,
                    fuelNeeded, numTicks).withStyle(ChatFormatting.GRAY));
            return this;
        }

        /**
         * Insert an empty line into the text list.
         */
        public Builder addEmptyLine() {
            textList.add(EMPTY_COMPONENT);
            return this;
        }

        @EnUS("Energy Output: %s EU/t")
        @ZhCN("能量输出：%s EU/t")
        private static final String CURRENT_ENERGY_PRODUCTION_KEY = "gtpm.multiblock.turbine.energy_per_tick_maxed";

        /**
         * Add custom text dynamically, allowing for custom application logic.
         */
        public Builder addCustom(Consumer<List<Component>> customConsumer) {
            customConsumer.accept(textList);
            return this;
        }

        /*
         * Add a line specifying the current EU/t
         */
        public Builder addCurrentEnergyProductionLine(long euOutput) {
            textList.add(Component.translatable(CURRENT_ENERGY_PRODUCTION_KEY,
                    NumberUtils.formatGrouped(euOutput)).withStyle(ChatFormatting.GRAY));
            return this;
        }
    }
}
