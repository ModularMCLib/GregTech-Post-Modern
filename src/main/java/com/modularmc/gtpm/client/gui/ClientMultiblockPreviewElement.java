package com.modularmc.gtpm.client.gui;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.block.property.GTBlockStateProperties;
import com.modularmc.gtpm.api.data.RotationState;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel;
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Cell;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewOutlines;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewSelection;
import com.modularmc.gtpm.client.gui.multiblock.selection.SelectionVolume;
import com.modularmc.gtpm.client.gui.multiblock.selection.SpaceView;
import com.modularmc.gtpm.client.gui.multiblock.selection.TemplateLinks;
import com.modularmc.gtpm.integration.emi.gui.EmiIngredient;
import com.modularmc.gtpm.integration.jei.gui.JeiIngredient;
import com.modularmc.gtpm.integration.xei.GTXEIHelper;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook;
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftblibrary.sidebar.SidebarGroupGuiButton;
import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Client-owned scene, focus/layer controls and paged materials for one preview window.
 */
@TransVariants(keyPrefix = "gtpm.multiblock",
               value = {
                       @Variant(id = "preview.cell.action.clear_for_air",
                                source = "clear for air",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "清空为空气")),
                       @Variant(id = "preview.cell.action.controller",
                                source = "controller",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "控制器")),
                       @Variant(id = "preview.cell.action.demolish_candidate",
                                source = "demolish",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "拆除")),
                       @Variant(id = "preview.cell.action.ignore_any",
                                source = "ignore",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "忽略")),
                       @Variant(id = "preview.cell.action.keep",
                                source = "keep",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "保留")),
                       @Variant(id = "preview.cell.action.place",
                                source = "place",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "放置")),
                       @Variant(id = "preview.cell.action.update_direction",
                                source = "update direction",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "更新方向")),
                       @Variant(id = "preview.direction.down",
                                source = "Down",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "下")),
                       @Variant(id = "preview.direction.east",
                                source = "East",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "东")),
                       @Variant(id = "preview.direction.north",
                                source = "North",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "北")),
                       @Variant(id = "preview.direction.south",
                                source = "South",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "南")),
                       @Variant(id = "preview.direction.up",
                                source = "Up",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "上")),
                       @Variant(id = "preview.direction.west",
                                source = "West",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "西")),
                       @Variant(id = "preview.rotate",
                                source = "Drag with the right button to rotate",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "按住右键拖动以旋转")),
                       @Variant(id = "preview.box",
                                source = "Drag between blocks. Scroll to adjust depth. Shift adds and Ctrl toggles.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "拖动选择两个角，滚轮调整深度。Shift 追加，Ctrl 切换。")),
                       @Variant(id = "preview.selected",
                                source = "%s selected",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已选 %s 格")),
                       @Variant(id = "preview.linked",
                                source = "%s more linked",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "另有 %s 格联动")),
                       @Variant(id = "preview.zoom",
                                source = "Scroll to zoom, or middle-click and drag to pan",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "滚轮缩放，中键拖动以平移")),
                       @Variant(id = "configuration.main",
                                source = "Main structure",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "主体结构")),
                       @Variant(id = "preview.button.hatches",
                                source = "Ports",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "舱位")),
                       @Variant(id = "preview.button.layer",
                                source = "Y %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "层 %s")),
                       @Variant(id = "preview.button.layer_all",
                                source = "All",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "全部层")),
                       @Variant(id = "preview.button.structure",
                                source = "One",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "聚焦")),
                       @Variant(id = "preview.button.structure_all",
                                source = "All",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "合并")),
                       @Variant(id = "preview.button.reset",
                                source = "Reset",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "复位")),
                       @Variant(id = "preview.tooltip.previous",
                                source = "Previous layer",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "上一层")),
                       @Variant(id = "preview.tooltip.next",
                                source = "Next layer",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "下一层")),
                       @Variant(id = "preview.tooltip.reset",
                                source = "Reset camera and show all layers",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "重置视角并显示全部层")),
                       @Variant(id = "preview.cell.conflict",
                                source = "Conflicting structure targets",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "结构目标冲突")),
                       @Variant(id = "preview.cell.hint",
                                source = "Right-click · Shift for details",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "右键操作 · Shift 查看详情")),
                       @Variant(id = "preview.cell.contribution",
                                source = "%s → %s [%s]",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "%s → %s［%s］")),
                       @Variant(id = "preview.cell.address",
                                source = "Section %s · Repeat %s · Slice %s · Row %s · Column %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "第 %s 段 · 第 %s 次 · 第 %s 层 · %s 行 %s 列")),
                       @Variant(id = "preview.cell.demolition",
                                source = "Demolition target",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "拆除目标")),
                       @Variant(id = "preview.cell.direction",
                                source = "Required direction: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "要求方向：%s")),
                       @Variant(id = "preview.cell.hatch_replaceable",
                                source = "Accepts interchangeable hatches",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "此处可以替换为舱室")),
                       @Variant(id = "preview.cell.position",
                                source = "Relative position: %s, %s, %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "相对坐标：%s, %s, %s")),
                       @Variant(id = "preview.diagnostic.missing_material",
                                source = "Missing material",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "材料不足")),
                       @Variant(id = "preview.material.missing",
                                source = "Missing: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "缺少：%s")),
                       @Variant(id = "preview.material.required",
                                source = "Required: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "需求：%s")),
                       @Variant(id = "preview.material.structure",
                                source = "  %s: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "  %s：%s")),
                       @Variant(id = "preview.tooltip.focus",
                                source = "Focus one selected structure",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "聚焦一个已选结构")),
                       @Variant(id = "preview.tooltip.hatches",
                                source = "Highlight positions that accept hatches",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "高亮可以替换为舱室的位置")),
                       @Variant(id = "preview.tooltip.layer",
                                source = "Show all layers or start from the bottom",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "显示全部层或从底层开始查看")),
               })
@OnlyIn(Dist.CLIENT)
@NullMarked
public final class ClientMultiblockPreviewElement extends UIElement {

    private static final int TOOLBAR_HEIGHT = 22;
    private static final int MATERIAL_BAR_HEIGHT = 24;

    private PreviewVisibility state;
    private MultiblockPreviewLevel previewLevel;
    @Nullable
    private Level sourceLevel;
    private final PreviewScene scene;
    private final GTScrollerViewElement materialViewport;
    private final UIElement predicateViewport = new UIElement();
    private final Object2ObjectMap<GTItemSlotElement, ObjectList<ItemStack>> predicateItems = new Object2ObjectLinkedOpenHashMap<>();
    private @Nullable Consumer<ItemStack> updateJEIMaterial;
    private @Nullable Consumer<ItemStack> updateJEIPredicate;
    private final ObjectList<GTItemSlotElement> materialSlots = new ObjectArrayList<>();
    private ObjectList<ObjectList<ItemStack>> materialCandidates = ObjectList.of();
    private final GTButtonElement focusButton;
    private final GTButtonElement layerButton;
    private final GTButtonElement hatchButton;
    private final GTButtonElement resetButton;
    private final GTLabelElement diagnosticLabel;
    private final boolean showAvailability;
    private final PreviewMenu menu = new PreviewMenu();
    private @Nullable Consumer<PreviewMenu> actions;
    private @Nullable Runnable onSelectionChanged;
    private float sceneAspect;
    private final Long2ObjectMap<StructurePreview.Cell> sceneCells = new Long2ObjectOpenHashMap<>();
    private final LongList loadedPositions = new LongArrayList();
    private final PreviewSelection selection = new PreviewSelection();
    private TemplateLinks links = TemplateLinks.EMPTY;
    private final GTLabelElement linkedCount = new GTLabelElement(7, TOOLBAR_HEIGHT + 14, 110, 10, Component.empty());
    private final PreviewOutlines outlines = new PreviewOutlines();
    private @Nullable SelectionVolume dragSize;
    private final GTLabelElement selectedCount = new GTLabelElement(7, TOOLBAR_HEIGHT + 4, 92, 10, Component.empty());
    private LongList renderedPositions = LongList.of();
    private final PreviewCellRenderHook renderHook = new PreviewCellRenderHook();
    private long renderedViewRevision;
    private @Nullable BlockState cameraControllerState;
    private boolean removed;
    private boolean fullscreen;
    private boolean spacesOnly;
    private long iconCycle = -1;

    public ClientMultiblockPreviewElement(int width, int height, PreviewVisibility initial,
                                          boolean showAvailability) {
        // Cached recipe pages replace state on reset. All callbacks must read the live field.
        state = initial;
        this.showAvailability = showAvailability;
        getStyle().backgroundTexture(GuiTextures.BACKGROUND_INVERSE);
        layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.width(width);
            layout.height(height);
        });
        setOverflowVisible(false);
        Level clientLevel = Minecraft.getInstance().level;
        if (clientLevel == null) {
            throw new IllegalStateException("Cannot create a multiblock preview before the client level is loaded");
        }
        sourceLevel = clientLevel;
        previewLevel = new MultiblockPreviewLevel(clientLevel);

        int sceneHeight = height - TOOLBAR_HEIGHT - MATERIAL_BAR_HEIGHT;
        sceneAspect = (float) width / sceneHeight;
        scene = new PreviewScene(0, TOOLBAR_HEIGHT, width, sceneHeight, selection, this::selectionChanged,
                this::openMenu);
        scene.setAllowXEILookup(false);
        scene.setRenderFacing(false);
        scene.setRenderSelect(false);
        scene.setAfterWorldRender(ignored -> outlines.draw(selection, state.isHighlightHatches(), scene.activeVolume(),
                scene.selectionMode()));
        scene.addEventListener(UIEvents.HOVER_TOOLTIPS, this::addCellTooltips);
        addChild(scene);
        selectedCount.setFontSize(8).setTextColor(0xff8effbb).setTextShadow(true);
        selectedCount.setAllowHitTest(false);
        selectedCount.setDisplay(false);
        linkedCount.setFontSize(8).setTextColor(0xffd2a8ff).setTextShadow(true);
        linkedCount.setAllowHitTest(false);
        linkedCount.setDisplay(false);
        addChildren(selectedCount, linkedCount);

        materialViewport = new GTScrollerViewElement(3, height - MATERIAL_BAR_HEIGHT + 1, width - 6, 22);
        materialViewport.scrollerStyle(style -> style.mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.AUTO).verticalScrollDisplay(ScrollDisplay.NEVER)
                .minScrollPixel(13).maxScrollPixel(13));
        materialViewport.viewPort(port -> port.layout(layout -> layout.paddingAll(0))
                .style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        materialViewport.horizontalScroller(scroller -> {
            scroller.getLayout().height(4).gapColumn(0);
            scroller.headButton(button -> button.setDisplay(false));
            scroller.tailButton(button -> button.setDisplay(false));
            scroller.scrollContainer(
                    track -> track.style(style -> style.backgroundTexture(GuiTextures.SLIDER_BACKGROUND)));
            scroller.scrollBar(thumb -> thumb.buttonStyle(style -> style.baseTexture(GuiTextures.BUTTON)
                    .hoverTexture(GuiTextures.BUTTON).pressedTexture(GuiTextures.BUTTON)));
        });
        materialViewport.viewPort.addEventListener(UIEvents.MOUSE_DOWN, this::startMaterialDrag, true);
        materialViewport.viewPort.addEventListener(UIEvents.DRAG_SOURCE_UPDATE, this::dragMaterials);
        // The container survives material changes; per-slot recipe widgets would retain removed slots.
        if (GTPM.MODS.isEMILoaded()) {
            EmiIngredient.recipeItemSlot(materialViewport, () -> getHoveredItem(materialViewport));
            EmiIngredient.recipeItemSlot(predicateViewport, () -> getHoveredItem(predicateViewport));
        }
        if (GTPM.MODS.isJEILoaded()) {
            updateJEIMaterial = JeiIngredient.recipeItemSlot(materialViewport,
                    () -> getHoveredItem(materialViewport));
            updateJEIPredicate = JeiIngredient.recipeItemSlot(predicateViewport,
                    () -> getHoveredItem(predicateViewport));
        }
        addChild(materialViewport);

        var previous = navigationButton(4, 16, "previous", () -> moveLayer(-1));
        MultiblockWidgets.icon(previous, GuiTextures.BUTTON_LEFT);
        layerButton = navigationButton(22, 38, "layer", () -> moveLayer(state.isAllLayers() ? 1 : 0));
        var next = navigationButton(62, 16, "next", () -> moveLayer(1));
        MultiblockWidgets.icon(next, GuiTextures.BUTTON_RIGHT);
        focusButton = navigationButton(width - 94, 24, "focus", () -> {
            state.focusNext();
            rebuildRenderedCore(false);
            updateNavigationText();
        });
        hatchButton = navigationButton(width - 68, 31, "hatches", () -> {
            state.setHighlightHatches(!state.isHighlightHatches());
            updateNavigationText();
        });
        hatchButton.setText(Component.translatable("gtpm.multiblock.preview.button.hatches"));
        resetButton = navigationButton(width - 35, 31, "reset", () -> {
            if (cameraControllerState != null) orientCamera(cameraControllerState);
            state.showAllLayers();
            clearSelection();
            rebuildRenderedCore(true);
            updateNavigationText();
        });
        resetButton.setText(Component.translatable("gtpm.multiblock.preview.button.reset"));
        resetButton.getStyle().tooltips(Component.translatable("gtpm.multiblock.preview.tooltip.reset"),
                Component.translatable("gtpm.multiblock.preview.box"),
                Component.translatable("gtpm.multiblock.preview.rotate"),
                Component.translatable("gtpm.multiblock.preview.zoom"));
        addChildren(previous, layerButton, next, focusButton, hatchButton, resetButton);

        diagnosticLabel = new GTLabelElement(8, height - MATERIAL_BAR_HEIGHT - 14, width - 16, 10, Component.empty());
        diagnosticLabel.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8));
        diagnosticLabel.setTextColor(0xffff6060);
        diagnosticLabel.setTextShadow(true);
        diagnosticLabel.setTextWrap(TextWrap.HIDE);
        diagnosticLabel.setAllowHitTest(false);
        addChild(diagnosticLabel);

        predicateViewport.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                .left(4).top(TOOLBAR_HEIGHT + 4).width(18).height(sceneHeight - 8));
        predicateViewport.setOverflowVisible(false);
        predicateViewport.setAllowHitTest(false);
        predicateViewport.setDisplay(false);
        addChild(predicateViewport);

        rebuildPreview(true);
    }

    public void resize(int width, int height) {
        menu.close();
        getLayout().width(width).height(height);
        int sceneHeight = height - TOOLBAR_HEIGHT - MATERIAL_BAR_HEIGHT;
        sceneAspect = (float) width / sceneHeight;
        scene.getLayout().width(width).height(sceneHeight);
        materialViewport.getLayout().top(height - MATERIAL_BAR_HEIGHT + 1).width(width - 6);
        focusButton.getLayout().left(width - 94);
        hatchButton.getLayout().left(width - 68);
        resetButton.getLayout().left(width - 35);
        diagnosticLabel.getLayout().top(height - MATERIAL_BAR_HEIGHT - 14).width(width - 16);
        layoutCandidates(height);
        // LDLib reinitializes the cached recipe UI when returning from full screen. Its children
        // keep their view state, but onRemoved has already disposed the preview world and renderer.
        if (removed && getModularUI() != null && !getModularUI().isRemoved()) {
            removed = false;
            rebuildForLevel(Minecraft.getInstance().level);
        } else if (!removed) {
            fitCamera();
        }
    }

    public void setFullscreen(boolean fullscreen) {
        if (this.fullscreen && !fullscreen && GTPM.MODS.FTB_LIBRARY.isLoaded()) FTBSupport.setSidebarVisible(true);
        this.fullscreen = fullscreen;
        getStyle().backgroundTexture(fullscreen ? IGuiTexture.EMPTY : GuiTextures.BACKGROUND_INVERSE);
    }

    public void setPreview(StructurePreview preview) {
        setPreview(preview, false, TemplateLinks.EMPTY);
    }

    public void setPreview(StructurePreview preview, boolean spacesOnly, TemplateLinks links) {
        menu.close();
        this.links = links;
        if (this.spacesOnly != spacesOnly) {
            clearSelection();
            this.spacesOnly = spacesOnly;
            materialViewport.setDisplay(!spacesOnly);
            hatchButton.setDisplay(!spacesOnly);
        }
        clearCandidates();
        state.setPreview(preview);
        rebuildPreview(true);
    }

    public void reset(StructurePreview preview) {
        menu.close();
        clearCandidates();
        selection.clear();
        links = TemplateLinks.EMPTY;
        state = new PreviewVisibility(preview);
        materialViewport.horizontalScroller.setNormalizedValue(0);
        rebuildPreview(true);
    }

    private void rebuildPreview(boolean resetCamera) {
        runOnRenderThread(() -> {
            if (removed) return;
            releaseLoadedBlocks();
            if (sourceLevel == null) {
                sceneCells.clear();
                scene.setLevel(previewLevel);
                scene.setBlocks(LongList.of(), renderHook, resetCamera);
                rebuildMaterials();
                updateNavigationText();
                updateDiagnosticText();
                return;
            }
            sceneCells.clear();
            BlockState controllerState = null;
            var scenePos = new BlockPos.MutableBlockPos();
            for (StructurePreview.Cell cell : state.getPreview().cells()) {
                if (cell.renderState().isAir() != spacesOnly) continue;
                long packedPos = PreviewSelection.scenePosition(cell.relativePos());
                scenePos.set(packedPos);
                var blockInfo = spacesOnly ? SpaceView.marker(cell) : cell.renderInfo().createBlockInfo();
                previewLevel.addBlock(scenePos, blockInfo);
                if (cell.worldPos() != null) {
                    previewLevel.copyMachineAppearance(sourceLevel, cell.worldPos(), scenePos);
                }
                loadedPositions.add(packedPos);
                sceneCells.put(packedPos, cell);
                if (cell.controller()) controllerState = cell.renderState();
            }
            // Scene installs a core filter: attach it only after every block initializer has run.
            scene.setLevel(previewLevel);
            if (controllerState != null && controllerState != cameraControllerState) {
                cameraControllerState = controllerState;
                orientCamera(controllerState);
            }
            rebuildRenderedCore(resetCamera);
            rebuildMaterials();
            updateNavigationText();
            updateDiagnosticText();
        });
    }

    private void orientCamera(BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof MetaMachineBlock block)) return;
        var definition = block.getDefinition();
        var rotation = definition.getRotationState();
        Direction front = rotation == RotationState.NONE ? Direction.NORTH :
                controllerState.getValue(rotation.property);
        Direction upwards = controllerState.hasProperty(GTBlockStateProperties.UPWARDS_FACING) ?
                controllerState.getValue(GTBlockStateProperties.UPWARDS_FACING) : Direction.NORTH;
        Direction up = RelativeDirection.UP.getRelative(front, upwards, false);
        Direction right = RelativeDirection.RIGHT.getRelative(front, upwards, false);
        // Look at the controller's front, right and top in the same coordinate frame as the resolved structure.
        var eye = new Vector3f(front.getStepX(), front.getStepY(), front.getStepZ()).mul(2)
                .add(right.getStepX(), right.getStepY(), right.getStepZ())
                .add(up.getStepX(), up.getStepY(), up.getStepZ());
        scene.setCameraYawAndPitch((float) Math.toDegrees(Math.atan2(eye.z, eye.x)),
                (float) Math.toDegrees(Math.atan2(eye.y, Math.hypot(eye.x, eye.z))));
    }

    private void rebuildRenderedCore(boolean resetCamera) {
        var visible = state.visibleCells();
        outlines.clear();
        var rendered = new LongArrayList(visible.size());
        for (var cell : visible) {
            if (cell.renderState().isAir() != spacesOnly) continue;
            long pos = PreviewSelection.scenePosition(cell.relativePos());
            rendered.add(pos);
            outlines.add(pos, cell);
        }
        renderedPositions = rendered;
        selection.retainVisible(rendered);
        updateSelection();
        scene.setBlocks(rendered, renderHook, resetCamera);
        if (resetCamera) fitCamera();
        renderedViewRevision = state.getViewRevision();
    }

    private void fitCamera() {
        if (!renderedPositions.isEmpty()) {
            var center = scene.getCenter();
            double radiusSquared = 0;
            for (int i = 0; i < renderedPositions.size(); i++) {
                long pos = renderedPositions.getLong(i);
                double x = Math.abs(BlockPos.getX(pos) + 0.5 - center.x) + 0.5;
                double y = Math.abs(BlockPos.getY(pos) + 0.5 - center.y) + 0.5;
                double z = Math.abs(BlockPos.getZ(pos) + 0.5 - center.z) + 0.5;
                radiusSquared = Math.max(radiusSquared, x * x + y * y + z * z);
            }
            double halfFov = Math.atan(Math.tan(Math.toRadians(scene.getRenderer().getFov() / 2)) *
                    Math.min(1, sceneAspect));
            scene.setZoom((float) (Math.sqrt(radiusSquared) / Math.sin(halfFov) * 1.1));
        }
    }

    private ItemStack getHoveredItem(UIElement viewport) {
        var ui = getModularUI();
        var hit = ui.ui.rootElement.hitTest(ui.getLastMouseX(), ui.getLastMouseY());
        var hovered = hit == null ? null : hit.getA();
        return hovered instanceof GTItemSlotElement slot && viewport.isAncestorOf(slot) ?
                slot.getValue() : ItemStack.EMPTY;
    }

    public void clearCandidates() {
        if (updateJEIPredicate != null) updateJEIPredicate.accept(ItemStack.EMPTY);
        predicateViewport.clearAllChildren();
        predicateItems.clear();
        predicateViewport.setDisplay(false);
    }

    public void addCandidates(ObjectList<ItemStack> items, ObjectList<Component> tooltips) {
        if (items.isEmpty()) return;
        var slot = new GTItemSlotElement();
        slot.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).width(18).height(18));
        slot.setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT);
        slot.setOnAddedTooltips((element, tips) -> tips.addAll(tooltips));
        slot.setItem(items.getFirst(), false);
        predicateItems.put(slot, items);
        predicateViewport.addChild(slot);
        layoutCandidates((int) getSizeHeight());
        predicateViewport.setDisplay(true);
    }

    private void layoutCandidates(int previewHeight) {
        int rows = Math.max(1, (previewHeight - MATERIAL_BAR_HEIGHT - TOOLBAR_HEIGHT - 8) / 18);
        int index = 0;
        for (var slot : predicateItems.keySet()) {
            slot.getLayout().left(index / rows * 18).top(index % rows * 18);
            index++;
        }
        predicateViewport.getLayout().left(4).top(TOOLBAR_HEIGHT + 4)
                .width(Math.ceilDiv(index, rows) * 18).height(Math.min(index, rows) * 18);
    }

    private void rebuildMaterials() {
        if (updateJEIMaterial != null) updateJEIMaterial.accept(ItemStack.EMPTY);
        materialViewport.clearAllScrollViewChildren();
        materialSlots.clear();
        materialCandidates = state.getPreview().materials().stream()
                .<ObjectList<ItemStack>>map(material -> material.candidates().stream()
                        .map(candidate -> candidate
                                .copyWithCount((int) Math.min(material.required(), Integer.MAX_VALUE)))
                        .collect(ObjectImmutableList.toList()))
                .collect(ObjectImmutableList.toList());
        for (int index = 0; index < materialCandidates.size(); index++) {
            GTItemSlotElement slot = getSlot(index);
            materialViewport.addScrollViewChild(slot);
            materialSlots.add(slot);
        }
        updateMaterialIcons(System.currentTimeMillis() / 1000);
    }

    private GTItemSlotElement getSlot(int slotIndex) {
        GTItemSlotElement slot = new GTItemSlotElement();
        slot.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.left(slotIndex * 18);
            layout.top(0);
            layout.width(18);
            layout.height(18);
        });
        slot.setIngredientIO(GTXEIHelper.input());
        slot.setBackgroundTexture(GuiTextures.SLOT);
        slot.setItemCountDecorationXOffset(ClientMultiblockPreviewElement::countDecorationOffset);
        slot.setOnAddedTooltips((element, tooltips) -> addMaterialTooltips(
                state.getPreview().materials().get(slotIndex), tooltips));
        slot.xeiRecipeIngredient();
        return slot;
    }

    private void startMaterialDrag(UIEvent event) {
        if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT && materialScrollRange() > 0) {
            materialViewport.viewPort.startDrag(materialViewport, null);
        }
    }

    private void dragMaterials(UIEvent event) {
        if (event.dragHandler.getDraggingObject() != materialViewport) return;
        float range = materialScrollRange();
        if (range > 0) {
            var scrollbar = materialViewport.horizontalScroller;
            float delta = materialViewport.viewPort.getLocalMouseNormal(event.deltaX, event.deltaY).x;
            scrollbar.setNormalizedValue(scrollbar.getNormalizedValue() - delta / range);
        }
        event.hasHandler = true;
    }

    private float materialScrollRange() {
        return materialViewport.getContainerWidth() - materialViewport.viewPort.getContentWidth();
    }

    private void updateMaterialIcons(long cycle) {
        for (int i = 0; i < materialSlots.size(); i++) {
            var values = materialCandidates.get(i);
            materialSlots.get(i).setItem(values.isEmpty() ? ItemStack.EMPTY : values.get((int) (cycle % values.size())),
                    false);
        }
    }

    private void addMaterialTooltips(StructurePreview.Material material, List<Component> tooltips) {
        tooltips.add(Component.translatable("gtpm.multiblock.preview.material.required", material.required()));
        for (StructurePreview.StructureAmount structure : material.structures()) {
            tooltips.add(Component.translatable("gtpm.multiblock.preview.material.structure",
                    structureName(structure.structureName()), structure.required()));
        }
        if (showAvailability && state.getPreview().availabilityKnown()) {
            if (material.missing() > 0) {
                tooltips.add(Component.translatable("gtpm.multiblock.preview.material.missing", material.missing()));
            }
        }
    }

    /** Invoked on the client thread when the menu opens, so actions see the current selection and page. */
    /** Open the same floating command surface from an explicit toolbar shortcut. */
    public void openActions(UIElement anchor, Component title, Consumer<PreviewMenu> actions) {
        menu.open(anchor, 0, anchor.getContentHeight(), title, actions);
    }

    public void setActions(Consumer<PreviewMenu> actions) {
        this.actions = actions;
    }

    public @Nullable Cell primaryCell() {
        return selection.positions().isEmpty() ? null : sceneCells.get(selection.primary());
    }

    /** Snapshot only on command, preserving the most recently picked block as the edit source. */
    public ObjectList<Cell> selectedCells() {
        var first = primaryCell();
        if (first == null) return ObjectList.of();
        var cells = new ObjectArrayList<Cell>(selection.positions().size());
        cells.add(first);
        var positions = selection.positions().iterator();
        while (positions.hasNext()) {
            long pos = positions.nextLong();
            if (pos != selection.primary()) cells.add(sceneCells.get(pos));
        }
        return cells;
    }

    /** Query a void action without copying a potentially volume-sized list of selected cells. */
    public boolean hasSelectedVoid(boolean unrestricted) {
        if (!spacesOnly) return false;
        var positions = selection.positions().iterator();
        while (positions.hasNext()) {
            if (SpaceView.unrestricted(sceneCells.get(positions.nextLong())) == unrestricted) return true;
        }
        return false;
    }

    public void clearSelection() {
        selection.clear();
        selectionChanged();
    }

    private void addCellTooltips(UIEvent event) {
        BlockPosFace hovered = scene.getLastHoverPosFace();
        if (hovered == null || menu.getParent() != null) return;
        Cell cell = sceneCells.get(hovered.pos().asLong());
        if (cell == null) return;
        var tooltips = new ObjectArrayList<Component>();
        boolean detail = Screen.hasShiftDown();
        boolean demolition = cell.demolitionTarget();
        Component name = spacesOnly ? SpaceView.labelFor(cell) : cell.renderState().getBlock().getName();
        if (!detail && state.getPreview().availabilityKnown() && !cell.conflict() && !demolition)
            name = name.copy().append(" · ").append(actionName(cell.representative()));
        tooltips.add(name);
        var pos = cell.relativePos();
        tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.position", pos.getX(), pos.getY(), pos.getZ())
                .withStyle(ChatFormatting.GRAY));
        if (cell.conflict())
            tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.conflict").withStyle(ChatFormatting.RED));
        if (demolition)
            tooltips.add(
                    Component.translatable("gtpm.multiblock.preview.cell.demolition").withStyle(ChatFormatting.RED));
        if (detail) {
            for (var contribution : cell.contributions()) {
                tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.contribution",
                        structureName(contribution.structureName()), contribution.targetState().getBlock().getName(),
                        actionName(contribution)));
                var key = contribution.cellKey();
                tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.address", key.unitIndex() + 1,
                        key.repetition() + 1, key.innerSlice() + 1, key.row() + 1, key.column() + 1)
                        .withStyle(ChatFormatting.GRAY));
                Direction direction = contribution.requiredDirection();
                if (direction != null)
                    tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.direction",
                            Component.translatable("gtpm.multiblock.preview.direction." + direction.getName())));
                if (contribution.hatchReplaceable())
                    tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.hatch_replaceable"));
            }
            tooltips.add(PreviewMenu.text("help"));
        } else {
            tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.hint").withStyle(ChatFormatting.GRAY));
        }
        event.hoverTooltips = new HoverTooltips(tooltips, null, null, ItemStack.EMPTY);
    }

    private static Component actionName(StructurePreview.Contribution contribution) {
        return Component.translatable("gtpm.multiblock.preview.cell.action." +
                contribution.action().name().toLowerCase(Locale.ROOT));
    }

    public void setOnSelectionChanged(Runnable changed) {
        onSelectionChanged = changed;
    }

    /** An uncommitted predicate must keep its target. Orbit and zoom remain available. */
    public void setSelectionLocked(boolean locked) {
        if (scene.isSelectionLocked() == locked) return;
        scene.setSelectionLocked(locked);
        for (var control : getChildren()) {
            if (control instanceof GTButtonElement button && button != hatchButton) button.setActive(!locked);
        }
    }

    private void selectionChanged() {
        clearCandidates();
        updateSelection();
        if (onSelectionChanged != null) onSelectionChanged.run();
    }

    private void updateSelection() {
        outlines.select(selection.positions());
        var linked = links.related(selection.positions());
        for (int i = 0; i < linked.size(); i++) {
            long pos = linked.getLong(i);
            var cell = sceneCells.get(pos);
            if (cell != null && (state.isAllLayers() || cell.relativePos().getY() == state.getVisibleLayer()))
                outlines.link(pos);
        }
        // Hidden layers are affected too. Keep their count visible while the user inspects a slice.
        linkedCount.setDisplay(!linked.isEmpty());
        if (!linked.isEmpty())
            linkedCount.setValue(Component.translatable("gtpm.multiblock.preview.linked", linked.size()));
        updateSelectionCount();
    }

    private void updateSelectionCount() {
        int size = selection.positions().size();
        selectedCount.setDisplay(size > 0);
        selectedCount.setTextColor(0xff8effbb);
        if (size > 0) selectedCount.setValue(Component.translatable("gtpm.multiblock.preview.selected", size));
    }

    private void openMenu(Vector2f point) {
        var title = selection.positions().isEmpty() ? PreviewMenu.text("actions") :
                Component.translatable("gtpm.multiblock.preview.selected", selection.positions().size());
        menu.open(scene, point.x, point.y, title, list -> {
            if (actions != null) actions.accept(list);
            if (scene.isSelectionLocked()) return;
            var cell = primaryCell();
            if (cell != null) {
                list.item(spacesOnly ? SpaceView.textFor("same") : PreviewMenu.text("same"), () -> selectSame(cell));
                if (state.isAllLayers()) list.item(PreviewMenu.text("only_layer"), () -> {
                    state.showLayer(cell.relativePos().getY());
                    rebuildRenderedCore(false);
                    selectionChanged();
                    updateNavigationText();
                });
            }
            if (!state.isAllLayers())
                list.item(Component.translatable("gtpm.multiblock.preview.button.layer_all"),
                        () -> moveLayer(0));
            list.more(PreviewMenu.text("select"), this::selectionActions);
        });
    }

    private void selectionActions(PreviewMenu list) {
        list.item(PreviewMenu.text("all"), () -> {
            selection.select(renderedPositions, PreviewSelection.Mode.REPLACE);
            selectionChanged();
        });
        list.item(PreviewMenu.text("invert"), () -> {
            selection.select(renderedPositions, PreviewSelection.Mode.TOGGLE);
            selectionChanged();
        });
        list.item(PreviewMenu.text("clear"), () -> {
            selection.clear();
            selectionChanged();
        });
        var cell = primaryCell();
        if (cell != null && state.getPreview().structures().size() > 1) list.item(PreviewMenu.text("focus"), () -> {
            state.setFocusedStructure(cell.representative().structureName());
            rebuildRenderedCore(false);
            updateNavigationText();
        });
    }

    private void selectSame(Cell cell) {
        var block = cell.renderState().getBlock();
        var matches = new LongArrayList();
        for (int i = 0; i < renderedPositions.size(); i++) {
            long pos = renderedPositions.getLong(i);
            var candidate = sceneCells.get(pos);
            if (spacesOnly ? SpaceView.unrestricted(candidate) == SpaceView.unrestricted(cell) :
                    candidate.renderState().is(block))
                matches.add(pos);
        }
        long anchor = selection.primary();
        selection.select(matches, PreviewSelection.Mode.REPLACE);
        selection.focus(anchor);
        selectionChanged();
    }

    private void moveLayer(int delta) {
        if (delta == 0) state.showAllLayers();
        else state.stepLayer(delta);
        rebuildRenderedCore(false);
        selectionChanged();
        updateNavigationText();
    }

    public void copyNavigationFrom(ClientMultiblockPreviewElement other) {
        selection.copyFrom(other.selection);
        state.copyNavigationFrom(other.state);
        if (removed) return;
        rebuildRenderedCore(false);
        updateNavigationText();
    }

    private void updateNavigationText() {
        focusButton.setDisplay(state.getPreview().structures().size() > 1);
        String focus = state.getFocusedStructure();
        focusButton.setText(focus == null ?
                Component.translatable("gtpm.multiblock.preview.button.structure_all") :
                Component.translatable("gtpm.multiblock.preview.button.structure"));
        focusButton.getStyle().tooltips(focus == null ?
                Component.translatable("gtpm.multiblock.preview.tooltip.focus") :
                structureName(focus));
        layerButton.setText(state.isAllLayers() ?
                Component.translatable("gtpm.multiblock.preview.button.layer_all") :
                Component.translatable("gtpm.multiblock.preview.button.layer", state.getVisibleLayer()));
        MultiblockWidgets.selected(hatchButton, state.isHighlightHatches());
    }

    private static Component structureName(String name) {
        return Component.translatable(name.equals(MultiblockControllerMachine.DEFAULT_STRUCTURE) ?
                "gtpm.multiblock.configuration.main" : name);
    }

    private void updateDiagnosticText() {
        diagnosticLabel.setText(state.getPreview().materials().stream().anyMatch(material -> material.missing() > 0) ?
                Component.translatable("gtpm.multiblock.preview.diagnostic.missing_material") : Component.empty());
    }

    private void releaseLoadedBlocks() {
        // Hidden cells still own block entities that must be initialized and released with the whole preview.
        previewLevel.setBlockFilter(null);
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < loadedPositions.size(); i++) {
            pos.set(loadedPositions.getLong(i));
            BlockEntity blockEntity = previewLevel.getBlockEntity(pos);
            if (blockEntity != null && !blockEntity.isRemoved()) blockEntity.setRemoved();
            previewLevel.removeBlock(pos, false);
        }
        loadedPositions.clear();
        outlines.clear();
    }

    @Override
    public void screenTick() {
        super.screenTick();
        long cycle = System.currentTimeMillis() / 1000;
        if (iconCycle != cycle) {
            iconCycle = cycle;
            updateMaterialIcons(cycle);
            for (var entry : predicateItems.object2ObjectEntrySet()) {
                var items = entry.getValue();
                entry.getKey().setItem(items.get((int) (cycle % items.size())), false);
            }
        }
        Level currentLevel = Minecraft.getInstance().level;
        if (currentLevel != sourceLevel) {
            rebuildForLevel(currentLevel);
        } else if (renderedViewRevision != state.getViewRevision()) {
            rebuildRenderedCore(false);
            updateNavigationText();
        }
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        if (fullscreen && GTPM.MODS.FTB_LIBRARY.isLoaded()) FTBSupport.setSidebarVisible(false);
        var volume = scene.activeVolume();
        if (volume != dragSize) {
            dragSize = volume;
            if (volume == null) updateSelectionCount();
            else {
                selectedCount.setDisplay(true);
                selectedCount.setTextColor(0xffffffff);
                selectedCount
                        .setValue(Component.literal(volume.width() + " × " + volume.height() + " × " + volume.depth()));
            }
        }
        if (updateJEIMaterial != null) updateJEIMaterial.accept(getHoveredItem(materialViewport));
        if (updateJEIPredicate != null) updateJEIPredicate.accept(getHoveredItem(predicateViewport));
        super.drawBackgroundAdditional(context);
    }

    private void rebuildForLevel(@Nullable Level currentLevel) {
        runOnRenderThread(() -> {
            if (removed || sourceLevel == currentLevel) return;
            releaseLoadedBlocks();
            sceneCells.clear();
            sourceLevel = currentLevel;
            previewLevel = currentLevel == null ?
                    new MultiblockPreviewLevel() : new MultiblockPreviewLevel(currentLevel);
            if (currentLevel == null) {
                scene.setLevel(previewLevel);
                scene.setBlocks(LongList.of(), renderHook, true);
            } else {
                rebuildPreview(true);
            }
        });
    }

    @Override
    protected void onRemoved() {
        if (fullscreen && GTPM.MODS.FTB_LIBRARY.isLoaded()) FTBSupport.setSidebarVisible(true);
        menu.close();
        removed = true;
        releaseLoadedBlocks();
        sourceLevel = null;
        previewLevel = new MultiblockPreviewLevel();
        sceneCells.clear();
        super.onRemoved();
    }

    private static GTButtonElement navigationButton(int x, int width, String key, Runnable click) {
        var button = MultiblockWidgets.action(x, 4, width, Component.empty(), click);
        button.getStyle().tooltips(Component.translatable("gtpm.multiblock.preview.tooltip." + key));
        return button;
    }

    private static int countDecorationOffset(ItemStack stack) {
        int count = stack.getCount();
        if (count >= 100_000) return 9;
        if (count >= 10_000) return 6;
        if (count >= 1_000) return 3;
        return 0;
    }

    private static void runOnRenderThread(Runnable action) {
        if (RenderSystem.isOnRenderThread()) action.run();
        else RenderSystem.recordRenderCall(action::run);
    }

    private static final class FTBSupport {

        private static void setSidebarVisible(boolean visible) {
            var screen = Minecraft.getInstance().screen;
            if (screen == null) return;
            for (var child : screen.children()) {
                if (child instanceof SidebarGroupGuiButton sidebar) {
                    sidebar.visible = visible;
                    sidebar.active = visible;
                }
            }
        }
    }

    private final class PreviewCellRenderHook implements ISceneBlockRenderHook {

        @Override
        public void applyVertexConsumerWrapper(Level world, BlockPos pos, BlockState state,
                                               WorldSceneRenderer.VertexConsumerWrapper wrapper,
                                               RenderType layer, float partialTicks) {
            Cell cell = sceneCells.get(pos.asLong());
            float red;
            float green;
            float blue;
            if (cell.conflict()) {
                red = 1.0f;
                green = 0.18f;
                blue = 0.92f;
            } else {
                red = green = blue = 1.0f;
            }
            if (!ClientMultiblockPreviewElement.this.state.isFocused(cell)) {
                red *= 0.3f;
                green *= 0.3f;
                blue *= 0.3f;
            }
            wrapper.setColorMultiplier(red, green, blue, 1);
        }
    }
}
