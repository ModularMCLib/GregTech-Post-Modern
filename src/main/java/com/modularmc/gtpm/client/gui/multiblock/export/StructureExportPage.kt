package com.modularmc.gtpm.client.gui.multiblock.export

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.registry.GTRegistries
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.fit
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.danger
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.displayName
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.ink
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.parameterButton
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry
import com.modularmc.gtpm.client.gui.multiblock.editor.PatternEditor
import com.modularmc.gtpm.client.gui.multiblock.selection.EmptyCellOverlay
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.client.gui.multiblock.selection.TemplateLinks
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.common.item.behavior.StructureExporterBehavior
import com.modularmc.gtpm.data.pattern.StructureCache.getPatternDefinition
import com.modularmc.gtpm.data.pattern.StructurePatternKey
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation
import com.modularmc.gtpm.integration.xei.multiblock.MultiblockInfo

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap
import com.lowdragmc.lowdraglib2.math.Size
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.Reference2IntMaps

import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.function.BiConsumer
import java.util.function.Consumer
import java.util.function.Supplier
import kotlin.math.min

/** A client-only workspace. Changing the preview never bakes the selected size into an exported definition. */
class StructureExportPage private constructor(machine: ResourceLocation?, private val selection: StructureExporterBehavior.Selection) : UIElement() {
	private val options = MultiblockOptions()
	private val title = label(6, 7, 180, Component.translatable("item.gtpm.structure_exporter"))
	private val bar = ExportBar(Runnable { this.write() })

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.export",
		value = [
			Variant(
				id = "scan",
				source = "Scan area",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选区扫描")],
			), Variant(
				id = "rescan",
				source = "Scan again",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重新扫描")],
			), Variant(
				id = "anchor",
				source = "Controller  %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "主机  %s")],
			), Variant(
				id = "blocks",
				source = "%s blocks · %s states",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s 个方块 · %s 种状态")],
			), Variant(
				id = "snapshot",
				source = "Saves block states, without inventories. Empty cells accept anything by default.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "记录方块状态，不含容器内容。空位默认任意，可指定必须空气。",
					),
				],
			), Variant(
				id = "ready",
				source = "Select the source above to begin.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "从上方选择要导出的来源。")],
			), Variant(
				id = "markers",
				source = "A  %s   /   B  %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "A  %s   /   B  %s")],
			), Variant(
				id = "select_help",
				source = "Sneak-right-click two opposite corners. Include the controller, then right-click in the air.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "潜行右键两个对角方块，将主机包含在选区内，再对空右键打开。",
					),
				],
			), Variant(
				id = "definition",
				source = "Definition",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "主机定义")],
			), Variant(
				id = "format",
				source = "File format",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "导出格式")],
			), Variant(
				id = "binary",
				source = "Binary",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "二进制")],
			), Variant(
				id = "write",
				source = "Export",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "导出")],
			), Variant(
				id = "folder",
				source = "Folder",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "打开目录")],
			), Variant(
				id = "saving",
				source = "Saving…",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "正在写入…")],
			), Variant(
				id = "saved",
				source = "Saved %s file(s)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已保存 %s 个文件")],
			), Variant(
				id = "all",
				source = "All structures",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "全部结构")],
			), Variant(
				id = "preview",
				source = "Preview only",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "预览参数")],
			), Variant(
				id = "rules",
				source = "Exports all branches and dynamic rules.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "导出完整定义，保留所有分支和动态规则。")],
			), Variant(
				id = "runtime",
				source = "Runtime-only predicates cannot be exported. Scan the built structure instead.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "运行时谓词无法导出，可改用选区扫描。")],
			), Variant(
				id = "failed",
				source = "Export failed. %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "导出失败。%s")],
			), Variant(
				id = "unavailable",
				source = "Preview unavailable. %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "预览不可用。%s")],
			), Variant(
				id = "path",
				source = "Path inside the export folder",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "导出目录下的相对路径")],
			), Variant(
				id = "restore",
				source = "Restore last draft",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "恢复上次草稿")],
			), Variant(
				id = "restore_tip",
				source = "Restore the last applied rules and preview for this unchanged scan in the current world.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "恢复本次进入世界后为同一选区应用的规则和预览参数。",
					),
				],
			), Variant(
				id = "preview_size",
				source = "Preview  %s × %s × %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "当前预览  %s × %s × %s")],
			), Variant(
				id = "size_hint",
				source = "Width × height × depth. Original scan below.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "宽 × 高 × 深。下方为原始选区统计。")],
			),
		],
	)
	private val parameters = action(0, 0, 44, text("parameters"), Runnable { this.toggleOptions() })
	private val scanAction = action(0, 0, 64, Component.empty(), Runnable { this.openScan() })
	private var optionsOpen = false
	private var showingGuide = false
	private var recent: RecentScanDraft? = null
	private val bound: Boolean
	private val scanTab = action(0, 0, 56, tr("scan"), Runnable { switchTab(true) })
	private val definitionTab = action(0, 0, 56, tr("definition"), Runnable { switchTab(false) })
	private val guide = UIElement()
	private val exporter = GTImageElement(
		ItemStackTexture(GTItems.STRUCTURE_EXPORTER.asStack()),
	)
	private val instructions: GTLabelElement = label(0, 0, 180, Component.empty()).setTextWrap(TextWrap.WRAP)
		.setTextAlignHorizontal(Horizontal.CENTER).setTextColor(ink()).setTextShadow(false)
	private var owner: MultiblockMachineDefinition?
	private var info: MultiblockInfo?
	private var scan: StructureScan? = null
	private var draft: ResolvedDraft? = null
	private var scanning: Boolean
	private var editor: PatternEditor? = null
	private var editing = false
	private var confirmTicks = 0
	private val preview: ClientMultiblockPreviewElement
	private var layout = fit(Size.of(MultiblockLayout.WIDTH, MultiblockLayout.HEIGHT), false)
	private var index = 0
	private var all = false
	private var saving = false
	private var generation: Long = 0
	private val spaces: EmptyCellOverlay
	private var inputTicks = 0
	private var pendingSize: StructureRequest? = null

	init {
		setOverflowVisible(true)
		scanning = selection.scanSelected || machine == null
		owner = machine?.let { GTRegistries.MACHINES.get(it) as? MultiblockMachineDefinition }
		bound = owner != null
		info = owner?.let(::MultiblockInfo)
		getStyle().backgroundTexture(GuiTextures.BACKGROUND)
		val empty = ResolvedStructure(
			GTPM.id("structure_exporter"),
			"export",
			false,
			ObjectList.of<ResolvedStructure.Structure>(),
			ObjectList.of<ResolvedStructure.Cell>(),
			ObjectList.of<ResolvedStructure.Material>(),
		)
		preview = ClientMultiblockPreviewElement(184, 172, PreviewVisibility(empty), false)
		preview.setSelectionColor(0xffca4f)
		spaces = EmptyCellOverlay(preview, empty)
		preview.setOnSelectionChanged(
			Runnable {
				if (editing) editor!!.followSelection()
			},
		)
		preview.setActions(
			Consumer { menu: PreviewMenu ->
				if (scanning && !saving && draft != null && scan != null) {
					editor().actions(
						menu,
						Runnable { this.revealEditor() },
					)
				}
				spaces.actions(menu)
				if (!editing && !saving) {
					menu.more(
						text("title"),
						Consumer { menu: PreviewMenu -> this.settings(menu) },
					)
				}
			},
		)
		guide.style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE)
		guide.setAllowHitTest(false)
		exporter.setAllowHitTest(false)
		instructions.setAllowHitTest(false)
		guide.addChildren(exporter, instructions)
		options.setDisplay(false)
		addChildren(title, scanTab, definitionTab, scanAction, parameters, preview, guide, options, bar)
	}

	private fun resize(screen: Size): Size {
		val width = min(548, screen.width - 8)
		val height = min(326, screen.height - 8)
		place(width, height)
		reload()
		return Size.of(width, height)
	}

	private fun place(width: Int, height: Int) {
		val sidebar = if (editing) min(width - 188, 192) else min(width - 188, (width / 3).coerceIn(116, 178))
		layout = MultiblockLayout(width, height - MultiblockLayout.STEP, false, sidebar)
		val panel = editing || (optionsOpen && canConfigure())
		options.setDisplay(panel && !editing)
		layout.placePreview(preview, panel, 0)
		spaces.resize(layout.previewWidth(panel), layout.contentHeight())
		if (editing) {
			editor!!.resize(layout)
			return
		}
		bar.place(layout)
		val area: Int = layout.previewWidth(panel)
		val center: Int = layout.contentHeight() / 2
		UITemplate.setBounds<UIElement>(guide, MultiblockLayout.GAP, layout.top(), area, layout.contentHeight())
		UITemplate.setBounds<GTImageElement>(exporter, (area - 32) / 2, center - 42, 32, 32)
		UITemplate.setBounds<GTLabelElement>(instructions, 10, center - 5, area - 20, 50)
		arrangeHeader()
	}

	private fun canConfigure(): Boolean = if (scanning) selection.first != null && selection.second != null else owner != null

	private fun arrangeHeader() {
		val configurable = canConfigure()
		var right: Int = layout.right() - (if (configurable) 44 else 0)
		parameters.setDisplay(configurable)
		if (configurable) {
			UITemplate.setBounds<GTButtonElement>(parameters, right, MultiblockLayout.GAP, 44, MultiblockLayout.ROW)
			parameterButton(parameters, optionsOpen)
		}
		val tabWidth = Math.clamp((layout.width / 7).toLong(), 52, 72)
		right -= tabWidth + MultiblockLayout.GAP
		UITemplate.setBounds<GTButtonElement>(
			definitionTab,
			right,
			MultiblockLayout.GAP,
			tabWidth,
			MultiblockLayout.ROW,
		)
		right -= tabWidth + MultiblockLayout.GAP
		UITemplate.setBounds<GTButtonElement>(scanTab, right, MultiblockLayout.GAP, tabWidth, MultiblockLayout.ROW)
		val hasScan = scanning && !showingGuide && draft != null
		scanAction.setDisplay(hasScan)
		if (hasScan) {
			val width = if (recent == null) 56 else 68
			right -= width + MultiblockLayout.GAP
			UITemplate.setBounds<GTButtonElement>(scanAction, right, MultiblockLayout.GAP, width, MultiblockLayout.ROW)
			scanAction.setText(if (recent == null) Component.translatable("gtpm.multiblock.editor.edit") else tr("restore"))
			scanAction.style
				.tooltips(if (recent == null) Component.translatable("gtpm.multiblock.editor.pick") else tr("restore_tip"))
		}
		title.layout.width((right - MultiblockLayout.GAP - 6).toFloat())
	}

	private fun openScan() {
		recent?.let(::restore) ?: edit()
	}

	private fun toggleOptions() {
		optionsOpen = !optionsOpen
		place(layout.width, layout.height + MultiblockLayout.STEP)
	}

	private fun settings(menu: PreviewMenu) {
		menu.item(text(if (optionsOpen) "collapse" else "parameters"), Runnable { this.toggleOptions() })
		if (scanning) {
			if (recent != null) menu.item(tr("restore"), Runnable { this.openScan() })
			menu.item(rescanLabel(), Runnable { this.rescan() })
		} else if (owner != null && info != null) {
			menu.toggle(text("casings"), checkNotNull(info).isNoHatchMode, Runnable { this.toggleCasings() })
			val order = owner!!.structureOrder
			if (order.size > 1) {
				menu.toggle(tr("all"), all, Runnable { this.toggleAll() })
				for (i in order.indices) {
					val delta = i - index
					menu.item(displayName(order.get(i)), null, delta == 0, Runnable { select(delta) })
				}
			}
		}
	}

	private fun rescanLabel(): Component = if (confirmTicks > 0) Component.translatable("gtpm.multiblock.editor.confirm_scan") else tr("rescan")

	private fun editor(): PatternEditor {
		editor?.let { return it }
		val captured = checkNotNull(scan)
		val page = PatternEditor(
			captured.definition,
			checkNotNull(draft).definition,
			preview,
			{ checkNotNull(draft).locate(captured, preview.selectedCells()) },
			{ definition ->
				DraftGeometry.validate(definition, StructureScan.MAX_CELLS)
				val resolved = ResolvedDraft.compile(captured, definition, draft)
				showPreview(resolved)
				draft = resolved
				RecentScanDraft.remember(captured, resolved)
			},
			{
				if (editing) setEditing(false)
				reload()
			},
		)
		page.setDisplay(false)
		addChild(page)
		editor = page
		return page
	}

	private fun revealEditor() {
		if (!editing) setEditing(true)
	}

	private fun edit() {
		if (!scanning || saving || showingGuide || draft == null || scan == null) return
		val current = editor()
		revealEditor()
		current.pick(draft!!.locate(scan!!, preview.selectedCells()))
	}

	private fun setEditing(active: Boolean) {
		editing = active
		inputTicks = 0
		pendingSize = null
		confirmTicks = 0
		for (element in ObjectList.of<UIElement>(
			title,
			scanTab,
			definitionTab,
			scanAction,
			parameters,
			bar,
		)) {
			element.setDisplay(!active)
		}
		editor!!.setDisplay(active)
		place(layout.width, layout.height + MultiblockLayout.STEP)
	}

	private fun switchTab(scanMode: Boolean) {
		if (scanning == scanMode || saving) return
		preview.clearSelection()
		scanning = scanMode
		place(layout.width, layout.height + MultiblockLayout.STEP)
		inputTicks = 0
		confirmTicks = 0
		options.verticalScroller.setNormalizedValue(0f)
		reload()
	}

	private fun reload() {
		generation = generation()
		pendingSize = null
		inputTicks = 0
		if (editing) {
			try {
				showPreview(refreshDraft())
				return
			} catch (failure: RuntimeException) {
				GTPM.LOGGER.error("Cannot restore structure editor for {}", selection, failure)
				setEditing(false)
			}
		}
		recent = null
		options.begin(layout.sidebar)
		selected(scanTab, scanning)
		selected(definitionTab, !scanning)
		scanTab.setActive(!scanning && !saving)
		definitionTab.setActive(scanning && !saving)
		bar.disable()
		val heading = Component.translatable("item.gtpm.structure_exporter")
		title.setValue(heading)
		title.style.tooltips(heading)
		showingGuide = false
		guide.setDisplay(false)
		preview.setDisplay(true)
		try {
			if (scanning) {
				scanOptions()
			} else if (owner == null) {
				showGuide(tr("bind"))
			} else {
				definitionOptions()
			}
		} catch (failure: IllegalArgumentException) {
			showGuide(Component.literal(failure.message ?: failure.toString()))
		} catch (failure: RuntimeException) {
			GTPM.LOGGER.error("Cannot preview structure export for {}", selection, failure)
			showGuide(tr("unavailable", failure.toString()))
		}
		options.finish(layout.sideX(), layout.top(), layout.contentHeight())
		arrangeHeader()
	}

	private fun showGuide(message: Component) {
		showingGuide = true
		preview.setDisplay(false)
		guide.setDisplay(true)
		instructions.setValue(message)
		bar.disable()
		bar.feedback(tr("ready"), ink())
	}

	private fun heading(machine: MultiblockMachineDefinition, size: String) {
		val caption = Component.translatable("item.gtpm.structure_exporter").append("  /  ").append(machine.block.name)
		if (layout.width >= 464) caption.append("   $size")
		title.setValue(caption)
		title.style.tooltips(Component.literal(machine.id.toString()))
	}

	private fun scanOptions() {
		if (selection.first == null || selection.second == null) {
			if (selection.first == null) {
				showGuide(tr("select_help"))
			} else {
				showGuide(tr("first", selection.first.toShortString()))
				bar.feedback(tr("clear"), ink())
			}
			return
		}
		options.row(rescanLabel(), Runnable { this.rescan() }).style.tooltips(
			tr(
				"markers",
				selection.first.toShortString(),
				selection.second.toShortString(),
			),
		)
		val captured = scan ?: StructureScan.capture(checkNotNull(Minecraft.getInstance().level), selection).also { scan = it }
		if (!bound && owner !== captured.owner) {
			owner = captured.owner
			info = MultiblockInfo(captured.owner)
			index = 0
			all = false
		}
		val resolved = refreshDraft()
		val expanded = resolved.expanded
		val modified = editor?.modified() == true
		heading(captured.owner, "${expanded.size(PatternAxis.WIDTH)} × ${expanded.size(PatternAxis.HEIGHT)} × ${expanded.size(PatternAxis.DEPTH)}")
		val original = tr("blocks", captured.blocks, captured.definition.predicates.size)
		options.caption(tr("preview_size", expanded.size(PatternAxis.WIDTH), expanded.size(PatternAxis.HEIGHT), expanded.size(PatternAxis.DEPTH)))
			.style.tooltips(tr("anchor", captured.origin.toShortString()), original, tr(if (modified) "rules" else "snapshot"))
		if (!modified) recent = RecentScanDraft.find(captured)
		bar.destination(resolved.definition.key, !modified, saving)
		showPreview(resolved)
		spaces.addShortcut(options)
		if (recent != null) options.row(Component.translatable("gtpm.multiblock.editor.edit"), ::edit)
		val pattern = resolved.pattern
		if (pattern.getMeasurements().isNotEmpty() || pattern.getChoiceDescriptors().isNotEmpty() ||
			expanded.moduleChoices.isNotEmpty() || pattern.getRepeatDescriptors().any { it.minimum != it.maximum }
		) {
			options.caption(tr("preview")).style.tooltips(tr("rules"))
			previewOptions(pattern, resolved.request)
		}
	}

	private fun restore(recent: RecentScanDraft) {
		if (saving || scan == null || RecentScanDraft.find(checkNotNull(scan)) !== recent) return
		try {
			val restored: ResolvedDraft = ResolvedDraft.restore(checkNotNull(scan), recent)
			showPreview(restored)
			editor?.let(::removeChild)
			editor = null
			draft = restored
			preview.clearSelection()
			edit()
		} catch (failure: RuntimeException) {
			GTPM.LOGGER.warn("Cannot restore scan draft for {}", selection, failure)
			bar.feedback(tr("unavailable", failure.message ?: failure.toString()), danger())
		}
	}

	private fun refreshDraft(): ResolvedDraft {
		draft?.takeIf { it.generation == generation }?.let { return it }
		val captured = checkNotNull(scan)
		val source = editor?.definition() ?: captured.definition
		return ResolvedDraft.compile(captured, source, draft).also { draft = it }
	}

	private fun rescan() {
		if (saving) return
		if (editor?.modified() == true && confirmTicks == 0) {
			confirmTicks = 60
			if (!optionsOpen) toggleOptions()
			reload()
			return
		}
		try {
			val captured: StructureScan = StructureScan.capture(checkNotNull(Minecraft.getInstance().level), selection)
			val resolved: ResolvedDraft = ResolvedDraft.compile(captured, captured.definition)
			if (scan != null && editor?.modified() == true) RecentScanDraft.discard(checkNotNull(scan))
			preview.clearSelection()
			scan = captured
			draft = resolved
			editor?.let(::removeChild)
			editor = null
			confirmTicks = 0
			reload()
		} catch (failure: RuntimeException) {
			bar.feedback(tr("unavailable", failure.message ?: failure.toString()), danger())
		}
	}

	private fun showPreview(resolved: ResolvedDraft) {
		spaces.show(resolved.preview, true, resolved.links)
	}

	private fun definitionOptions() {
		val machine = checkNotNull(owner)
		val model = checkNotNull(info)
		val order = machine.structureOrder
		val name = order[index]
		val pattern = machine.getPattern(name)
		val request = model.structures.getValue(name)
		heading(machine, pattern.getDimensions(request.repetitions.toIntArray(), request.choices).reversedArray().joinToString(" × "))
		if (order.size > 1) {
			options.step(displayName(name), { select(-1) }, { select(1) }, true, true)
			options.toggle(tr("all"), all, ::toggleAll)
		}
		val available = if (all) order.all { source(it) != null } else source(name) != null
		if (available) {
			bar.destination(StructurePatternKey(machine.id, name), false, saving)
		} else {
			bar.feedback(tr("runtime"), danger())
		}
		spaces.show(model.resolvePreview().value, false, TemplateLinks.EMPTY)
		options.caption(tr("preview")).style.tooltips(tr("rules"))
		options.casings(model.isNoHatchMode, ::toggleCasings)
		previewOptions(pattern, request)
	}

	private fun previewOptions(pattern: MultiBlockPattern, request: StructureRequest) {
		options.parameters(
			pattern,
			request.repetitions.toIntArray(),
			request.choices,
			Reference2IntMaps.emptyMap<PatternAxis>(),
			{ dimension, value ->
				val current = pendingSize ?: request
				val resized = pattern.resizeLayout(
					current.repetitions.toIntArray(),
					current.choices,
					dimension.index,
					value,
				)
				pendingSize = current.withRepetitions(IntArrayList.wrap(resized))
			},
			{ key, value ->
				val current = pendingSize ?: request
				updatePreview(current.withChoice(key, value))
			},
			Runnable { inputTicks = 5 },
		)
	}

	private fun updatePreview(options: StructureRequest, keepEditing: Boolean = false) {
		try {
			if (scanning) {
				draft = draft!!.withOptions(scan!!, options)
				RecentScanDraft.remember(checkNotNull(scan), checkNotNull(draft))
				if (keepEditing) showPreview(checkNotNull(draft))
			} else {
				info!!.setStructure(
					BatchPlanner.normalizeChoices(
						owner!!.getPattern(options.structureName),
						options,
					),
				)
				if (keepEditing) spaces.show(checkNotNull(info).resolvePreview().value, false, TemplateLinks.EMPTY)
			}
		} catch (failure: RuntimeException) {
			reload()
			bar.feedback(tr("unavailable", failure.message ?: failure.toString()), danger())
			return
		}
		if (!keepEditing) reload()
	}

	private fun source(name: String): PatternDefinition? {
		// Compiled resource patterns have Java controller predicates injected. Export the pristine source.
		val key = StructurePatternKey(owner!!.id, name)
		val resource = getPatternDefinition(key)
		if (resource != null) return resource
		val declared = owner!!.getPattern(name).getSourceDefinition()
		if (declared.key != key || declared.predicates.values.stream()
				.anyMatch { it.type == "java" || it.type == "gtpm:java" }
		) {
			return null
		}
		return declared
	}

	private fun toggleAll() {
		all = !all
		reload()
	}

	private fun toggleCasings() {
		info?.let { it.isNoHatchMode = !it.isNoHatchMode }
		reload()
	}

	private fun select(delta: Int) {
		val order = owner!!.structureOrder
		index = Math.floorMod(index + delta, order.size)
		for (name in order) info!!.setIncluded(name, false)
		info!!.setIncluded(order.get(index), true)
		reload()
	}

	override fun screenTick() {
		super.screenTick()
		if (generation != generation()) {
			reload()
		} else if (confirmTicks > 0 && --confirmTicks == 0) {
			reload()
		} else if (inputTicks > 0 && !options.hasError() && --inputTicks == 0) {
			pendingSize?.let { updatePreview(it, keepEditing = options.editing()) }
		} else if (inputTicks == 0 && pendingSize != null && !options.editing()) {
			reload()
		}
	}

	private fun write() {
		if (saving) return
		if (generation != generation()) {
			reload()
			return
		}
		val definitions = ObjectArrayList<PatternDefinition>()
		if (scanning) {
			if (draft == null) return
			definitions.add(draft!!.definition)
		} else {
			if (owner == null) return
			val order = owner!!.structureOrder
			for (name in order) {
				if (!all && name != order.get(index)) continue
				val source = source(name)
				if (source == null) {
					bar.feedback(tr("runtime"), danger())
					return
				}
				definitions.add(source)
			}
		}
		saving = true
		bar.saving()
		val target = bar.format()
		val directory = GTPM.GTCEU_FOLDER.resolve("exports")
		CompletableFuture.supplyAsync<Path>(
			Supplier {
				try {
					return@Supplier StructureExportFiles.write(directory, target, definitions)
				} catch (exception: IOException) {
					throw UncheckedIOException(exception)
				}
			},
			Util.ioPool(),
		).whenCompleteAsync(
			BiConsumer { path: Path?, failure: Throwable? ->
				saving = false
				if (modularUI?.isRemoved != false) {
					if (failure != null) GTPM.LOGGER.error("Cannot export structures to {}", directory, failure)
					return@BiConsumer
				}
				reload()
				if (failure != null) {
					GTPM.LOGGER.error("Cannot export {} to {}", definitions.first().key, directory, failure)
					val cause = failure.cause ?: failure
					bar.feedback(tr("failed", cause.message ?: cause.toString()), danger())
				} else {
					bar.saved(path!!, definitions.size)
				}
			},
			Minecraft.getInstance(),
		)
	}

	companion object {
		fun create(machine: ResourceLocation?, selection: StructureExporterBehavior.Selection): UI {
			val root = StructureExportPage(machine, selection)
			return UI.of(root, root::resize)
		}

		fun tr(key: String, vararg args: Any): Component = Component.translatable("gtpm.multiblock.export." + key, *args)
	}
}
