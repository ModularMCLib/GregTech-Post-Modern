package com.modularmc.gtpm.client.gui

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.block.MetaMachineBlock
import com.modularmc.gtpm.api.block.property.GTBlockStateProperties
import com.modularmc.gtpm.api.data.RotationState
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.machine.MachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure.Contribution
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.danger
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.icon
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.ink
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected
import com.modularmc.gtpm.client.gui.multiblock.selection.*
import com.modularmc.gtpm.client.gui.multiblock.selection.EmptyCellOverlay.Companion.labelFor
import com.modularmc.gtpm.client.gui.multiblock.selection.EmptyCellOverlay.Companion.marker
import com.modularmc.gtpm.client.gui.multiblock.selection.EmptyCellOverlay.Companion.textFor
import com.modularmc.gtpm.client.gui.multiblock.selection.EmptyCellOverlay.Companion.unrestricted
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu.Companion.text
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewSelection.Companion.scenePosition
import com.modularmc.gtpm.client.gui.multiblock.terminal.ActionCounts
import com.modularmc.gtpm.integration.emi.gui.EmiIngredient
import com.modularmc.gtpm.integration.jei.gui.JeiIngredient
import com.modularmc.gtpm.integration.xei.GTXEIHelper

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.BlockPos
import net.minecraft.core.BlockPos.MutableBlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap
import com.lowdragmc.lowdraglib2.gui.ui.elements.*
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext
import com.lowdragmc.lowdraglib2.gui.ui.style.BasicStyle
import com.lowdragmc.lowdraglib2.gui.ui.style.LayoutStyle
import com.mojang.blaze3d.pipeline.RenderCall
import com.mojang.blaze3d.systems.RenderSystem
import dev.ftb.mods.ftblibrary.sidebar.SidebarGroupGuiButton
import dev.vfyjxf.taffy.style.TaffyPosition
import it.unimi.dsi.fastutil.longs.Long2ObjectMap
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.*
import org.joml.Vector2f
import org.joml.Vector3f
import org.lwjgl.glfw.GLFW

import java.util.function.BiConsumer
import java.util.function.Consumer
import java.util.function.Supplier
import kotlin.math.*

/**
 * Client-owned scene, focus/layer controls and paged materials for one preview window.
 */
@OnlyIn(Dist.CLIENT)
class ClientMultiblockPreviewElement(width: Int, height: Int, private var state: PreviewVisibility, private val showAvailability: Boolean) : UIElement() {
	@field:TransVariants(
		keyPrefix = "gtpm.multiblock",
		value = [
			Variant(
				id = "preview.cell.action.clear_for_air",
				source = "clear for air",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "清空为空气")],
			), Variant(
				id = "preview.cell.action.controller",
				source = "controller",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "控制器")],
			), Variant(
				id = "preview.cell.action.demolish_candidate",
				source = "demolish",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "拆除")],
			), Variant(
				id = "preview.cell.action.ignore_any",
				source = "ignore",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "忽略")],
			), Variant(
				id = "preview.cell.action.skip",
				source = "Skipped",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "跳过")],
			), Variant(
				id = "preview.cell.action.keep",
				source = "keep",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "保留")],
			), Variant(
				id = "preview.cell.action.place",
				source = "place",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "放置")],
			), Variant(
				id = "preview.cell.action.update_direction",
				source = "update direction",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "更新方向")],
			), Variant(
				id = "preview.direction.down",
				source = "Down",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "下")],
			), Variant(
				id = "preview.direction.east",
				source = "East",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "东")],
			), Variant(
				id = "preview.direction.north",
				source = "North",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "北")],
			), Variant(
				id = "preview.direction.south",
				source = "South",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "南")],
			), Variant(
				id = "preview.direction.up",
				source = "Up",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "上")],
			), Variant(
				id = "preview.direction.west",
				source = "West",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "西")],
			), Variant(
				id = "preview.rotate",
				source = "Drag with the right button to rotate",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "按住右键拖动以旋转")],
			), Variant(
				id = "preview.box",
				source = "Drag between blocks. Scroll to adjust depth. Shift adds and Ctrl toggles.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "拖动选择两个角，滚轮调整深度。Shift 追加，Ctrl 切换。",
					),
				],
			), Variant(
				id = "preview.selected",
				source = "%s selected",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已选 %s 格")],
			), Variant(
				id = "preview.linked",
				source = "%s more linked",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "另有 %s 格联动")],
			), Variant(
				id = "preview.zoom",
				source = "Scroll to zoom, or middle-click and drag to pan",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "滚轮缩放，中键拖动以平移")],
			), Variant(
				id = "configuration.main",
				source = "Main structure",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "主体结构")],
			), Variant(
				id = "preview.button.hatches",
				source = "Ports",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "舱位")],
			), Variant(
				id = "preview.button.layer",
				source = "Y %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "层 %s")],
			), Variant(
				id = "preview.button.layer_all",
				source = "All",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "全部层")],
			), Variant(
				id = "preview.button.structure",
				source = "One",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "聚焦")],
			), Variant(
				id = "preview.button.structure_all",
				source = "All",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "合并")],
			), Variant(
				id = "preview.button.reset",
				source = "Reset",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "复位")],
			), Variant(
				id = "preview.tooltip.previous",
				source = "Previous layer",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "上一层")],
			), Variant(
				id = "preview.tooltip.next",
				source = "Next layer",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "下一层")],
			), Variant(
				id = "preview.tooltip.reset",
				source = "Reset camera and show all layers",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重置视角并显示全部层")],
			), Variant(
				id = "preview.cell.conflict",
				source = "Conflicting structure targets",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "结构目标冲突")],
			), Variant(
				id = "preview.cell.hint",
				source = "Right-click · Shift for details",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "右键操作 · Shift 查看详情")],
			), Variant(
				id = "preview.cell.contribution",
				source = "%s → %s [%s]",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s → %s［%s］")],
			), Variant(
				id = "preview.cell.address",
				source = "Section %s · Repeat %s · Slice %s · Row %s · Column %s",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "第 %s 段 · 第 %s 次 · 第 %s 层 · %s 行 %s 列",
					),
				],
			), Variant(
				id = "preview.cell.demolition",
				source = "Demolition target",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "拆除目标")],
			), Variant(
				id = "preview.cell.direction",
				source = "Required direction: %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "要求方向：%s")],
			), Variant(
				id = "preview.cell.hatch_replaceable",
				source = "Accepts interchangeable hatches",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "此处可以替换为舱室")],
			), Variant(
				id = "preview.cell.position",
				source = "Relative position: %s, %s, %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "相对坐标：%s, %s, %s")],
			), Variant(
				id = "preview.diagnostic.missing_material",
				source = "Missing material",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "材料不足")],
			), Variant(
				id = "preview.material.available",
				source = "Available: %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可用：%s")],
			), Variant(
				id = "preview.material.missing",
				source = "Missing: %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "缺少：%s")],
			), Variant(
				id = "preview.material.required",
				source = "Required: %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "需求：%s")],
			), Variant(
				id = "preview.material.structure",
				source = "  %s: %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  %s：%s")],
			), Variant(
				id = "preview.tooltip.focus",
				source = "Focus one selected structure",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "聚焦一个已选结构")],
			), Variant(
				id = "preview.tooltip.hatches",
				source = "Highlight positions that accept hatches",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "高亮可以替换为舱室的位置")],
			), Variant(
				id = "preview.tooltip.layer",
				source = "Show all layers or start from the bottom",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "显示全部层或从底层开始查看")],
			),
		],
	)
	private var previewLevel: MultiblockPreviewLevel
	private var sourceLevel: Level?
	private val scene: PreviewScene
	private val materialViewport: GTScrollerViewElement
	private val predicateViewport = UIElement()
	private val predicateItems: Object2ObjectMap<GTItemSlotElement, ObjectList<ItemStack>> =
		Object2ObjectLinkedOpenHashMap<GTItemSlotElement, ObjectList<ItemStack>>()
	private var updateJEIMaterial: Consumer<ItemStack>? = null
	private var updateJEIPredicate: Consumer<ItemStack>? = null
	private val materialSlots: ObjectList<GTItemSlotElement> = ObjectArrayList<GTItemSlotElement>()
	private var materialCandidates: ObjectList<ObjectList<ItemStack>> = ObjectList.of<ObjectList<ItemStack>>()
	private val focusButton: GTButtonElement
	private val layerButton: GTButtonElement
	private val hatchButton: GTButtonElement
	private val resetButton: GTButtonElement
	private val diagnosticLabel: GTLabelElement
	private val menu = PreviewMenu()
	private var actions: Consumer<PreviewMenu>? = null
	private var onSelectionChanged: Runnable? = null
	private var sceneAspect: Float
	private val sceneCells: Long2ObjectMap<ResolvedStructure.Cell> = Long2ObjectOpenHashMap<ResolvedStructure.Cell>()
	private val loadedPositions: LongList = LongArrayList()
	private val selection = PreviewSelection()
	private var links = TemplateLinks.EMPTY
	private val linkedCount = GTLabelElement(7, TOOLBAR_HEIGHT + 14, 110, 10, Component.empty())
	private val outlines = PreviewOutlines()
	private var dragSize: SelectionVolume? = null
	private val selectedCount = GTLabelElement(7, TOOLBAR_HEIGHT + 4, 92, 10, Component.empty())
	private var renderedPositions: LongList = LongList.of()
	private val renderHook = PreviewCellRenderHook()
	private var renderedViewRevision: Long = 0
	private var cameraControllerState: BlockState? = null
	private var removed = false
	private var fullscreen = false
	private var spacesOnly = false
	private var iconCycle: Long = -1

	init {
		// Cached recipe pages replace state on reset. All callbacks must read the live field.
		getStyle().backgroundTexture(GuiTextures.BACKGROUND_INVERSE)
		layout(
			Consumer { layout: LayoutStyle ->
				layout.positionType(TaffyPosition.ABSOLUTE)
				layout.width(width.toFloat())
				layout.height(height.toFloat())
			},
		)
		setOverflowVisible(false)
		val clientLevel: Level? = Minecraft.getInstance().level
		checkNotNull(clientLevel) { "Cannot create a multiblock preview before the client level is loaded" }
		sourceLevel = clientLevel
		previewLevel = MultiblockPreviewLevel(clientLevel)

		val sceneHeight: Int = height - TOOLBAR_HEIGHT - MATERIAL_BAR_HEIGHT
		sceneAspect = width.toFloat() / sceneHeight
		scene = PreviewScene(
			0,
			TOOLBAR_HEIGHT,
			width,
			sceneHeight,
			selection,
			Runnable { this.selectionChanged() },
			Consumer { point: Vector2f -> this.openMenu(point) },
		)
		scene.setAllowXEILookup(false)
		scene.setRenderFacing(false)
		scene.setRenderSelect(false)
		scene.setAfterWorldRender(
			Consumer { ignored: Scene? ->
				outlines.draw(
					selection,
					state.isHighlightHatches,
					scene.activeVolume(),
					scene.selectionMode(),
				)
			},
		)
		scene.addEventListener(
			UIEvents.HOVER_TOOLTIPS,
			UIEventListener { event: UIEvent -> this.addCellTooltips(event) },
		)
		addChild(scene)
		selectedCount.setFontSize(8f).setTextColor(ink()).setTextShadow(false)
		selectedCount.setAllowHitTest(false)
		selectedCount.setDisplay(false)
		linkedCount.setFontSize(8f).setTextColor(ink()).setTextShadow(false)
		linkedCount.setAllowHitTest(false)
		linkedCount.setDisplay(false)
		addChildren(selectedCount, linkedCount)

		materialViewport = GTScrollerViewElement(4, height - MATERIAL_BAR_HEIGHT + 1, width - 8, 22)
		materialViewport.scrollerStyle(
			Consumer { style: ScrollerView.ScrollerViewStyle ->
				style.mode(ScrollerMode.HORIZONTAL)
					.horizontalScrollDisplay(ScrollDisplay.AUTO).verticalScrollDisplay(ScrollDisplay.NEVER)
					.minScrollPixel(13f).maxScrollPixel(13f)
			},
		)
		materialViewport.viewPort(
			Consumer { port: UIElement ->
				port.layout(Consumer { layout: LayoutStyle -> layout.paddingAll(0f) })
					.style(Consumer { style: BasicStyle -> style.backgroundTexture(IGuiTexture.EMPTY) })
			},
		)
		materialViewport.horizontalScroller(
			Consumer { scroller: Scroller ->
				scroller.layout.height(4f).gapColumn(0f)
				scroller.headButton(Consumer { button: Button -> button.setDisplay(false) })
				scroller.tailButton(Consumer { button: Button -> button.setDisplay(false) })
				scroller.scrollContainer(
					Consumer { track: UIElement ->
						track.style(
							Consumer { style: BasicStyle ->
								style.backgroundTexture(
									GuiTextures.SLIDER_BACKGROUND,
								)
							},
						)
					},
				)
				scroller.scrollBar(
					Consumer { thumb: Button ->
						thumb.buttonStyle(
							Consumer { style: Button.ButtonStyle ->
								style.baseTexture(GuiTextures.BUTTON)
									.hoverTexture(GuiTextures.BUTTON).pressedTexture(GuiTextures.BUTTON)
							},
						)
					},
				)
			},
		)
		materialViewport.viewPort.addEventListener(
			UIEvents.MOUSE_DOWN,
			UIEventListener { event: UIEvent -> this.startMaterialDrag(event) },
			true,
		)
		materialViewport.viewPort.addEventListener(
			UIEvents.DRAG_SOURCE_UPDATE,
			UIEventListener { event: UIEvent -> this.dragMaterials(event) },
		)
		// The container survives material changes; per-slot recipe widgets would retain removed slots.
		if (GTPM.MODS.isEMILoaded()) {
			EmiIngredient.recipeItemSlot(materialViewport, Supplier { getHoveredItem(materialViewport) })
			EmiIngredient.recipeItemSlot(predicateViewport, Supplier { getHoveredItem(predicateViewport) })
		}
		if (GTPM.MODS.isJEILoaded()) {
			updateJEIMaterial = JeiIngredient.recipeItemSlot(
				materialViewport,
				Supplier { getHoveredItem(materialViewport) },
			)
			updateJEIPredicate = JeiIngredient.recipeItemSlot(
				predicateViewport,
				Supplier { getHoveredItem(predicateViewport) },
			)
		}
		addChild(materialViewport)

		val previous: GTButtonElement = navigationButton(4, 16, "previous", Runnable { moveLayer(-1) })
		icon(previous, GuiTextures.BUTTON_LEFT)
		layerButton = navigationButton(22, 38, "layer", Runnable { moveLayer(if (state.isAllLayers) 1 else 0) })
		val next: GTButtonElement = navigationButton(62, 16, "next", Runnable { moveLayer(1) })
		icon(next, GuiTextures.BUTTON_RIGHT)
		focusButton = navigationButton(
			width - 94,
			24,
			"focus",
			Runnable {
				state.focusNext()
				rebuildRenderedCore(false)
				updateNavigationText()
			},
		)
		hatchButton = navigationButton(
			width - 68,
			31,
			"hatches",
			Runnable {
				state.isHighlightHatches = !state.isHighlightHatches
				updateNavigationText()
			},
		)
		hatchButton.setText(Component.translatable("gtpm.multiblock.preview.button.hatches"))
		resetButton = navigationButton(
			width - 35,
			31,
			"reset",
			Runnable {
				cameraControllerState?.let(::orientCamera)
				state.showAllLayers()
				clearSelection()
				rebuildRenderedCore(true)
				updateNavigationText()
			},
		)
		resetButton.setText(Component.translatable("gtpm.multiblock.preview.button.reset"))
		resetButton.style.tooltips(
			Component.translatable("gtpm.multiblock.preview.tooltip.reset"),
			Component.translatable("gtpm.multiblock.preview.box"),
			Component.translatable("gtpm.multiblock.preview.rotate"),
			Component.translatable("gtpm.multiblock.preview.zoom"),
		)
		addChildren(previous, layerButton, next, focusButton, hatchButton, resetButton)

		diagnosticLabel = GTLabelElement(8, height - MATERIAL_BAR_HEIGHT - 14, width - 16, 10, Component.empty())
		diagnosticLabel.textStyle(
			Consumer { style: TextElement.TextStyle ->
				style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8f)
			},
		)
		diagnosticLabel.setTextColor(danger())
		diagnosticLabel.setTextShadow(false)
		diagnosticLabel.setTextWrap(TextWrap.HIDE)
		diagnosticLabel.setAllowHitTest(false)
		addChild(diagnosticLabel)

		predicateViewport.layout(
			Consumer { layout: LayoutStyle ->
				layout.positionType(TaffyPosition.ABSOLUTE)
					.left(4f).top((TOOLBAR_HEIGHT + 4).toFloat()).width(18f).height((sceneHeight - 8).toFloat())
			},
		)
		predicateViewport.setOverflowVisible(false)
		predicateViewport.setAllowHitTest(false)
		predicateViewport.setDisplay(false)
		addChild(predicateViewport)

		rebuildPreview(true)
	}

	fun resize(width: Int, height: Int) {
		menu.close()
		getLayout().width(width.toFloat()).height(height.toFloat())
		val sceneHeight: Int = height - TOOLBAR_HEIGHT - MATERIAL_BAR_HEIGHT
		sceneAspect = width.toFloat() / sceneHeight
		scene.layout.width(width.toFloat()).height(sceneHeight.toFloat())
		materialViewport.layout.top((height - MATERIAL_BAR_HEIGHT + 1).toFloat()).width((width - 8).toFloat())
		focusButton.layout.left((width - 94).toFloat())
		hatchButton.layout.left((width - 68).toFloat())
		resetButton.layout.left((width - 35).toFloat())
		diagnosticLabel.layout.top((height - MATERIAL_BAR_HEIGHT - 14).toFloat()).width((width - 16).toFloat())
		layoutCandidates(height)
		// LDLib reinitializes the cached recipe UI when returning from full screen. Its children
		// keep their view state, but onRemoved has already disposed the preview world and renderer.
		if (removed && modularUI?.isRemoved == false) {
			removed = false
			rebuildForLevel(Minecraft.getInstance().level)
		} else if (!removed) {
			fitCamera()
		}
	}

	fun setFullscreen(fullscreen: Boolean) {
		if (this.fullscreen && !fullscreen && GTPM.MODS.FTB_LIBRARY.isLoaded()) FTBSupport.setSidebarVisible(true)
		this.fullscreen = fullscreen
	}

	fun setPreview(preview: ResolvedStructure) {
		setPreview(preview, false, TemplateLinks.EMPTY)
	}

	fun setPreview(preview: ResolvedStructure, spacesOnly: Boolean, links: TemplateLinks) {
		menu.close()
		val refit = state.preview.cells.size != preview.cells.size || this.spacesOnly != spacesOnly || !showAvailability
		this.links = links
		if (this.spacesOnly != spacesOnly) {
			clearSelection()
			this.spacesOnly = spacesOnly
			materialViewport.setDisplay(!spacesOnly)
			hatchButton.setDisplay(!spacesOnly)
		}
		clearCandidates()
		state.replace(preview)
		rebuildPreview(refit)
	}

	fun reset(preview: ResolvedStructure) {
		menu.close()
		clearCandidates()
		selection.clear()
		links = TemplateLinks.EMPTY
		state = PreviewVisibility(preview)
		materialViewport.horizontalScroller.setNormalizedValue(0f)
		rebuildPreview(true)
	}

	private fun rebuildPreview(resetCamera: Boolean) {
		runOnRenderThread(
			Runnable {
				if (removed) return@Runnable
				releaseLoadedBlocks()
				val level = sourceLevel
				if (level == null) {
					sceneCells.clear()
					scene.setLevel(previewLevel)
					scene.setBlocks(LongList.of(), renderHook, resetCamera)
					rebuildMaterials()
					updateNavigationText()
					updateDiagnosticText()
					return@Runnable
				}
				sceneCells.clear()
				var controllerState: BlockState? = null
				val scenePos = MutableBlockPos()
				for (cell in state.preview.cells) {
					val displayed = displayState(cell)
					if (displayed.isAir != spacesOnly) continue
					val packedPos = scenePosition(cell.relativePos)
					scenePos.set(packedPos)
					val blockInfo = when {
						spacesOnly -> marker(cell)
						displayed !== cell.renderState() -> MultiblockBlockInfo(displayed)
						else -> cell.renderInfo().createBlockInfo()
					}
					previewLevel.addBlock(scenePos, blockInfo)
					cell.worldPos?.let { previewLevel.copyMachineAppearance(level, it, scenePos) }
					loadedPositions.add(packedPos)
					sceneCells.put(packedPos, cell)
					if (cell.controller()) controllerState = cell.renderState()
				}
				// Scene installs a core filter: attach it only after every block initializer has run.
				scene.setLevel(previewLevel)
				if (controllerState != null && controllerState !== cameraControllerState) {
					cameraControllerState = controllerState
					orientCamera(controllerState)
				}
				rebuildRenderedCore(resetCamera)
				rebuildMaterials()
				updateNavigationText()
				updateDiagnosticText()
			},
		)
	}

	private fun orientCamera(controllerState: BlockState) {
		val block = controllerState.block as? MetaMachineBlock ?: return
		val definition: MachineDefinition = block.definition
		val rotation = definition.rotationState
		val front =
			if (rotation == RotationState.NONE) Direction.NORTH else controllerState.getValue<Direction>(rotation.property)
		val upwards =
			if (controllerState.hasProperty<Direction>(GTBlockStateProperties.UPWARDS_FACING)) {
				controllerState.getValue<Direction>(
					GTBlockStateProperties.UPWARDS_FACING,
				)
			} else {
				Direction.NORTH
			}
		val up = RelativeDirection.UP.getRelative(front, upwards, false)
		val right = RelativeDirection.RIGHT.getRelative(front, upwards, false)
		// Look at the controller's front, right and top in the same coordinate frame as the resolved structure.
		val eye = Vector3f(front.getStepX().toFloat(), front.getStepY().toFloat(), front.getStepZ().toFloat()).mul(2f)
			.add(right.getStepX().toFloat(), right.getStepY().toFloat(), right.getStepZ().toFloat())
			.add(up.getStepX().toFloat(), up.getStepY().toFloat(), up.getStepZ().toFloat())
		scene.setCameraYawAndPitch(
			Math.toDegrees(atan2(eye.z.toDouble(), eye.x.toDouble())).toFloat(),
			Math.toDegrees(atan2(eye.y.toDouble(), hypot(eye.x.toDouble(), eye.z.toDouble()))).toFloat(),
		)
	}

	/** Show the obstruction itself when replacement must clear a required air cell. */
	private fun displayState(cell: ResolvedStructure.Cell): BlockState {
		val target = cell.renderState()
		if (!showAvailability || !target.isAir) return target
		val part = cell.representative()
		return if (part.action == CellAction.CLEAR_FOR_AIR || part.action == CellAction.SKIP) part.installed ?: target else target
	}

	private fun rebuildRenderedCore(resetCamera: Boolean) {
		val visible: ObjectList<ResolvedStructure.Cell> = state.visibleCells()
		outlines.clear()
		val rendered = LongArrayList(visible.size)
		for (cell in visible) {
			val pos = scenePosition(cell.relativePos)
			if (!sceneCells.containsKey(pos)) continue
			rendered.add(pos)
			outlines.add(pos, cell, showAvailability)
		}
		renderedPositions = rendered
		selection.retainVisible(rendered)
		updateSelection()
		scene.setBlocks(rendered, renderHook, resetCamera)
		if (resetCamera) fitCamera()
		renderedViewRevision = state.viewRevision
	}

	private fun fitCamera() {
		if (!renderedPositions.isEmpty()) {
			val center = scene.getCenter()
			var radiusSquared = 0.0
			for (i in renderedPositions.indices) {
				val pos = renderedPositions.getLong(i)
				val x = abs(BlockPos.getX(pos) + 0.5 - center.x) + 0.5
				val y = abs(BlockPos.getY(pos) + 0.5 - center.y) + 0.5
				val z = abs(BlockPos.getZ(pos) + 0.5 - center.z) + 0.5
				radiusSquared = max(radiusSquared, x * x + y * y + z * z)
			}
			val halfFov =
				atan(tan(Math.toRadians((scene.getRenderer()!!.getFov() / 2).toDouble())) * min(1f, sceneAspect))
			scene.setZoom((sqrt(radiusSquared) / sin(halfFov) * 1.1).toFloat())
		}
	}

	private fun getHoveredItem(viewport: UIElement): ItemStack {
		val ui = getModularUI() ?: return ItemStack.EMPTY
		val hit = ui.ui.rootElement.hitTest(ui.getLastMouseX().toDouble(), ui.getLastMouseY().toDouble())
		val hovered = if (hit == null) null else hit.getA()
		return if (hovered is GTItemSlotElement && viewport.isAncestorOf(hovered)) hovered.getValue() else ItemStack.EMPTY
	}

	fun clearCandidates() {
		updateJEIPredicate?.accept(ItemStack.EMPTY)
		predicateViewport.clearAllChildren()
		predicateItems.clear()
		predicateViewport.setDisplay(false)
	}

	fun addCandidates(items: ObjectList<ItemStack>, tooltips: ObjectList<Component>) {
		if (items.isEmpty()) return
		val slot = GTItemSlotElement()
		slot.layout(
			Consumer { layout: LayoutStyle ->
				layout.positionType(TaffyPosition.ABSOLUTE).width(18f).height(18f)
			},
		)
		slot.setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT)
		slot.setOnAddedTooltips(
			BiConsumer { element: GTItemSlotElement?, tips: MutableList<Component> ->
				tips.addAll(
					tooltips,
				)
			},
		)
		slot.setItem(items.first(), false)
		predicateItems.put(slot, items)
		predicateViewport.addChild(slot)
		layoutCandidates(getSizeHeight().toInt())
		predicateViewport.setDisplay(true)
	}

	private fun layoutCandidates(previewHeight: Int) {
		val rows = max(1, (previewHeight - MATERIAL_BAR_HEIGHT - TOOLBAR_HEIGHT - 8) / 18)
		var index = 0
		for (slot in predicateItems.keys) {
			slot.layout.left((index / rows * 18).toFloat()).top((index % rows * 18).toFloat())
			index++
		}
		predicateViewport.layout.left(4f).top((TOOLBAR_HEIGHT + 4).toFloat())
			.width((Math.ceilDiv(index, rows) * 18).toFloat()).height((min(index, rows) * 18).toFloat())
	}

	private fun rebuildMaterials() {
		updateJEIMaterial?.accept(ItemStack.EMPTY)
		materialViewport.clearAllScrollViewChildren()
		materialSlots.clear()
		materialCandidates = state.preview.materials.stream()
			.map<ObjectList<ItemStack>> { material: ResolvedStructure.Material ->
				material.candidates().stream()
					.map<ItemStack> { candidate: ItemStack ->
						candidate
							.copyWithCount(min(material.required, Int.MAX_VALUE.toLong()).toInt())
					}
					.collect(ObjectImmutableList.toList<ItemStack>())
			}
			.collect(ObjectImmutableList.toList<ObjectList<ItemStack>>())
		for (index in materialCandidates.indices) {
			val slot = getSlot(index)
			materialViewport.addScrollViewChild(slot)
			materialSlots.add(slot)
		}
		updateMaterialIcons(System.currentTimeMillis() / 1000)
	}

	private fun getSlot(slotIndex: Int): GTItemSlotElement {
		val slot = UITemplate.setBounds<GTItemSlotElement>(GTItemSlotElement(), slotIndex * 18, 0, 18, 18)
		slot.setIngredientIO(GTXEIHelper.input())
		slot.setBackgroundTexture(GuiTextures.SLOT)
		slot.setOnAddedTooltips(
			BiConsumer { element: GTItemSlotElement?, tooltips: MutableList<Component> ->
				addMaterialTooltips(
					state.preview.materials.get(slotIndex),
					tooltips,
				)
			},
		)
		slot.xeiRecipeIngredient()
		return slot
	}

	private fun startMaterialDrag(event: UIEvent) {
		if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT && materialScrollRange() > 0) {
			materialViewport.viewPort.startDrag(materialViewport, null)
		}
	}

	private fun dragMaterials(event: UIEvent) {
		if (event.dragHandler.getDraggingObject<Any>() !== materialViewport) return
		val range = materialScrollRange()
		if (range > 0) {
			val scrollbar = materialViewport.horizontalScroller
			val delta = materialViewport.viewPort.getLocalMouseNormal(event.deltaX, event.deltaY).x
			scrollbar.setNormalizedValue(scrollbar.getNormalizedValue() - delta / range)
		}
		event.hasHandler = true
	}

	private fun materialScrollRange(): Float = materialViewport.getContainerWidth() - materialViewport.viewPort.getContentWidth()

	private fun updateMaterialIcons(cycle: Long) {
		for (i in materialSlots.indices) {
			val values: ObjectList<ItemStack> = materialCandidates.get(i)
			materialSlots.get(i).setItem(
				if (values.isEmpty()) ItemStack.EMPTY else values.get((cycle % values.size).toInt()),
				false,
			)
		}
	}

	private fun addMaterialTooltips(material: ResolvedStructure.Material, tooltips: MutableList<Component>) {
		tooltips.add(Component.translatable("gtpm.multiblock.preview.material.required", material.required))
		for (structure in material.structures) {
			tooltips.add(
				Component.translatable(
					"gtpm.multiblock.preview.material.structure",
					structureName(structure.structureName),
					structure.required,
				),
			)
		}
		if (showAvailability && state.preview.availabilityKnown) {
			val amount = if (material.unlimited) "∞" else material.available.toString()
			tooltips.add(Component.translatable("gtpm.multiblock.preview.material.available", amount))
			if (material.missing > 0) {
				tooltips.add(Component.translatable("gtpm.multiblock.preview.material.missing", material.missing))
			}
		}
	}

	/** Open the same floating command surface from an explicit toolbar shortcut. */
	fun openActions(anchor: UIElement, title: Component, actions: Consumer<PreviewMenu>) {
		menu.open(anchor, 0f, anchor.getContentHeight(), title, actions)
	}

	fun setSelectionColor(color: Int) {
		outlines.selectionColor = color
	}

	fun setActions(actions: Consumer<PreviewMenu>) {
		this.actions = actions
	}

	fun primaryCell(): ResolvedStructure.Cell? = if (selection.positions().isEmpty()) null else sceneCells.get(selection.primary())

	/** Snapshot only on command, preserving the most recently picked block as the edit source. */
	fun selectedCells(): ObjectList<ResolvedStructure.Cell> {
		val first = primaryCell()
		if (first == null) return ObjectList.of<ResolvedStructure.Cell>()
		val cells = ObjectArrayList<ResolvedStructure.Cell>(selection.positions().size)
		cells.add(first)
		val positions = selection.positions().iterator()
		while (positions.hasNext()) {
			val pos = positions.nextLong()
			if (pos != selection.primary()) cells.add(sceneCells.get(pos))
		}
		return cells
	}

	/** Query a void action without copying a potentially volume-sized list of selected cells. */
	fun hasSelectedVoid(unrestricted: Boolean): Boolean {
		if (!spacesOnly) return false
		val positions = selection.positions().iterator()
		while (positions.hasNext()) {
			if (unrestricted(sceneCells.get(positions.nextLong())) == unrestricted) return true
		}
		return false
	}

	fun clearSelection() {
		selection.clear()
		selectionChanged()
	}

	private fun addCellTooltips(event: UIEvent) {
		val hovered = scene.getLastHoverPosFace()
		if (hovered == null || menu.getParent() != null) return
		val cell = sceneCells.get(hovered.pos().asLong())
		if (cell == null) return
		val tooltips = ObjectArrayList<Component>()
		val detail = Screen.hasShiftDown()
		val demolition = cell.demolitionTarget()
		var name = if (spacesOnly) labelFor(cell) else displayState(cell).block.name
		if (!detail && state.preview.availabilityKnown && !cell.conflict && !demolition) {
			name =
				name.copy().append(" · ").append(actionName(cell.representative()))
		}
		tooltips.add(name)
		val pos = cell.relativePos
		tooltips.add(
			Component.translatable("gtpm.multiblock.preview.cell.position", pos.x, pos.y, pos.z)
				.withStyle(ChatFormatting.GRAY),
		)
		if (cell.conflict) {
			tooltips.add(
				Component.translatable("gtpm.multiblock.preview.cell.conflict").withStyle(ChatFormatting.RED),
			)
		}
		if (demolition) {
			tooltips.add(
				Component.translatable("gtpm.multiblock.preview.cell.demolition").withStyle(ChatFormatting.RED),
			)
		}
		if (detail) {
			for (contribution in cell.contributions) {
				tooltips.add(
					Component.translatable(
						"gtpm.multiblock.preview.cell.contribution",
						structureName(contribution.structureName),
						contribution.targetState.block.name,
						actionName(contribution),
					),
				)
				val key = contribution.cellKey
				tooltips.add(
					Component.translatable(
						"gtpm.multiblock.preview.cell.address",
						key.unitIndex + 1,
						key.repetition + 1,
						key.innerSlice + 1,
						key.row + 1,
						key.column + 1,
					)
						.withStyle(ChatFormatting.GRAY),
				)
				val direction = contribution.requiredDirection
				if (direction != null) {
					tooltips.add(
						Component.translatable(
							"gtpm.multiblock.preview.cell.direction",
							Component.translatable("gtpm.multiblock.preview.direction." + direction.serializedName),
						),
					)
				}
				if (contribution.hatchReplaceable) tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.hatch_replaceable"))
			}
			tooltips.add(text("help"))
		} else {
			tooltips.add(Component.translatable("gtpm.multiblock.preview.cell.hint").withStyle(ChatFormatting.GRAY))
		}
		event.hoverTooltips = HoverTooltips(tooltips, null, null, ItemStack.EMPTY)
	}

	fun setOnSelectionChanged(changed: Runnable) {
		onSelectionChanged = changed
	}

	/** An uncommitted predicate must keep its target. Orbit and zoom remain available. */
	fun setSelectionLocked(locked: Boolean) {
		if (scene.isSelectionLocked() == locked) return
		scene.setSelectionLocked(locked)
		for (control in getChildren()) {
			if (control is GTButtonElement && control !== hatchButton) control.setActive(!locked)
		}
	}

	private fun selectionChanged() {
		clearCandidates()
		updateSelection()
		onSelectionChanged?.run()
	}

	private fun updateSelection() {
		outlines.select(selection.positions())
		val linked = links.related(selection.positions())
		for (i in linked.indices) {
			val pos = linked.getLong(i)
			val cell = sceneCells.get(pos)
			if (cell != null && (state.isAllLayers || cell.relativePos.y == state.visibleLayer)) {
				outlines.link(
					pos,
				)
			}
		}
		// Hidden layers are affected too. Keep their count visible while the user inspects a slice.
		linkedCount.setDisplay(!linked.isEmpty())
		if (!linked.isEmpty()) {
			linkedCount.setValue(
				Component.translatable(
					"gtpm.multiblock.preview.linked",
					linked.size,
				),
			)
		}
		updateSelectionCount()
	}

	private fun updateSelectionCount() {
		val size = selection.positions().size
		selectedCount.setDisplay(size > 0)
		if (size > 0) selectedCount.setValue(Component.translatable("gtpm.multiblock.preview.selected", size))
	}

	private fun openMenu(point: Vector2f) {
		val title = if (selection.positions()
				.isEmpty()
		) {
			text("actions")
		} else {
			Component.translatable("gtpm.multiblock.preview.selected", selection.positions().size)
		}
		menu.open(
			scene,
			point.x,
			point.y,
			title,
			Consumer { list: PreviewMenu ->
				actions?.accept(list)
				if (scene.isSelectionLocked()) return@Consumer
				val cell = primaryCell()
				if (cell != null) {
					list.item(if (spacesOnly) textFor("same") else text("same"), Runnable { selectSame(cell) })
					if (state.isAllLayers) {
						list.item(
							text("only_layer"),
							Runnable {
								state.showLayer(cell.relativePos.y)
								rebuildRenderedCore(false)
								selectionChanged()
								updateNavigationText()
							},
						)
					}
				}
				if (!state.isAllLayers) {
					list.item(
						Component.translatable("gtpm.multiblock.preview.button.layer_all"),
						Runnable { moveLayer(0) },
					)
				}
				list.more(text("select"), Consumer { list: PreviewMenu -> this.selectionActions(list) })
			},
		)
	}

	private fun selectionActions(list: PreviewMenu) {
		list.item(
			text("all"),
			Runnable {
				selection.select(renderedPositions, PreviewSelection.Mode.REPLACE)
				selectionChanged()
			},
		)
		list.item(
			text("invert"),
			Runnable {
				selection.select(renderedPositions, PreviewSelection.Mode.TOGGLE)
				selectionChanged()
			},
		)
		list.item(
			text("clear"),
			Runnable {
				selection.clear()
				selectionChanged()
			},
		)
		val cell = primaryCell()
		if (cell != null && state.preview.structures.size > 1) {
			list.item(
				text("focus"),
				Runnable {
					state.focus(cell.representative().structureName)
					rebuildRenderedCore(false)
					updateNavigationText()
				},
			)
		}
	}

	private fun selectSame(cell: ResolvedStructure.Cell) {
		val block = displayState(cell).block
		val matches = LongArrayList()
		for (i in renderedPositions.indices) {
			val pos = renderedPositions.getLong(i)
			val candidate = sceneCells.get(pos)
			val same = if (spacesOnly) unrestricted(candidate) == unrestricted(cell) else displayState(candidate).block === block
			if (same) matches.add(pos)
		}
		val anchor = selection.primary()
		selection.select(matches, PreviewSelection.Mode.REPLACE)
		selection.focus(anchor)
		selectionChanged()
	}

	private fun moveLayer(delta: Int) {
		if (delta == 0) {
			state.showAllLayers()
		} else {
			state.stepLayer(delta)
		}
		rebuildRenderedCore(false)
		selectionChanged()
		updateNavigationText()
	}

	fun copyNavigationFrom(other: ClientMultiblockPreviewElement) {
		selection.copyFrom(other.selection)
		state.copyNavigationFrom(other.state)
		if (removed) return
		rebuildRenderedCore(false)
		updateNavigationText()
	}

	private fun updateNavigationText() {
		focusButton.setDisplay(state.preview.structures.size > 1)
		val focus = state.focusedStructure
		focusButton.setText(
			if (focus == null) {
				Component.translatable("gtpm.multiblock.preview.button.structure_all")
			} else {
				Component.translatable(
					"gtpm.multiblock.preview.button.structure",
				)
			},
		)
		focusButton.style.tooltips(
			if (focus == null) Component.translatable("gtpm.multiblock.preview.tooltip.focus") else structureName(focus),
		)
		layerButton.setText(
			if (state.isAllLayers) {
				Component.translatable("gtpm.multiblock.preview.button.layer_all")
			} else {
				Component.translatable(
					"gtpm.multiblock.preview.button.layer",
					state.visibleLayer,
				)
			},
		)
		if (showAvailability) {
			val tip = Component.translatable("gtpm.multiblock.preview.tooltip.layer")
			if (state.isAllLayers) {
				layerButton.style.tooltips(tip)
			} else {
				val counts = ActionCounts()
				for (index in renderedPositions.indices) counts.add(sceneCells.get(renderedPositions.getLong(index)).representative())
				val summary = counts.summary()
				layerButton.style.tooltips(summary, tip)
			}
		}
		selected(hatchButton, state.isHighlightHatches)
	}

	private fun updateDiagnosticText() {
		diagnosticLabel.setText(
			if (state.preview.materials.stream()
					.anyMatch { material: ResolvedStructure.Material -> material.missing > 0 }
			) {
				Component.translatable("gtpm.multiblock.preview.diagnostic.missing_material")
			} else {
				Component.empty()
			},
		)
	}

	private fun releaseLoadedBlocks() {
		// Hidden cells still own block entities that must be initialized and released with the whole preview.
		previewLevel.setBlockFilter(null)
		val pos = MutableBlockPos()
		for (i in loadedPositions.indices) {
			pos.set(loadedPositions.getLong(i))
			val blockEntity = previewLevel.getBlockEntity(pos)
			if (blockEntity != null && !blockEntity.isRemoved()) blockEntity.setRemoved()
			previewLevel.removeBlock(pos, false)
		}
		loadedPositions.clear()
		outlines.clear()
	}

	override fun screenTick() {
		super.screenTick()
		val cycle = System.currentTimeMillis() / 1000
		if (iconCycle != cycle) {
			iconCycle = cycle
			updateMaterialIcons(cycle)
			for (entry in predicateItems.object2ObjectEntrySet()) {
				val items: ObjectList<ItemStack> = entry.value
				entry.key.setItem(items.get((cycle % items.size).toInt()), false)
			}
		}
		val currentLevel: Level? = Minecraft.getInstance().level
		if (currentLevel !== sourceLevel) {
			rebuildForLevel(currentLevel)
		} else if (renderedViewRevision != state.viewRevision) {
			rebuildRenderedCore(false)
			updateNavigationText()
		}
	}

	override fun drawBackgroundAdditional(context: GUIContext) {
		if (fullscreen && GTPM.MODS.FTB_LIBRARY.isLoaded()) FTBSupport.setSidebarVisible(false)
		val volume = scene.activeVolume()
		if (volume !== dragSize) {
			dragSize = volume
			if (volume == null) {
				updateSelectionCount()
			} else {
				selectedCount.setDisplay(true)
				selectedCount
					.setValue(
						Component.literal(
							volume.width().toString() + " × " + volume.height() + " × " + volume.depth(),
						),
					)
			}
		}
		updateJEIMaterial?.accept(getHoveredItem(materialViewport))
		updateJEIPredicate?.accept(getHoveredItem(predicateViewport))
		super.drawBackgroundAdditional(context)
	}

	private fun rebuildForLevel(currentLevel: Level?) {
		runOnRenderThread(
			Runnable {
				if (removed || sourceLevel === currentLevel) return@Runnable
				releaseLoadedBlocks()
				sceneCells.clear()
				sourceLevel = currentLevel
				previewLevel = if (currentLevel == null) MultiblockPreviewLevel() else MultiblockPreviewLevel(currentLevel)
				if (currentLevel == null) {
					scene.setLevel(previewLevel)
					scene.setBlocks(LongList.of(), renderHook, true)
				} else {
					rebuildPreview(true)
				}
			},
		)
	}

	override fun onRemoved() {
		if (fullscreen && GTPM.MODS.FTB_LIBRARY.isLoaded()) FTBSupport.setSidebarVisible(true)
		menu.close()
		removed = true
		releaseLoadedBlocks()
		sourceLevel = null
		previewLevel = MultiblockPreviewLevel()
		sceneCells.clear()
		super.onRemoved()
	}

	private object FTBSupport {
		fun setSidebarVisible(visible: Boolean) {
			val screen = Minecraft.getInstance().screen
			if (screen == null) return
			for (child in screen.children()) {
				if (child is SidebarGroupGuiButton) {
					child.visible = visible
					child.active = visible
				}
			}
		}
	}

	private inner class PreviewCellRenderHook : ISceneBlockRenderHook {
		override fun applyVertexConsumerWrapper(world: Level, pos: BlockPos, state: BlockState, wrapper: WorldSceneRenderer.VertexConsumerWrapper, layer: RenderType, partialTicks: Float) {
			val cell = sceneCells.get(pos.asLong())
			var red: Float
			var green: Float
			var blue: Float
			if (cell.conflict) {
				red = 1.0f
				green = 0.18f
				blue = 0.92f
			} else {
				blue = 1.0f
				green = blue
				red = green
			}
			if (!this@ClientMultiblockPreviewElement.state.isFocused(cell)) {
				red *= 0.3f
				green *= 0.3f
				blue *= 0.3f
			}
			wrapper.setColorMultiplier(red, green, blue, 1f)
		}
	}

	companion object {
		private const val TOOLBAR_HEIGHT = 22
		private const val MATERIAL_BAR_HEIGHT = 24

		private fun actionName(contribution: Contribution): Component = Component.translatable(
			"gtpm.multiblock.preview.cell.action." +
				contribution.action.name.lowercase(),
		)

		private fun structureName(name: String): Component = Component.translatable(if (name == MultiblockControllerMachine.DEFAULT_STRUCTURE) "gtpm.multiblock.configuration.main" else name)

		private fun navigationButton(x: Int, width: Int, key: String, click: Runnable): GTButtonElement {
			val button = action(x, 4, width, Component.empty(), click)
			button.style.tooltips(Component.translatable("gtpm.multiblock.preview.tooltip." + key))
			return button
		}

		private fun runOnRenderThread(action: Runnable) {
			if (RenderSystem.isOnRenderThread()) {
				action.run()
			} else {
				RenderSystem.recordRenderCall(RenderCall { action.run() })
			}
		}
	}
}
