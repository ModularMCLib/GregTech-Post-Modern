package com.modularmc.gtpm.common.machine.multiblock.steam;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTComponentPanelElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MachineTooltip;
import com.modularmc.gtpm.api.machine.fancyconfigurator.ParallelConfigurator;
import com.modularmc.gtpm.api.machine.feature.IUIMachine;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.machine.steam.SteamEnergyRecipeHandler;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.machine.trait.multiblock.ParallelSetting;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.recipe.modifier.RecipeModifier;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.data.GTRecipeModifiers;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@TransVariants(keyPrefix = "gtpm.multiblock.steam",
               value = {
                       @Variant(id = "low_steam",
                                source = "Not enough Steam to run!",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "蒸汽不足，无法运行！")),
                       @Variant(id = "steam_stored",
                                source = "Steam: %s / %s mb",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "蒸汽：%s / %s mB")),
               })
@Trans(key = "gtpm.multiblock.parallel",
       source = "Performing up to %d Recipes in Parallel",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "同时处理至多%d个配方"))
public class SteamParallelMultiblockMachine extends WorkableMultiblockMachine implements IUIMachine {

    private static final double DURATION_MULTIPLIER = 1.5;
    private static final int MAX_EUT = 32;
    public static final RecipeModifier PROCESSING = new RecipeModifier.Described(GTRecipeModifiers.PARALLEL,
            REGISTRATE.tips("steam_parallel", (tips, text) -> {
                var capacity = text.template(lang -> lang.source("Max Parallel: %s")
                        .translation(MinecraftLocale.ZH_CN, "最大并行数：%s"));
                tips.line(TipRole.STAT, text.line(lang -> lang.source("Steam duration multiplier: %s")
                        .translation(MinecraftLocale.ZH_CN, "蒸汽耗时乘数：%s"), DURATION_MULTIPLIER)
                        .withStyle(ChatFormatting.AQUA));
                tips.dynamicLine(TipRole.STAT, context -> capacity.component(
                        context.machine() instanceof SteamParallelMultiblockMachine steam ?
                                steam.getMaxParallels() : configuredParallels())
                        .withStyle(ChatFormatting.AQUA));
                tips.line(TipRole.STAT, text.line(lang -> lang.source("Total power limit: %s")
                        .translation(MinecraftLocale.ZH_CN, "总功耗上限：%s"), TipSpec.value(MAX_EUT + " EU/t"))
                        .withStyle(ChatFormatting.GREEN));
                tips.line(TipRole.FEATURE, text.line(lang -> lang.source("Accepts recipes up to LV")
                        .translation(MinecraftLocale.ZH_CN, "配方电压等级最高为 LV")));
                tips.include(MachineTooltip.BUILT_IN_PARALLEL);
            }));

    @Getter
    private final long maxParallels;

    @Nullable
    private SteamEnergyRecipeHandler steamEnergy = null;

    // if in millibuckets, this is 2.0, Meaning 2mb of steam -> 1 EU
    public static final double CONVERSION_RATE = 2.0;

    public SteamParallelMultiblockMachine(BlockEntityCreationInfo info, long maxParallels) {
        super(info);
        this.maxParallels = Math.max(1, maxParallels);
        attachPersistentTrait("parallel", new ParallelSetting());
    }

    public SteamParallelMultiblockMachine(BlockEntityCreationInfo info) {
        this(info, configuredParallels());
    }

    private static long configuredParallels() {
        return GTPMConfigHolder.INSTANCE.machines.steamMultiParallelAmount;
    }

    @Override
    public void formStructure(String structureName) {
        super.formStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        for (var part : getParts()) {
            if (!PartAbility.STEAM.isApplicable(part.self().getDefinition().getBlock())) continue;
            var handlers = part.getRecipeHandlers();
            for (var hl : handlers) {
                if (!hl.isValid(IO.IN)) continue;
                for (var fluidHandler : hl.getCapability(FluidRecipeCapability.CAP)) {
                    if (!(fluidHandler instanceof NotifiableFluidTank nft)) continue;
                    if (nft.isFluidValid(0, GTMaterials.Steam.getFluid(1))) {
                        steamEnergy = new SteamEnergyRecipeHandler(nft, getConversionRate());
                        addHandlerList(RecipeHandlerList.of(IO.IN, steamEnergy));
                        return;
                    }
                }
            }
        }
        if (steamEnergy == null) { // No steam hatch found
            invalidateStructure(structureName);
        }
    }

    public double getConversionRate() {
        return CONVERSION_RATE;
    }

    /** Steam processing takes 50% longer and caps the combined load at 32 EU/t. */
    @Override
    public ModifierFunction parallelModifier(GTRecipe recipe, long parallelAmount) {
        if (RecipeHelper.getRecipeEUtTier(recipe) > GTValues.LV) return ModifierFunction.NULL;

        // Duration = 1.5x base duration
        // EUt (not steam) = (4/3) * (2/3) * parallels * base EUt, up to a max of 32 EUt
        long eut = recipe.getInputEUt();
        if (eut <= 0) return ModifierFunction.NULL;
        double eutMultiplier = (eut * 0.8888 * parallelAmount <= MAX_EUT) ? (0.8888 * parallelAmount) :
                (double) MAX_EUT / eut;
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallelAmount))
                .durationMultiplier(DURATION_MULTIPLIER)
                .eutMultiplier(eutMultiplier)
                .parallels(parallelAmount)
                .build();
    }

    public void addDisplayText(List<Component> textList) {
        for (var part : getParts()) {
            part.addMultiText(textList);
        }
        if (isFormed()) {
            var workLogic = getWorkLogic();
            if (steamEnergy != null && steamEnergy.getCapacity() > 0) {
                long steamStored = steamEnergy.getStored();
                textList.add(Component.translatable("gtpm.multiblock.steam.steam_stored", steamStored,
                        steamEnergy.getCapacity()));
            }

            if (!workLogic.isWorkingEnabled()) {
                textList.add(Component.translatable("gtpm.multiblock.work_paused"));

            } else if (workLogic.isActive()) {
                textList.add(Component.translatable("gtpm.multiblock.running"));
                var current = recipeLogic.getLastRecipe();
                if (current != null && current.parallels > 1) {
                    textList.add(Component.translatable("gtpm.multiblock.parallel.exact", current.parallels));
                }
                int currentProgress = (int) (recipeLogic.getProgressPercent() * 100);
                double maxInSec = (float) recipeLogic.getDuration() / 20.0f;
                double currentInSec = (float) recipeLogic.getProgress() / 20.0f;
                textList.add(
                        Component.translatable("gtpm.multiblock.progress", String.format("%.2f", (float) currentInSec),
                                String.format("%.2f", (float) maxInSec), currentProgress));
            } else {
                textList.add(Component.translatable("gtpm.multiblock.idling"));
                long limit = getConfiguredParallelLimit();
                if (limit > 0) textList.add(Component.translatable("gtpm.multiblock.parallel", limit));
            }

            if (workLogic.isWaiting()) {
                textList.add(Component.translatable("gtpm.multiblock.steam.low_steam")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.RED)));
            }
        }
    }

    public IGuiTexture getScreenTexture() {
        return GuiTextures.DISPLAY_STEAM.get(GTPMConfigHolder.INSTANCE.machines.steelSteamMultiblocks);
    }

    @Override
    public UI createUI(Player player, MachineUIHolder holder) {
        UIElement root = new UIElement();
        UITemplate.setBounds(root, 0, 0, 176, 216);
        var background = GuiTextures.BACKGROUND_STEAM.get(GTPMConfigHolder.INSTANCE.machines.steelSteamMultiblocks);
        root.style(style -> style.backgroundTexture(background).overflowVisible(true));
        root.addChild(createDisplayScreen());
        root.addChild(UITemplate.bindPlayerInventory(player.getInventory(),
                GuiTextures.SLOT_STEAM.get(GTPMConfigHolder.INSTANCE.machines.steelSteamMultiblocks), 7, 134, true));
        var panel = new ConfiguratorPanel(player, holder, 0, 0).setTexture(background);
        panel.attachConfigurators(new ParallelConfigurator(getTrait(ParallelSetting.TYPE)));
        panel.anchorBottomRight(176, 216, 4);
        root.addChild(panel);
        return UI.of(root);
    }

    private GTScrollerViewElement createDisplayScreen() {
        GTScrollerViewElement screen = new GTScrollerViewElement(7, 4, 162, 121);
        screen.style(style -> style.backgroundTexture(getScreenTexture()));
        screen.viewPort(viewPort -> viewPort
                .layout(layout -> layout.paddingAll(0))
                .style(style -> style.backgroundTexture(getScreenTexture())));
        screen.scrollerStyle(style -> style
                .mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO)
                .horizontalScrollDisplay(ScrollDisplay.NEVER));
        screen.addScrollViewChild(createTitleLabel());
        screen.addScrollViewChild(createDisplayTextPanel());
        return screen;
    }

    private GTLabelElement createTitleLabel() {
        GTLabelElement label = new GTLabelElement(4, 5, 154, 10,
                self().getBlockState().getBlock().getDescriptionId(), true);
        label.textStyle(style -> style
                .textColor(0x404040)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private GTComponentPanelElement createDisplayTextPanel() {
        return new GTComponentPanelElement(4, 17, this::addDisplayText).setMaxWidthLimit(148);
    }
}
