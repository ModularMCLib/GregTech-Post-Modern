package com.modularmc.gtpm.integration.xei;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.data.DimensionMarker;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.gui.texture.OreTexture;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.OverclockingLogic;
import com.modularmc.gtpm.api.recipe.RecipeCondition;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.ui.GTRecipeTypeUI;
import com.modularmc.gtpm.api.recipe.ui.GTRecipeTypeUI.RecipeUISize;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.tooltip.TipLine;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.machine.multiblock.electric.FusionReactorMachine;
import com.modularmc.gtpm.common.recipe.condition.DimensionCondition;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.mmclutils.api.collection.map.enums.Enum2ObjectMap;
import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import com.google.common.collect.Table;
import com.google.common.collect.Tables;
import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Predicate;

/**
 * Builds the shared recipe UI and ingredient elements used by recipe viewers.
 */
@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "recipe_memory_widget.tooltip.0",
                                source = "§7Left click to automatically input this recipe into the crafting grid",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7左键点击可自动将该配方输入至合成格")),
                       @Variant(id = "recipe_memory_widget.tooltip.1",
                                source = "§7Shift click to lock/unlock this recipe",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7按住Shift并点击以锁定或解锁该配方")),
                       @Variant(id = "universal.clear_nbt_recipe.tooltip",
                                source = "§cThis will destroy all contents!",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§c这将清除所有内容物！")),
                       @Variant(id = "gui.fuel_amount",
                                source = "Fuel Amount:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "燃料总量：")),
                       @Variant(id = "gui.sort",
                                source = "Sort",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "分类")),
                       @Variant(id = "item_list.item_stored",
                                source = "§7Stored: %d",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7储量：%d")),
                       @Variant(id = "recipe.eu.total",
                                source = "%s EU/t",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s EU/t")),
                       @Variant(id = "oc.tooltip.0",
                                source = "Min: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最低：%s")),
                       @Variant(id = "oc.tooltip.1",
                                source = "Left click to increase the OC",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "左键单击增加超频等级")),
                       @Variant(id = "oc.tooltip.2",
                                source = "Right click to decrease the OC",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "右键单击降低超频等级")),
                       @Variant(id = "oc.tooltip.3",
                                source = "Middle click to reset the OC",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "中键单击重设超频等级")),
                       @Variant(id = "oc.tooltip.4",
                                source = "Hold Shift to change by Perfect OC",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "按住Shift以无损超频显示")),
                       @Variant(id = "recipe.computation_per_tick",
                                source = "Min. Computation: %s CWU/t",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最小算力：%s CWU/t")),
                       @Variant(id = "recipe.eu",
                                source = "Usage: %s A @ %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "功耗：%sA @ %s")),
                       @Variant(id = "recipe.eu_inverted",
                                source = "Generation: %s A @ %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "产能功率：%sA @ %s")),
                       @Variant(id = "recipe.total_computation",
                                source = "Computation: %s CWU",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "算力：%s CWU")),
               })
public final class GTRecipeUI {

    private static final int TEXT_X = 3;
    private static final int LINE_HEIGHT = GTRecipeXEIHelper.LINE_HEIGHT;
    // Minecraft's chat colors assume a dark background. Keep the voltage hues legible on both surfaces.
    private static final int[] LIGHT_TIERS = {
            0x45474B, 0x414851, 0x006583, 0x9A5100, 0x773D92, 0x1D4199, 0xA23178, 0xA32329,
            0x006869, 0x77131B, 0x1D6723, 0x16531C, 0x856000, 0x2049A0, 0xA31D1D
    };
    private static final int[] DARK_TIERS = {
            0xACB4C0, 0xD0D5D8, 0x55FFFF, 0xFFAA00, 0xDA8EFA, 0x859CFF, 0xFF8AFF, 0xFF6666,
            0x7ED6EC, 0xFF7777, 0x7DFF8A, 0x62DE83, 0xFFFF65, 0x9DABFF, 0xFF6666
    };

    private GTRecipeUI() {}

    public static UI createUI(GTRecipeDefinition recipe, int recipeTier, int chanceTier) {
        var storages = Tables.newCustomTable(new Enum2ObjectMap<>(IO.class),
                Reference2ObjectArrayMap<RecipeCapability<?>, Object>::new);
        var contents = Tables.newCustomTable(new Enum2ObjectMap<>(IO.class),
                Reference2ObjectArrayMap<RecipeCapability<?>, List<Content>>::new);
        collectStorage(storages, contents, recipe, capability -> true);

        return new RecipeLayout(recipe, storages, contents, recipeTier, chanceTier).createUI();
    }

    public static ModularUI createModularUI(GTRecipeDefinition recipe, int recipeTier, int chanceTier) {
        return ModularUI.of(createUI(recipe, recipeTier, chanceTier));
    }

    /**
     * Creates ingredient elements only for capabilities that need UI-based recipe-viewer extraction.
     * Excluded capabilities do not allocate display containers or contribute a research slot.
     */
    public static List<UIElement> createXEIIngredientElements(GTRecipeDefinition recipe, int recipeTier,
                                                              int chanceTier,
                                                              Predicate<RecipeCapability<?>> capabilityFilter) {
        var storages = Tables.newCustomTable(new Enum2ObjectMap<>(IO.class),
                Reference2ObjectArrayMap<RecipeCapability<?>, Object>::new);
        var contents = Tables.newCustomTable(new Enum2ObjectMap<>(IO.class),
                Reference2ObjectArrayMap<RecipeCapability<?>, List<Content>>::new);
        collectStorage(storages, contents, recipe, capabilityFilter);
        var recipeHolder = new GTRecipeTypeUI.RecipeHolder(GTRecipeTypeUI.XEI_PROGRESS, storages,
                DataComponentMap.EMPTY, recipe.conditions, false, false);
        var elements = new ObjectArrayList<UIElement>();
        for (var capabilityEntry : contents.rowMap().entrySet()) {
            IO io = capabilityEntry.getKey();
            for (var contentsEntry : capabilityEntry.getValue().entrySet()) {
                RecipeCapability<?> capability = contentsEntry.getKey();
                Object storage = storages.get(io, capability);
                List<Content> capabilityContents = contentsEntry.getValue();
                for (int index = 0; index < capabilityContents.size(); index++) {
                    UIElement element = capability.createElement();
                    if (element == null) {
                        continue;
                    }
                    element.setId("%s_%d".formatted(capability.slotName(io), index));
                    capability.applyElementInfo(element, index, true, io, recipeHolder, recipe.recipeType,
                            recipe, capabilityContents.get(index), storage, recipeTier, chanceTier);
                    elements.add(element);
                }
            }
        }

        if (recipe.recipeType.isHasResearchSlot() && capabilityFilter.test(ItemRecipeCapability.CAP)) {
            GTItemSlotElement element = ItemRecipeCapability.CAP.createElement();
            int index = recipe.recipeType.getMaxInputs(ItemRecipeCapability.CAP);
            element.setId("%s_%d".formatted(ItemRecipeCapability.CAP.slotName(IO.IN), index));
            ItemRecipeCapability.CAP.applyElementInfo(element, index, true, IO.IN, recipeHolder,
                    recipe.recipeType, null, null, storages.get(IO.IN, ItemRecipeCapability.CAP), recipeTier,
                    chanceTier);
            elements.add(element);
        }
        return List.copyOf(elements);
    }

    private static final class RecipeLayout {

        private final GTRecipeDefinition recipe;
        private final Table<IO, RecipeCapability<?>, Object> storages;
        private final Table<IO, RecipeCapability<?>, List<Content>> contents;
        private final GTRecipeTypeUI recipeUI;
        private final RecipeUISize rootSize;
        private final RecipeUISize templateSize;
        private final int templateX;
        private final int minTier;
        private final int recipeTier;
        private final List<GTLabelElement> recipeParaTexts = new ObjectArrayList<>();
        private int tier;
        private long recipeVoltageTooltipEUt;
        private OverclockingLogic overclockingLogic = OverclockingLogic.LOSSY;
        private UIElement root;
        private UIElement recipeContentRoot;
        private UIElement voltageClickArea;
        private GTLabelElement recipeVoltageText;
        private GTLabelElement voltageTextWidget;

        private RecipeLayout(GTRecipeDefinition recipe,
                             Table<IO, RecipeCapability<?>, Object> storages,
                             Table<IO, RecipeCapability<?>, List<Content>> contents,
                             int recipeTier,
                             int chanceTier) {
            this.recipe = recipe;
            this.storages = storages;
            this.contents = contents;
            this.recipeUI = recipe.recipeType.getRecipeUI();
            this.rootSize = recipeUI.getXEIRecipeUISize();
            this.templateSize = recipeUI.getRecipeUISize(false, false);
            this.templateX = Math.max((rootSize.width() - templateSize.width()) / 2, 0);
            this.minTier = RecipeHelper.getRecipeEUtTier(recipe);
            this.recipeTier = Mth.clamp(recipeTier, minTier, GTValues.MAX);
            this.tier = Mth.clamp(chanceTier, minTier, GTValues.MAX);
        }

        private UI createUI() {
            root = new UIElement();
            root.style(style -> style.backgroundTexture(GuiTextures.colorRect(
                    OreTexture.isDark() ? 0xFF282F3C : 0xFFC6C6C6)));
            root.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.width(rootSize.width());
                layout.height(rootSize.height());
            });

            UI template = createRecipeContent();
            attachRecipeContent(template.rootElement);
            addStaticXEIInfo();
            addRecipeIdButton(root, recipe, rootSize);
            return UI.of(root, template.stylesheets);
        }

        private UI createRecipeContent() {
            UI template = recipeUI.createUITemplate(GTRecipeTypeUI.XEI_PROGRESS, storages,
                    DataComponentMap.EMPTY, recipe.conditions);
            recipeUI.applyRecipeContent(template, contents, recipe, recipeTier, tier);
            template.rootElement.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.left(templateX);
                layout.top(0);
            });
            return template;
        }

        private void attachRecipeContent(UIElement contentRoot) {
            if (recipeContentRoot != null) {
                root.removeChild(recipeContentRoot);
            }
            recipeContentRoot = contentRoot;
            root.addChildAt(recipeContentRoot, 0);
        }

        private void addStaticXEIInfo() {
            int yOffset = addRecipeParameterTexts();

            int[] cwuYOffset = { yOffset };
            addCWUInfo(root, rootSize, recipe, recipe.inputs.get(CWURecipeCapability.CAP), false, cwuYOffset);
            addCWUInfo(root, rootSize, recipe, recipe.tickInputs.get(CWURecipeCapability.CAP), true, cwuYOffset);
            addCWUInfo(root, rootSize, recipe, recipe.outputs.get(CWURecipeCapability.CAP), false, cwuYOffset);
            addCWUInfo(root, rootSize, recipe, recipe.tickOutputs.get(CWURecipeCapability.CAP), true, cwuYOffset);

            addConditionAndDataInfos(root, rootSize, recipe, cwuYOffset[0]);
            recipeUI.appendXEIUI(recipe, root, rootSize);
        }

        private int addRecipeParameterTexts() {
            int textsY = templateSize.height() + 5 - LINE_HEIGHT;
            long eu = RecipeHelper.getRealEUtWithIO(recipe);
            for (Component text : GTRecipeXEIHelper.getRecipeParaText(recipe, recipe.duration, eu)) {
                textsY += LINE_HEIGHT;
                GTLabelElement label = createLabel(text, TEXT_X, textsY, rootSize.width() - 2 * TEXT_X);
                root.addChild(label);
                recipeParaTexts.add(label);
            }

            if (eu != 0) {
                textsY += LINE_HEIGHT;
                int minVoltageTier = RecipeHelper.getRecipeEUtTier(recipe);
                float minAmperage = (float) Math.abs(eu) / GTValues.V[minVoltageTier];
                Component text = Component.translatable(eu > 0 ? "gtpm.recipe.eu" : "gtpm.recipe.eu_inverted",
                        FormattingUtil.formatNumber2Places(minAmperage), GTValues.VN[minVoltageTier])
                        .withStyle(ChatFormatting.UNDERLINE);
                recipeVoltageText = createLabel(text, TEXT_X, textsY, rootSize.width() - 2 * TEXT_X);
                recipeVoltageTooltipEUt = Math.abs(eu);
                recipeVoltageText.addEventListener(UIEvents.HOVER_TOOLTIPS,
                        event -> event.hoverTooltips = new HoverTooltips(List.of(createRecipeVoltageTooltip()), null,
                                null, null));
                root.addChild(recipeVoltageText);

                if (eu > 0) {
                    addVoltageTierText(recipe.recipeType.isOffsetVoltageText() ? getOffsetVoltageY() : textsY);
                }
            }

            return textsY;
        }

        private void addVoltageTierText(int y) {
            int x = getVoltageXOffset(tier, rootSize.width());
            voltageTextWidget = createLabel(tierText(tier), x, y, rootSize.width() - x);
            root.addChild(voltageTextWidget);

            voltageClickArea = new UIElement();
            voltageClickArea.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.left(x);
                layout.top(y);
                layout.width(rootSize.width() - x);
                layout.height(LINE_HEIGHT);
            });
            voltageClickArea.addEventListener(UIEvents.MOUSE_DOWN, this::setRecipeOC);
            voltageClickArea.addEventListener(UIEvents.HOVER_TOOLTIPS,
                    event -> event.hoverTooltips = new HoverTooltips(getVoltageTierTooltips(), null, null, null));
            root.addChild(voltageClickArea);
        }

        private int getOffsetVoltageY() {
            return rootSize.height() - recipe.recipeType.getVoltageTextOffset();
        }

        private void setRecipeOC(UIEvent event) {
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                setTier(tier + 1);
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                setTier(tier - 1);
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                setTier(minTier);
            } else {
                return;
            }
            overclockingLogic = event.isShiftDown() ?
                    OverclockingLogic.PERFECT : OverclockingLogic.LOSSY;
            if (recipe.recipeType == GTRecipeTypes.FUSION_RECIPES) {
                overclockingLogic = FusionReactorMachine.FUSION_OC;
            }
            updateRecipeOverclockPreview();
            event.stopPropagation();
        }

        private void setTier(int tier) {
            this.tier = Mth.clamp(tier, minTier, GTValues.MAX);
        }

        private void updateRecipeOverclockPreview() {
            OverclockPreview preview = calculateOverclockPreview();
            List<Component> texts = GTRecipeXEIHelper.getRecipeParaText(recipe, preview.duration(), preview.eut());
            for (int i = 0; i < texts.size() && i < recipeParaTexts.size(); i++) {
                recipeParaTexts.get(i).setValue(texts.get(i));
            }
            if (voltageTextWidget != null) {
                voltageTextWidget.setValue(tierText(tier));
                int x = getVoltageXOffset(tier, rootSize.width());
                voltageTextWidget.layout(layout -> {
                    layout.left(x);
                    layout.width(rootSize.width() - x);
                });
                voltageClickArea.layout(layout -> {
                    layout.left(x);
                    layout.width(rootSize.width() - x);
                });
            }
            if (recipeVoltageText != null) {
                float minAmperage = (float) preview.eut() / GTValues.V[tier];
                recipeVoltageText.setValue(Component.translatable("gtpm.recipe.eu",
                        FormattingUtil.formatNumber2Places(minAmperage), GTValues.VN[tier])
                        .withStyle(ChatFormatting.UNDERLINE));
                recipeVoltageTooltipEUt = preview.eut();
            }
            attachRecipeContent(createRecipeContent().rootElement);
        }

        private OverclockPreview calculateOverclockPreview() {
            long inputEUt = recipe.getInputEUt();
            int duration = recipe.duration;

            if (tier > minTier && inputEUt > 0) {
                int overclocks = tier - minTier;
                if (minTier == GTValues.ULV) {
                    overclocks--;
                }
                var result = overclockingLogic.calculate(inputEUt, recipe.duration, overclocks, GTValues.V[tier], 0, 1);
                duration /= result.speedFactor();
                inputEUt *= result.powerFactor();
            }
            return new OverclockPreview(duration, inputEUt);
        }

        private List<Component> getVoltageTierTooltips() {
            var lines = new ObjectArrayList<Component>(5);
            lines.add(new TipLine(Component.translatable("gtpm.oc.tooltip.0", GTValues.VNF[minTier]), TipRole.STAT));
            lines.add(new TipLine(Component.translatable("gtpm.oc.tooltip.1"), TipRole.LEFT_CLICK));
            lines.add(new TipLine(Component.translatable("gtpm.oc.tooltip.2"), TipRole.RIGHT_CLICK));
            lines.add(new TipLine(Component.translatable("gtpm.oc.tooltip.3"), TipRole.MIDDLE_CLICK));
            lines.add(new TipLine(Component.translatable("gtpm.oc.tooltip.4"), TipRole.KEY));
            return lines;
        }

        private Component createRecipeVoltageTooltip() {
            return Component.translatable("gtpm.recipe.eu.total",
                    NumberUtils.formatGrouped(Math.abs(recipeVoltageTooltipEUt)))
                    .withStyle(ChatFormatting.UNDERLINE);
        }
    }

    private record OverclockPreview(int duration, long eut) {}

    private static Component tierText(int tier) {
        int color = (OreTexture.isDark() ? DARK_TIERS : LIGHT_TIERS)[tier];
        return Component.literal(GTValues.VN[tier]).withColor(color);
    }

    private static void addCWUInfo(UIElement root, RecipeUISize rootSize, GTRecipeDefinition recipe,
                                   List<Content> contents, boolean perTick, int[] yOffset) {
        if (contents == null) {
            return;
        }
        if (perTick) {
            long cwu = CWURecipeCapability.sum(contents);
            yOffset[0] += LINE_HEIGHT;
            root.addChild(createLabel(Component.translatable("gtpm.recipe.computation_per_tick",
                    NumberUtils.formatGrouped(cwu)), TEXT_X, yOffset[0], rootSize.width() - 2 * TEXT_X));
        }
        long work = RecipeData.getLong(recipe.data, CWURecipeCapability.TOTAL_CWU);
        if (work > 0) {
            yOffset[0] += LINE_HEIGHT;
            root.addChild(createLabel(Component.translatable("gtpm.recipe.total_computation",
                    NumberUtils.formatGrouped(work)), TEXT_X, yOffset[0],
                    rootSize.width() - 2 * TEXT_X));
        }
    }

    private static void addConditionAndDataInfos(UIElement root, RecipeUISize rootSize,
                                                 GTRecipeDefinition recipe, int yOffset) {
        for (RecipeCondition<?> condition : recipe.conditions) {
            Component tooltip = condition.getTooltips();
            if (tooltip == null) {
                continue;
            }
            if (condition instanceof DimensionCondition dimCondition) {
                root.addChild(createDimensionMarker(dimCondition, rootSize));
            } else {
                yOffset += LINE_HEIGHT;
                root.addChild(createLabel(tooltip, TEXT_X, yOffset, rootSize.width() - 2 * TEXT_X));
            }
        }
        for (var dataInfo : recipe.recipeType.getDataInfos()) {
            yOffset += LINE_HEIGHT;
            root.addChild(createLabel(Component.literal(dataInfo.apply(recipe.data)), TEXT_X, yOffset,
                    rootSize.width() - 2 * TEXT_X));
        }
    }

    private static GTItemSlotElement createDimensionMarker(DimensionCondition condition, RecipeUISize rootSize) {
        DimensionMarker dimMarker = GTRegistries.DIMENSION_MARKERS.getOptional(condition.getDimension().location())
                .orElse(new DimensionMarker(DimensionMarker.MAX_TIER,
                        () -> Blocks.BARRIER, DimensionCondition.getDimensionName(condition.getDimension())));
        ItemStack icon = dimMarker.getIcon();
        CustomItemStackHandler handler = new CustomItemStackHandler(1);
        GTItemSlotElement slot = new GTItemSlotElement(handler, 0);
        handler.setStackInSlot(0, icon);
        slot.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.left(rootSize.width() - 44);
            layout.top(rootSize.height() - 32);
            layout.width(18);
            layout.height(18);
        });
        slot.setCanTakeItems(false);
        slot.setCanPutItems(false);
        slot.setIngredientIO(GTXEIHelper.input());
        slot.setBackgroundTexture(IGuiTexture.EMPTY);
        if (GTPMConfigHolder.INSTANCE.compat.showDimensionTier) {
            slot.setContentOverlay(
                    GuiTextures.text("T" + (dimMarker.tier >= DimensionMarker.MAX_TIER ? "?" : dimMarker.tier))
                            .scale(0.75f).transform(-3.0f, 5.0f));
        }
        slot.xeiRecipeSlot();
        return slot;
    }

    private static GTLabelElement createLabel(Component text, int x, int y, int width) {
        GTLabelElement label = new GTLabelElement(x, y, Math.max(width, 0), LINE_HEIGHT, text);
        label.textStyle(style -> style.textWrap(TextWrap.NONE).textColor(OreTexture.textColor()).textShadow(false));
        return label;
    }

    private static int getVoltageXOffset(int tier, int width) {
        int x = width - switch (tier) {
            case GTValues.ULV, GTValues.LuV, GTValues.ZPM, GTValues.UHV, GTValues.UEV, GTValues.UXV -> 20;
            case GTValues.OpV, GTValues.MAX -> 22;
            case GTValues.UIV -> 18;
            case GTValues.IV -> 12;
            default -> 14;
        };
        if (!GTPM.MODS.isEMILoaded()) {
            x -= 3;
        }
        return x;
    }

    private static void addRecipeIdButton(UIElement root, GTRecipeDefinition recipe, RecipeUISize rootSize) {
        if (GTPM.isProd()) {
            return;
        }
        String recipeId = String.valueOf(recipe.id);
        GTButtonElement button = new GTButtonElement(rootSize.width() - 18, rootSize.height() - 30, 15, 15);
        button.setText(Component.literal("ID"));
        button.setOnClick(event -> Minecraft.getInstance().keyboardHandler.setClipboard(recipeId));
        button.addEventListener(UIEvents.HOVER_TOOLTIPS, event -> event.hoverTooltips = new HoverTooltips(
                List.of(Component.literal("click to copy: " + recipeId)), null, null, null));
        root.addChild(button);
    }

    public static void collectStorage(Table<IO, RecipeCapability<?>, Object> storages,
                                      Table<IO, RecipeCapability<?>, List<Content>> contents,
                                      GTRecipeDefinition recipe,
                                      Predicate<RecipeCapability<?>> capabilityFilter) {
        collectContents(contents, recipe.inputs, IO.IN, capabilityFilter);
        collectContents(contents, recipe.tickInputs, IO.IN, capabilityFilter);
        collectContainers(storages, contents, recipe, IO.IN);

        collectContents(contents, recipe.outputs, IO.OUT, capabilityFilter);
        collectContents(contents, recipe.tickOutputs, IO.OUT, capabilityFilter);
        collectContainers(storages, contents, recipe, IO.OUT);
    }

    private static void collectContents(Table<IO, RecipeCapability<?>, List<Content>> contents,
                                        Reference2ObjectMap<RecipeCapability<?>, List<Content>> recipeContents,
                                        IO io,
                                        Predicate<RecipeCapability<?>> capabilityFilter) {
        var entries = Reference2ObjectMaps.fastIterator(recipeContents);
        while (entries.hasNext()) {
            var entry = entries.next();
            RecipeCapability<?> cap = entry.getKey();
            if (!capabilityFilter.test(cap)) {
                continue;
            }
            List<Content> entryContents = entry.getValue();
            List<Content> existing = contents.get(io, cap);
            if (existing == null) {
                contents.put(io, cap, entryContents);
            } else {
                var fullContents = new ObjectArrayList<Content>(existing.size() + entryContents.size());
                fullContents.addAll(existing);
                fullContents.addAll(entryContents);
                contents.put(io, cap, fullContents);
            }
        }
    }

    private static void collectContainers(Table<IO, RecipeCapability<?>, Object> storages,
                                          Table<IO, RecipeCapability<?>, List<Content>> contents,
                                          GTRecipeDefinition recipe,
                                          IO io) {
        if (!contents.containsRow(io)) {
            return;
        }
        var row = contents.row(io);
        for (var entry : row.entrySet()) {
            var cap = entry.getKey();
            var slots = cap.createXEIContainerContents(entry.getValue(), recipe, io);
            int maxSlots = io == IO.IN ? recipe.recipeType.getMaxInputs(cap) : recipe.recipeType.getMaxOutputs(cap);
            while (slots.size() < maxSlots) {
                slots.add(null);
            }
            var container = cap.createXEIContainer(slots);
            if (container != null) {
                storages.put(io, cap, container);
            }
        }
    }
}
