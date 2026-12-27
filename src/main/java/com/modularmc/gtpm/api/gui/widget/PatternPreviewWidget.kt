package com.modularmc.gtpm.api.gui.widget

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.PredicateRule
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.fit
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.button
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.displayName
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.parameterButton
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation
import com.modularmc.gtpm.integration.xei.multiblock.MultiblockInfo

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.client.Minecraft
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI
import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext
import com.lowdragmc.lowdraglib2.math.Size
import com.mojang.blaze3d.systems.RenderSystem
import dev.vfyjxf.taffy.style.TaffyPosition
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.*

/** A recipe-viewer page owns its local choices, controls and client scene.  */
@OnlyIn(Dist.CLIENT)
class PatternPreviewWidget private constructor(private val info: MultiblockInfo, private val expanded: Boolean) : UIElement() {
	@field:Trans(key = "gtpm.multiblock.configuration.flip_name", source = "Flip", translations = [Translation(MinecraftLocale.ZH_CN, "翻转")])
	private val definition = info.definition
	private val main = UIElement()

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("hidden", "Project", [Translation(MinecraftLocale.ZH_CN, "投影")]),
			Variant("visible", "Hide", [Translation(MinecraftLocale.ZH_CN, "隐藏")]),
			Variant("world_preview", "Show or hide this structure at the bound controller", [Translation(MinecraftLocale.ZH_CN, "在绑定主机的对应位置显示或隐藏此结构")]),
		],
	)
	private val preview: ClientMultiblockPreviewElement

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("hatch_tier", "Hatch tier", [Translation(MinecraftLocale.ZH_CN, "舱室等级")]),
			Variant("select", "Tiers and dimensions", [Translation(MinecraftLocale.ZH_CN, "等级与尺寸")]),
			Variant("me", "ME", [Translation(MinecraftLocale.ZH_CN, "ME")]),
		],
	)
	private val blocks: BlockChoiceList

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("mode.build", "Build", [Translation(MinecraftLocale.ZH_CN, "搭建")]),
			Variant("mode.demolish", "Demolish", [Translation(MinecraftLocale.ZH_CN, "拆除")]),
			Variant("replace", "Replace", [Translation(MinecraftLocale.ZH_CN, "替换")]),
		],
	)
	private val options = MultiblockOptions()
	private var optionsOpen = false
	private val pendingStructures = Object2ObjectLinkedOpenHashMap<String, StructureRequest>()

	@field:Trans(key = "gtpm.multiblock.configuration.title", source = "Structure", translations = [Translation(MinecraftLocale.ZH_CN, "结构配置")])
	private val title: GTLabelElement

	@field:Trans(key = "gtpm.multiblock.configuration.edit", source = "Choose blocks", translations = [Translation(MinecraftLocale.ZH_CN, "选择方块")])
	private val edit: GTButtonElement

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("parameters", "Options", [Translation(MinecraftLocale.ZH_CN, "参数")]),
			Variant("collapse", "Close", [Translation(MinecraftLocale.ZH_CN, "收起")]),
		],
	)
	private val parameters = action(0, 0, 44, text("parameters"), ::toggleOptions)

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("compact", "Back", [Translation(MinecraftLocale.ZH_CN, "返回")]),
			Variant("fullscreen", "Expand", [Translation(MinecraftLocale.ZH_CN, "全屏")]),
		],
	)
	private val fullscreen: GTButtonElement

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.configuration",
		value = [
			Variant("required", "Required", [Translation(MinecraftLocale.ZH_CN, "必需")]),
			Variant("selected", "Included", [Translation(MinecraftLocale.ZH_CN, "已选")]),
			Variant("unselected", "Excluded", [Translation(MinecraftLocale.ZH_CN, "未选")]),
		],
	)
	private var selectedStructure = 0
	private var frame = MultiblockLayout.COMPACT
	private var observedGeneration: Long
	private var dimensionTicks = 0
	private var refreshOptions = false

	init {
		UITemplate.setBounds(this, 0, 0, WIDTH, HEIGHT)
		layout.positionType(TaffyPosition.RELATIVE)
		setOverflowVisible(true)
		main.style.backgroundTexture(GuiTextures.BACKGROUND)
		main.setOverflowVisible(false)
		addChild(main)
		val initial = info.resolvePreview()
		observedGeneration = initial.generation
		title = label(6, 6, 246, definition.block.name)
		main.addChild(title)
		preview = ClientMultiblockPreviewElement(180, 176, PreviewVisibility(initial.value), false)
		main.addChild(preview)
		edit = button(0, 0, 60, text("edit"))
		blocks = BlockChoiceList(preview, edit) { group, id ->
			changeStructure { it.withTierChoice(group, id) }
		}
		preview.setActions { menu ->
			preview.primaryCell()?.let { cell -> menu.item(PreviewMenu.text("inspect")) { showCandidates(cell) } }
			if (!edit.isActive) return@setActions
			blocks.actions(menu)
			menu.more(text("title"), ::settings)
		}
		options.setDisplay(false)
		main.addChild(options)
		val caption = text(if (expanded) "compact" else "fullscreen")
		fullscreen = button(0, 0, 40, caption)
		fullscreen.style.tooltips(caption)
		fullscreen.setOnClick { event ->
			if (expanded) Minecraft.getInstance().screen?.onClose() else openFullscreen()
			event.stopPropagation()
		}
		main.addChildren(edit, parameters, fullscreen)
		parameters.style.zIndex(1)
		title.style.zIndex(1)
		options.style.zIndex(1)
		edit.style.zIndex(1)
		fullscreen.style.zIndex(1)
		rebuildOptions()
	}

	/** Starts a new recipe page with default choices, including when LDLib reuses its cached UI.  */
	fun reset() {
		if (info.isResuming) return
		info.reset()
		pendingStructures.clear()
		dimensionTicks = 0
		refreshOptions = false
		selectedStructure = 0
		optionsOpen = false
		options.setDisplay(false)
		options.verticalScroller.normalizedValue = 0f
		val resolved = info.resolvePreview()
		observedGeneration = resolved.generation
		preview.reset(resolved.value)
		frame.placePreview(preview, parameters = false, footer = 0)
		rebuildOptions()
		edit.setActive(true)
	}

	private fun resize(screen: Size): Size {
		frame = fit(screen, expanded)
		frame.placePage(main, preview, optionsOpen, 0)
		rebuildOptions()
		return Size.of(frame.width, frame.height)
	}

	private fun structureName(): String = definition.structureOrder[selectedStructure]

	private fun showCandidates(selected: ResolvedStructure.Cell) {
		preview.clearCandidates()
		val seen = ReferenceOpenHashSet<PatternPredicate>()
		for ([name, key] in selected.contributions) {
			val request = info.structures.getValue(name)
			val cells = definition.getPattern(name).expandLayout(request.repetitions.toIntArray(), request.choices).cells
			val predicate = cells.firstOrNull { (val unit, val repetition, val inner, val row, val column) ->
				unit == key.unitIndex && repetition == key.repetition && inner == key.innerSlice && row == key.row && column == key.column
			}?.predicate ?: continue
			if (!seen.add(predicate)) continue
			addCandidates(predicate, predicate.common)
			addCandidates(predicate, predicate.limited)
		}
	}

	private fun addCandidates(predicate: PatternPredicate, rules: ObjectList<PredicateRule>) {
		for (rule in rules) {
			for (choice in rule.getPreviewChoices(definition)) {
				val items = choice.candidates.mapNotNullTo(ObjectArrayList(choice.candidates.size)) { it.itemStackForm.takeUnless { stack -> stack.isEmpty } }
				val tips = choice.getTooltips(predicate)
				tips.addAll(rule.getToolTips(null))
				preview.addCandidates(items, tips)
			}
		}
	}

	private fun toggleOptions() {
		optionsOpen = !optionsOpen
		options.setDisplay(optionsOpen)
		parameterButton(parameters, optionsOpen)
		frame.placePreview(preview, optionsOpen, 0)
	}

	private fun settings(menu: PreviewMenu) {
		menu.item(text(if (optionsOpen) "collapse" else "parameters"), ::toggleOptions)
		menu.toggle(text("casings"), info.isNoHatchMode, ::toggleCasings)
		if (definition.isAllowFlip) menu.toggle(text("flip_name"), structure().flipMode, ::flip)
		val order = definition.structureOrder
		if (order.size > 1) {
			for ([index, name] in order.withIndex()) {
				val delta = index - selectedStructure
				menu.item(displayName(name), null, delta == 0) {
					switchStructure(delta)
					if (!optionsOpen) toggleOptions()
				}
			}
		}
	}

	private fun structure(): StructureRequest {
		val name = structureName()
		return pendingStructures[name] ?: info.structures.getValue(name)
	}

	private fun toggleCasings() {
		applyChange { info.isNoHatchMode = !info.isNoHatchMode }
	}

	private fun flip() {
		changeStructure { it.withFlipMode(!it.flipMode) }
	}

	private fun rebuildOptions() {
		options.begin(frame.sidebar)
		val name = structureName()
		val structure = structure()
		if (definition.structureOrder.size > 1) {
			options.step(displayName(name), { switchStructure(-1) }, { switchStructure(1) }, canGoBack = true, canGoForward = true)
			val selected = name in info.included
			val required = info.included.any { included ->
				info.structures.getValue(included).mode == StructureOperation.BUILD && name in definition.getRequiredStructures(included)
			}
			val locked = required || (selected && info.included.size == 1)
			val option = when {
				locked -> "required"
				selected -> "selected"
				else -> "unselected"
			}
			options.row(text(option)) { applyChange { info.setIncluded(name, !selected) } }.setActive(!locked)
		}
		options.casings(info.isNoHatchMode, ::toggleCasings)
		if (definition.isAllowFlip) options.toggle(text("flip_name"), structure.flipMode, ::flip)
		val pattern = definition.getPattern(name)
		options.parameters(
			pattern,
			structure.repetitions.toIntArray(),
			structure.choices,
			Reference2IntMaps.emptyMap(),
			{ (val index), value ->
				val current = pendingStructures[name] ?: info.structures.getValue(name)
				val resized = pattern.resizeLayout(
					current.repetitions.toIntArray(),
					current.choices,
					index,
					value,
				)
				pendingStructures[name] = current.withRepetitions(IntArrayList.wrap(resized))
			},
			{ key, value -> pendingStructures[name] = structure().withChoice(key, value) },
			{ key, value -> changeStructure { it.withChoice(key, value) } },
			{ dimensionTicks = 5 },
		)
		val choices = BatchPlanner().activeTierChoiceOptions(definition, info.structures.getValue(name))
		options.finish(frame.sideX(), frame.top(), frame.contentHeight())
		blocks.configure(choices, structure.tierChoices)
		frame.placeHeader(title, edit, parameters, fullscreen, recipe = true, opened = optionsOpen, hasChoices = choices.isNotEmpty())
	}

	private fun switchStructure(delta: Int) {
		selectedStructure = Math.floorMod(selectedStructure + delta, definition.structureOrder.size)
		options.verticalScroller.normalizedValue = 0f
		rebuildOptions()
	}

	private fun openFullscreen() {
		val client = Minecraft.getInstance()
		val parent = client.screen
		val root = PatternPreviewWidget(info, true)
		root.selectedStructure = selectedStructure
		root.optionsOpen = optionsOpen
		root.options.setDisplay(optionsOpen)
		root.preview.copyNavigationFrom(preview)
		root.pendingStructures.putAll(pendingStructures)
		root.dimensionTicks = dimensionTicks
		pendingStructures.clear()
		dimensionTicks = 0
		root.rebuildOptions()
		client.setScreen(object : ModularUIScreen(
			ModularUI.of(
				UI.of(
					root,
					root::resize,
				),
			),
			definition.block.name,
		) {
			override fun onClose() {
				selectedStructure = root.selectedStructure
				optionsOpen = root.optionsOpen
				options.setDisplay(optionsOpen)
				preview.copyNavigationFrom(root.preview)
				pendingStructures.putAll(root.pendingStructures)
				dimensionTicks = root.dimensionTicks
				root.pendingStructures.clear()
				root.dimensionTicks = 0
				if (dimensionTicks == 0) {
					publishPreview()
				} else {
					rebuildOptions()
				}
				info.isResuming = true
				try {
					client.setScreen(parent)
				} finally {
					info.isResuming = false
				}
			}
		})
	}

	private inline fun changeStructure(update: (StructureRequest) -> StructureRequest) {
		val name = structureName()
		if (dimensionTicks > 0) {
			pendingStructures[name] = BatchPlanner.normalizeChoices(definition.getPattern(name), update(structure()))
			dimensionTicks = 5
			rebuildOptions()
			return
		}
		applyChange {
			info.setStructure(BatchPlanner.normalizeChoices(definition.getPattern(name), update(info.structures.getValue(name))))
		}
	}

	private inline fun applyChange(update: () -> Unit) {
		try {
			update()
			if (dimensionTicks == 0) {
				publishPreview()
			} else {
				dimensionTicks = 5
				rebuildOptions()
			}
		} catch (exception: RuntimeException) {
			showFailure(exception)
		}
	}

	private fun publishPreview() {
		val resolved = info.resolvePreview()
		observedGeneration = resolved.generation
		preview.setPreview(resolved.value)
		if (options.editing()) {
			refreshOptions = true
		} else {
			rebuildOptions()
		}
		edit.setActive(true)
	}

	private fun showFailure(exception: RuntimeException) {
		observedGeneration = generation()
		GTPM.LOGGER.error("Failed to resolve multiblock preview for {}", definition.id, exception)
		preview.setPreview(
			ResolvedStructure(
				definition.id,
				"reload-$observedGeneration",
				false,
				ObjectList.of(),
				ObjectList.of(),
				ObjectList.of(),
			),
		)
		edit.setActive(false)
		options.interactive(false)
	}

	override fun screenTick() {
		super.screenTick()
		if (dimensionTicks > 0 && !options.hasError() && --dimensionTicks == 0) {
			applyChange {
				for ([name, request] in pendingStructures) {
					info.setStructure(BatchPlanner.normalizeChoices(definition.getPattern(name), request))
				}
				pendingStructures.clear()
			}
		}
		if (refreshOptions && !options.editing()) {
			refreshOptions = false
			rebuildOptions()
		}
		if (generation() != observedGeneration) {
			pendingStructures.clear()
			dimensionTicks = 0
			try {
				publishPreview()
			} catch (exception: RuntimeException) {
				showFailure(exception)
			}
		}
	}

	override fun drawBackgroundAdditional(context: GUIContext) {
		RenderSystem.enableBlend()
		super.drawBackgroundAdditional(context)
	}

	companion object {
		const val WIDTH: Int = MultiblockLayout.WIDTH
		const val HEIGHT: Int = MultiblockLayout.HEIGHT

		@JvmStatic
		fun createModularUI(info: MultiblockInfo): ModularUI {
			val root = PatternPreviewWidget(info, false)
			return ModularUI.of(UI.of(root, root::resize))
		}
	}
}
