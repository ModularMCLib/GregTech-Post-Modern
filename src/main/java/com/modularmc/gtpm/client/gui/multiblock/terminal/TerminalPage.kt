package com.modularmc.gtpm.client.gui.multiblock.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate.setBounds
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.registry.GTRegistries
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.GAP
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.ROW
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.STEP
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.danger
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.displayName
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.icon
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.ink
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.parameterButton
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.primary
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.client.renderer.MultiblockInWorldRenderer
import com.modularmc.gtpm.client.util.TextSearch
import com.modularmc.gtpm.common.item.behavior.TerminalBehavior
import com.modularmc.gtpm.config.GTPMConfigHolder

import com.modularmc.mmclutils.api.collection.map.enums.Enum2IntMap
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen
import com.lowdragmc.lowdraglib2.gui.ui.Style
import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.math.Size
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap

internal class TerminalPage private constructor(private val state: TerminalBehavior, private val definition: MultiblockMachineDefinition) : UIElement() {
	private val empty = ResolvedStructure(definition.id, "pending", false, ObjectList.of(), ObjectList.of(), ObjectList.of())
	private val view = ClientMultiblockPreviewElement(184, 172, PreviewVisibility(empty), true)
	private val options = MultiblockOptions()
	private val reviewUpdates = ObjectArrayList<() -> Unit>()
	private val title = label(24, 7, 120, definition.block.name)
	private val machine = GTImageElement(GAP, GAP, ROW, ROW, ItemStackTexture(definition.block.asItem().defaultInstance))

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.more", source = "More options", translations = [Translation(MinecraftLocale.ZH_CN, "更多设置")])
	private val panel = action(0, 0, 44, text("parameters")) { togglePanel() }
	private val expand = action(0, 0, 40, text("fullscreen")) { expand() }

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.stock", source = "Materials", translations = [Translation(MinecraftLocale.ZH_CN, "用料")])
	private val stock = action(0, 0, 44, terminal("stock")) { toggleStock() }

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("build_now", "Build now", [Translation(MinecraftLocale.ZH_CN, "开始搭建")]),
			Variant("build_hint", "Fill empty positions and leave installed blocks in place.", [Translation(MinecraftLocale.ZH_CN, "仅补齐空位。已占用的位置会跳过。")]),
		],
	)
	private val fill = action(0, 0, 40, text("mode.build")) { mode(dismantle = false, overwrite = false) }

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("replace_now", "Replace", [Translation(MinecraftLocale.ZH_CN, "替换搭建")]),
			Variant("replace_hint", "Fill gaps and replace mismatches. Keep matching blocks and hatches.", [Translation(MinecraftLocale.ZH_CN, "补齐缺格，只替换不符合要求的方块。保留匹配的方块和舱室。")]),
		],
	)
	private val replace = action(0, 0, 40, text("replace")) { mode(dismantle = false, overwrite = true) }

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("dismantle", "Dismantle", [Translation(MinecraftLocale.ZH_CN, "执行拆除")]),
			Variant("demolish_hint", "Only remove matching blocks. Skip the controller, air and wildcard positions.", [Translation(MinecraftLocale.ZH_CN, "只拆除符合原结构规则的方块。跳过主机及标为“空气”或“任意”的位置。")]),
		],
	)
	private val remove = action(0, 0, 40, text("mode.demolish")) { mode(dismantle = true, overwrite = false) }

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.projection", source = "Project", translations = [Translation(MinecraftLocale.ZH_CN, "投影")])
	private val project = action(0, 0, 40, terminal("projection")) { project() }

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.whole", source = "Entire structure", translations = [Translation(MinecraftLocale.ZH_CN, "整个结构")])
	private val whole = action(0, 0, 52, terminal("whole")) { placeWhole() }
	private val run = action(0, 0, 64, Component.empty()) { execute() }

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.result", source = "%s · P:%s R:%s", translations = [Translation(MinecraftLocale.ZH_CN, "%s · 放置:%s 拆除:%s")])
	private val feedback = label(0, 0, 100, Component.empty()).setFontSize(8f)
	private val pending = Enum2IntMap(PatternAxis::class.java)
	private val pendingMeasurements = Object2ObjectOpenHashMap<String, String>()

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.scope", source = "Selection (%s)", translations = [Translation(MinecraftLocale.ZH_CN, "仅选区 %s 格")])
	private val order = definition.structureOrder
	private val demolish get() = state.mode == StructureOperation.DEMOLISH
	private val duration get() = GTPMConfigHolder.INSTANCE.client.inWorldPreviewDuration * 20
	private var index = 0
	private val name get() = order[index]
	private var expanded = false
	private var panelOpen = false
	private var showStock = false

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("confirm", "Confirm", [Translation(MinecraftLocale.ZH_CN, "确认拆除")]),
			Variant("confirm_hint", "Click again within three seconds to dismantle the selected structures.", [Translation(MinecraftLocale.ZH_CN, "请在三秒内再次点击，确认拆除所选结构。")]),
		],
	)
	private var confirm = 0
	private var editTicks = 0

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.review", source = "Review changes", translations = [Translation(MinecraftLocale.ZH_CN, "核对差异")])
	private var review: TerminalReview? = null
	private var frame = MultiblockLayout.COMPACT
	private val ready get() = review != null && review?.plan?.fingerprint == state.preview?.fingerprint && editTicks == 0 && state.acceptedRevision == state.settingsRevision

	init {
		style.backgroundTexture(GuiTextures.BACKGROUND)
		setOverflowVisible(true)
		title.style.tooltips(definition.block.name, Component.literal("${state.dimension} @ ${state.position.toShortString()}"))
		project.setDisplay(definition.isRenderWorldPreview)
		project.style.tooltips(text("world_preview"))
		view.setActions(::actions)
		addChildren(machine, title, stock, panel, expand, view, options, fill, replace, remove, feedback, project, whole, run)
	}

	private fun resize(screen: Size): Size {
		val width = if (expanded) screen.width else minOf(548, screen.width - 8)
		val height = if (expanded) screen.height else minOf(326, screen.height - 8)
		val side = (width * 35 / 100).coerceIn(120, minOf(190, width - 188).coerceAtLeast(120))
		frame = MultiblockLayout(width, height, false, side)
		arrange()
		return Size.of(width, height)
	}

	private fun arrange() {
		val right = frame.right()
		val bottom = frame.height - STEP
		val split = if (panelOpen) frame.sideX() else right
		val start = if (panelOpen) split else right - 156
		setBounds(title, 24, 7, right - 164, 10)
		setBounds(stock, right - 136, GAP, 44, ROW)
		setBounds(panel, right - 88, GAP, 44, ROW)
		setBounds(expand, right - 40, GAP, 40, ROW)
		parameterButton(panel, panelOpen)
		selected(stock, showStock && panelOpen)
		val modeWidth = (right - start - 2 * GAP) / 3
		val y = if (panelOpen) frame.top() else bottom
		setBounds(fill, start, y, modeWidth, ROW)
		setBounds(replace, start + modeWidth + GAP, y, modeWidth, ROW)
		setBounds(remove, start + 2 * (modeWidth + GAP), y, right - start - 2 * (modeWidth + GAP), ROW)
		options.setDisplay(panelOpen)
		val footerEnd = if (panelOpen) right else start - GAP
		val runWidth = if (definition.isRenderWorldPreview) minOf(92, footerEnd - (if (panelOpen) split else GAP) - 46) else 84
		setBounds(run, footerEnd - runWidth, bottom, runWidth, ROW)
		setBounds(project, footerEnd - runWidth - 46, bottom, 42, ROW)
		setBounds(whole, footerEnd - runWidth - 46 - 58, bottom, 54, ROW)
		val statusX = if (panelOpen) split else GAP
		setBounds(feedback, statusX, bottom - STEP + 3, right - statusX, 10)
		frame.placePreview(view, panelOpen, if (panelOpen) 0 else 2 * STEP)
		view.setFullscreen(expanded)
		rebuild()
	}

	private fun togglePanel() {
		panelOpen = !panelOpen
		showStock = false
		arrange()
	}

	private fun toggleStock() {
		showStock = !showStock
		panelOpen = true
		arrange()
	}

	private fun expand() {
		val ui = modularUI ?: return
		expanded = !expanded
		val caption = text(if (expanded) "compact" else "fullscreen")
		expand.setText(caption)
		expand.style.tooltips(caption)
		ui.init(ui.screenWidth, ui.screenHeight)
		(ui.screen as ModularUIContainerScreen).init()
	}

	private fun mode(dismantle: Boolean, overwrite: Boolean) {
		if (!worldBound && (dismantle || overwrite)) return
		state.mode = if (dismantle) StructureOperation.DEMOLISH else StructureOperation.BUILD
		state.replaceMode = overwrite
		state.retained.clear()
		showStock = false
		changed()
	}

	private fun project() {
		if (!ready) return
		MultiblockInWorldRenderer.togglePreview(state.position, checkNotNull(review).plan, name, duration)
		updateProjection()
	}

	private fun placeWhole() {
		if (!ready || demolish || state.replaceMode || state.area.isNotEmpty()) return
		val client = Minecraft.getInstance()
		val controller = client.player?.let(state::boundController)
		state.rpcToServer("preparePlacement", state.settingsRevision)
		MultiblockInWorldRenderer.beginPlacement(
			checkNotNull(review).plan,
			controller?.frontFacing ?: state.placementFront,
			controller?.upwardsFacing ?: state.placementUp,
		)
		client.screen?.onClose()
		client.player?.closeContainer()
		client.setScreen(null)
	}

	private var showingProjection = false

	private fun updateProjection() {
		val visible = MultiblockInWorldRenderer.isPreviewVisible(state.position, name)
		if (visible == showingProjection) return
		showingProjection = visible
		selected(project, visible)
		project.setText(if (visible) text("visible") else terminal("projection"))
		project.style.tooltips(text("world_preview"))
	}

	private fun actions(menu: PreviewMenu) {
		if (!ready) return
		val cells = view.selectedCells()
		if (cells.isNotEmpty()) {
			if (!demolish) HatchMenu(definition, state, ::changed).add(menu, cells)
			menu.item(terminal("scope", cells.size)) {
				state.area.clear()
				for (cell in cells) state.area.add(cell.relativePos)
				changed()
			}
		}
		if (state.area.isNotEmpty()) {
			menu.item(terminal("whole")) {
				state.area.clear()
				changed()
			}
		}
		if (!demolish && state.area.isEmpty()) {
			menu.item(terminal("preset"), ::savePlan)
			if (state.canReusePlan) menu.item(terminal("reuse")) { state.rpcToServer("applySavedPlan", state.settingsRevision) }
		}
		menu.item(terminal("stock"), ::toggleStock)
		if (definition.isRenderWorldPreview) menu.item(terminal("projection"), ::project)
		menu.more(terminal("more")) {
			it.item(text(if (panelOpen) "collapse" else "parameters"), ::togglePanel)
			if (definition.isAllowFlip) it.toggle(text("flip_name"), state.flipMode, ::flip)
			if (!demolish) it.toggle(text("casings"), state.noHatchMode, ::casings)
		}
	}

	private fun flip() {
		state.flipMode = !state.flipMode
		state.area.clear()
		changed()
	}

	private fun casings() {
		state.noHatchMode = !state.noHatchMode
		if (state.noHatchMode) state.hatches.clear()
		changed()
	}

	private fun updateDimensions() {
		val structure = state.structures.getValue(name)
		val [depth, height, width] = definition.getPattern(name).getDimensions(structure.repetitions.toIntArray(), structure.choices)
		title.setValue(definition.block.name.copy().append("   $width × $height × $depth"))
	}

	private fun rebuild() {
		reviewUpdates.clear()
		replace.setActive(worldBound)
		remove.setActive(worldBound)
		val structure = state.structures.getValue(name)
		val pattern = definition.getPattern(name)
		updateDimensions()
		view.setSelectionColor(
			when {
				demolish -> 0xff564b
				state.replaceMode -> 0xffa047
				else -> 0x54f79d
			},
		)
		selected(fill, !demolish && !state.replaceMode)
		selected(replace, state.replaceMode)
		selected(remove, demolish)
		selected(stock, showStock && panelOpen)
		val panelHeight = frame.contentHeight() - 3 * STEP
		options.begin(frame.sidebar)
		if (showStock) {
			review?.stock(options)
		} else {
			if (state.area.isNotEmpty()) {
				options.row(terminal("scope", state.area.size)) {
					state.area.clear()
					changed()
				}.style.tooltips(terminal("whole"))
			}
			if (order.size > 1) {
				options.step(displayName(name), { switch(-1) }, { switch(1) }, canGoBack = true, canGoForward = true)
				val required = !demolish && state.included.any { name in definition.getRequiredStructures(it) }
				val locked = name in state.included && (state.included.size == 1 || required)
				if (locked) {
					options.caption(text("required"))
				} else {
					options.toggle(text("selected"), name in state.included) {
						if (!state.selectedStructures.remove(name)) state.selectedStructures.add(name)
						changed()
					}
				}
			}
			if (!demolish) {
				if (state.hatches.isNotEmpty()) {
					options.row(terminal("hatch_reset", state.hatches.size)) {
						state.hatches.clear()
						changed()
					}
				}
				for ([key, values] in state.gradeOptions.getValue(name)) {
					val chosen = structure.tierChoices.getValue(key)
					val category = Component.translatableWithFallback("gtpm.multiblock.category.$key", key)
					val block = BuiltInRegistries.BLOCK.get(chosen)
					val heading = options.caption(category)
					lateinit var button: GTButtonElement
					button = options.row(block.name) {
						view.openActions(button, heading.value) { menu -> choices(menu, key, values, chosen) }
					}
					button.layout.paddingLeft(STEP.toFloat())
					val icon = GTImageElement(1, 1, ROW - 2, ROW - 2, ItemStackTexture(block.asItem().defaultInstance))
					icon.setAllowHitTest(false)
					button.addChild(icon)
					fun updateCount() {
						val count = review?.count(block) ?: 0
						heading.setValue(if (count > 0) category.copy().append(" × $count") else category)
						button.style.tooltips(heading.value, block.name)
					}
					updateCount()
					reviewUpdates.add(::updateCount)
				}
			}
			if (demolish || state.replaceMode) review?.showGroups(options, state, ::changed)
			options.parameters(
				pattern,
				structure.repetitions.toIntArray(),
				if (pendingMeasurements.isEmpty()) structure.choices else Object2ObjectOpenHashMap(structure.choices).apply { putAll(pendingMeasurements) },
				pending,
				{ (val axis), value -> pending[axis] = value },
				{ key, value -> pendingMeasurements[key] = value },
				{ key, value ->
					state.choices[key] = value
					layoutChanged()
				},
				{
					confirm = 0
					editTicks = 5
					updateAction()
				},
			)
			if (definition.isAllowFlip) options.toggle(text("flip_name"), state.flipMode, ::flip)
			if (GTPM.MODS.AE2.isLoaded) {
				options.toggle(terminal("me"), state.wireless) {
					state.wireless = !state.wireless
					changed()
				}
			}
			if (!demolish) {
				options.casings(state.noHatchMode, ::casings)
				if (state.area.isEmpty()) options.row(terminal("preset"), ::savePlan).style.tooltips(terminal("saved"))
				reviewUpdates.add(options.readOnlyTail { review?.stock(options, panelHeight) })
			}
		}
		options.finish(frame.sideX(), frame.top() + STEP, panelHeight)
		options.interactive(state.preview != null)
		updateAction()
	}

	private fun choices(menu: PreviewMenu, key: String, values: ObjectList<ResourceLocation>, current: ResourceLocation) {
		for (id in values) {
			val name = BuiltInRegistries.BLOCK.get(id).name
			val favorite = state.favorites[key] == id
			menu.choice(name, id, id == current, favorite, terminal(if (favorite) "unfavorite" else "favorite"), {
				if (favorite) state.favorites.remove(key) else state.favorites[key] = id
			}) {
				state.tierChoices[key] = id
				changed()
			}
		}
	}

	private fun switch(delta: Int) {
		index = Math.floorMod(index + delta, order.size)
		options.verticalScroller.normalizedValue = 0f
		confirm = 0
		rebuild()
	}

	private fun layoutChanged() {
		state.area.clear()
		state.hatches.clear()
		state.retained.clear()
		changed()
	}

	private fun changed() {
		confirm = 0
		state.initialize(definition)
		state.settingsRevision++
		if (options.editing()) {
			state.refreshUI = true
			updateAction()
		} else {
			rebuild()
		}
	}

	private fun savePlan() {
		if (ready) state.rpcToServer("savePlan", state.settingsRevision)
	}

	private fun execute() {
		if (!ready || !worldBound) return
		if (demolish && confirm == 0) {
			confirm = 60
		} else {
			confirm = 0
			state.rpcToServer("execute", checkNotNull(review).plan.fingerprint.toULong(16).toLong())
		}
		updateAction()
	}

	private fun updateAction() {
		val report = review
		val caption = when {
			confirm > 0 -> "confirm"
			demolish -> "dismantle"
			state.replaceMode -> "replace_now"
			else -> "build_now"
		}
		val hint = when {
			confirm > 0 -> "confirm_hint"
			demolish -> "demolish_hint"
			state.replaceMode -> "replace_hint"
			else -> "build_hint"
		}
		run.setText(terminal(caption))
		run.style.tooltips(terminal(hint))
		val enabled = ready && worldBound && report != null && report.hasWork && report.missing == 0L && state.firstProblem == null
		primary(run, demolish, enabled)
		project.setActive(ready && name in state.included)
		primary(whole, false, ready && !demolish && !state.replaceMode && state.area.isEmpty() && report?.missing == 0L)
		val message = state.status?.let { terminal("result", Component.translatable("gtpm.multiblock.autobuild.status." + it.name.lowercase()), state.placed, state.removed) }
			?: state.firstProblem?.takeIf { report?.missing == 0L }
			?: report?.summary(demolish) ?: Component.literal("…")
		feedback.setValue(message)
		feedback.setTextColor(if (state.firstProblem != null || (report != null && report.missing > 0)) danger() else ink())
		feedback.style.tooltips(message, state.firstProblem ?: terminal(hint))
	}

	private val worldBound: Boolean
		get() = state.worldBound

	override fun screenTick() {
		super.screenTick()
		if (definition.isRenderWorldPreview) updateProjection()
		if (confirm > 0 && --confirm == 0) updateAction()
		if (editTicks > 0 && !options.hasError() && --editTicks == 0) {
			state.dimensions.putAll(pending)
			pending.clear()
			state.choices.putAll(pendingMeasurements)
			pendingMeasurements.clear()
			layoutChanged()
		}
		val plan = state.preview ?: return
		if (editTicks != 0) return
		if (plan.fingerprint != review?.plan?.fingerprint) {
			confirm = 0
			review = TerminalReview(plan, state)
			view.setPreview(plan)
			MultiblockInWorldRenderer.updatePreview(state.position, plan, duration)
			state.refreshUI = true
			if (options.editing()) {
				updateDimensions()
				for (update in reviewUpdates) update()
			}
			updateAction()
		}
		if (state.refreshUI && !options.editing()) {
			state.refreshUI = false
			rebuild()
		}
	}

	companion object {
		fun create(state: TerminalBehavior, definition: MultiblockMachineDefinition): UI {
			val root = TerminalPage(state, definition)
			return UI.of(root, root::resize)
		}
	}
}

/** Selects a registered structure before the terminal is attached to a world controller. */
@TransVariants(
	keyPrefix = "gtpm.multiblock.autobuild.terminal",
	value = [
		Variant("choose_definition", "Select controller", [Translation(MinecraftLocale.ZH_CN, "选择多方块主机")]),
		Variant("choose_definition_hint", "Name or ID   @mod   #tooltip   \$tag", [Translation(MinecraftLocale.ZH_CN, "名称或 ID   @模组   #提示文本   \$标签")]),
		Variant("no_definitions", "No multiblock definitions are available.", [Translation(MinecraftLocale.ZH_CN, "没有可用的多方块结构定义。")]),
	],
)
internal class TerminalDefinitionPage private constructor(private val state: TerminalBehavior) : UIElement() {
	private val results = GTScrollerViewElement(INSET, LIST_TOP, LIST_WIDTH, LIST_HEIGHT)
	private val count = label(INSET + LIST_WIDTH - 82, INSET, 82, Component.empty()).setTextAlignHorizontal(Horizontal.RIGHT).setFontSize(8f)
	private val rows = ObjectArrayList<Pair<MultiblockMachineDefinition, GTButtonElement>>()
	private val tooltips = Reference2ObjectOpenHashMap<MultiblockMachineDefinition, String>()
	private val tags = Reference2ObjectOpenHashMap<MultiblockMachineDefinition, String>()
	private val controllers = TextSearch<MultiblockMachineDefinition>().apply {
		field { it.block.name.string }
		field { it.id.toString() }
		field("@") { it.id.namespace }
		field("$") { it.tagNames() }
		field("#") { it.tooltip() }
	}

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("search_help", "Separate terms with spaces to match all of them.", [Translation(MinecraftLocale.ZH_CN, "空格分隔多个条件，显示同时匹配的主机。")]),
			Variant("search_clear", "Clear search", [Translation(MinecraftLocale.ZH_CN, "清空搜索")]),
			Variant("search_empty", "No matching controllers.", [Translation(MinecraftLocale.ZH_CN, "没有匹配的主机。")]),
		],
	)
	private val search = GTTextFieldElement(INSET, SEARCH_TOP, COLUMN_WIDTH, ROW).setAnyString().useMachineInset()

	init {
		layout.width(MultiblockLayout.WIDTH.toFloat()).height(MultiblockLayout.HEIGHT.toFloat())
		style.backgroundTexture(GuiTextures.BACKGROUND)
		val title = label(INSET, INSET, 196, terminal("choose_definition"))
		val hint = terminal("choose_definition_hint")
		search.layout.paddingHorizontal(5f).paddingTop(3f)
		search.textFieldStyle { it.fontSize(8f).placeholder(hint) }
		search.style.tooltips(hint, terminal("search_help"))
		val clear = action(INSET + COLUMN_WIDTH + GAP, SEARCH_TOP, ROW, terminal("search_clear")) {
			search.setText("", true)
			search.focus()
		}
		icon(clear, GuiTextures.CLOSE_ICON).style.tooltips(terminal("search_clear"))
		styleResults(clear)
		addChildren(title, count, search, clear, results)
		GTRegistries.MACHINES.stream().forEach { machine ->
			if (machine is MultiblockMachineDefinition) rows.add(machine to row(machine))
		}
		rows.sortBy { it.first.id }
		filter("")
		search.setTextResponder(::filter)
	}

	private fun styleResults(clear: GTButtonElement) {
		results.scrollerStyle {
			it.mode(ScrollerMode.VERTICAL).verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
				.minScrollPixel(ROW_STEP.toFloat()).maxScrollPixel(ROW_STEP.toFloat())
		}
		results.viewPort.layout.paddingAll(0f)
		results.viewPort.style.backgroundTexture(IGuiTexture.EMPTY)
		results.viewContainer.layout.width(COLUMN_WIDTH.toFloat())
		results.verticalScroller { bar ->
			bar.layout.width(ROW.toFloat()).marginLeft(GAP.toFloat()).flexShrink(0f).gapRow(0f)
			bar.headButton.setDisplay(false)
			bar.tailButton.setDisplay(false)
			bar.scrollContainer.style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE)
			val face = clear.buttonStyle
			bar.scrollBar.buttonStyle { it.baseTexture(face.baseTexture()).hoverTexture(face.hoverTexture()).pressedTexture(face.pressedTexture()) }
			bar.scrollBar.layout.paddingAll(0f)
			repeat(2) { index ->
				val groove = GTImageElement(GAP, 0, ROW - 2 * GAP, 2, GuiTextures.BACKGROUND_INVERSE)
				groove.layout.topPercent(50f).marginTop((3 * index - 4).toFloat())
				groove.setAllowHitTest(false)
				bar.scrollBar.addChild(groove)
			}
		}
	}

	private fun row(machine: MultiblockMachineDefinition): GTButtonElement {
		val block = machine.block
		val button = action(0, 0, COLUMN_WIDTH, block.name) { state.rpcToServer("selectDefinition", machine.id) }
		button.layout.paddingLeft(STEP.toFloat()).paddingRight(74f)
		button.textStyle { it.textAlignHorizontal(Horizontal.LEFT) }
		val item = object : GTItemSlotElement() {
			override fun onMouseDown(event: UIEvent) {
				// Let the row handle selection while the slot owns item hover and recipe lookup.
				if (event.button != 0) super.onMouseDown(event)
			}
		}
		setBounds(item, 1, 0, ROW, ROW)
		item.setBackgroundTexture(IGuiTexture.EMPTY)
		item.slotStyle { it.hoverOverlay(IGuiTexture.EMPTY).showItemTooltips(true) }
		item.setItem(block.asItem().defaultInstance, false)
		val mod = label(COLUMN_WIDTH - 72, 3, 66, Component.literal("@${machine.id.namespace}")).setFontSize(8f).setTextAlignHorizontal(Horizontal.RIGHT)
		mod.setAllowHitTest(false)
		button.addChildren(item, mod)
		button.style.tooltips(block.name, Component.literal(machine.id.toString()))
		return button
	}

	private fun filter(query: String) {
		val filter = controllers.filter(query)
		results.clearAllScrollViewChildren()
		var matches = 0
		for ([entry, button] in rows) {
			if (!filter.test(entry)) continue
			button.layout.top((matches * ROW_STEP).toFloat())
			results.addScrollViewChild(button)
			matches++
		}
		if (matches == 0) {
			val message = terminal(if (rows.isEmpty) "no_definitions" else "search_empty")
			results.addScrollViewChild(label(0, 3, COLUMN_WIDTH, message).setFontSize(8f))
		}
		count.setValue(Component.literal("$matches / ${rows.size}"))
		val height = ROW + (matches - 1).coerceAtLeast(0) * ROW_STEP
		results.viewContainer.layout.height(height.toFloat())
		// LDLib uses this ratio for both thumb height and travel. A layout minimum alone overshoots the track.
		Style.importantPipeline(results.verticalScroller.scrollerStyle) {
			it.scrollBarSize(100f * maxOf(ROW.toFloat() / LIST_HEIGHT, LIST_HEIGHT.toFloat() / height))
		}
		results.verticalScroller.normalizedValue = 0f
	}

	private fun MultiblockMachineDefinition.tooltip() = tooltips.getOrPut(this) {
		val lines = Screen.getTooltipFromItem(Minecraft.getInstance(), block.asItem().defaultInstance)
		buildString {
			for (i in 1 until lines.size) appendLine(ChatFormatting.stripFormatting(lines[i].string))
		}
	}

	private fun MultiblockMachineDefinition.tagNames() = tags.getOrPut(this) {
		buildString {
			block.asItem().defaultInstance.tags.forEach { appendLine(it.location()) }
			block.defaultBlockState().tags.forEach { appendLine(it.location()) }
		}
	}

	companion object {
		private const val INSET = 8
		private const val LIST_WIDTH = MultiblockLayout.WIDTH - 2 * INSET
		private const val COLUMN_WIDTH = LIST_WIDTH - GAP - ROW
		private const val ROW_STEP = ROW + 3
		private const val LIST_HEIGHT = 7 * ROW_STEP + ROW
		private const val LIST_TOP = MultiblockLayout.HEIGHT - INSET - LIST_HEIGHT
		private const val SEARCH_TOP = LIST_TOP - STEP

		fun create(state: TerminalBehavior): UI = UI.of(TerminalDefinitionPage(state))
	}
}
