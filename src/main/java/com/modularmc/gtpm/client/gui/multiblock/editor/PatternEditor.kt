package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.fit
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.danger
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.ink
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.primary
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.success
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu.Companion.text

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.math.Size
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.Consumer
import java.util.function.IntConsumer
import java.util.function.Supplier

/** Edits only the local source. Every history transition must produce a valid preview before it takes effect. */
class PatternEditor(private val source: PatternDefinition, private var draft: PatternDefinition, private val preview: ClientMultiblockPreviewElement, private val selection: Supplier<ObjectList<PatternLayoutCell>>, validate: Consumer<PatternDefinition>, close: Runnable) : UIElement() {
	private val validate: Consumer<PatternDefinition>
	private val close: Runnable
	private val undo = ObjectArrayList<PatternDefinition>()
	private val redo = ObjectArrayList<PatternDefinition>()

	private val options = MultiblockOptions()

	@field:Trans(key = "gtpm.multiblock.editor.undo", source = "Undo", translations = [Translation(MinecraftLocale.ZH_CN, "撤销")])
	private val previous = action(0, 0, 36, RuleForm.tr("undo"), Runnable { move(undo, redo) })

	@field:Trans(key = "gtpm.multiblock.editor.redo", source = "Redo", translations = [Translation(MinecraftLocale.ZH_CN, "重做")])
	private val next = action(0, 0, 36, RuleForm.tr("redo"), Runnable { move(redo, undo) })

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant("back", "Back to export", [Translation(MinecraftLocale.ZH_CN, "返回导出")]),
			Variant("discard", "Discard input", [Translation(MinecraftLocale.ZH_CN, "放弃输入")]),
		],
	)
	private val back = action(0, 0, 60, RuleForm.tr("back"), Runnable { this.back() })

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant("apply", "Apply", [Translation(MinecraftLocale.ZH_CN, "应用")]),
			Variant("applied", "Updated the preview.", [Translation(MinecraftLocale.ZH_CN, "已更新预览。")]),
		],
	)
	private val apply = action(0, 0, 60, RuleForm.tr("apply"), Runnable { this.apply() })

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant("pick", "Select blocks and right-click to edit.", [Translation(MinecraftLocale.ZH_CN, "左键选择方块，右键编辑。")]),
			Variant("locked", "The controller is the fixed origin.", [Translation(MinecraftLocale.ZH_CN, "主机是结构原点，不能替换。")]),
		],
	)
	private val status: GTLabelElement = label(0, 0, 160, RuleForm.tr("pick")).setFontSize(8f)

	@field:Trans(key = "gtpm.multiblock.editor.edit", source = "Edit rules", translations = [Translation(MinecraftLocale.ZH_CN, "编辑规则")])
	private val tabs: ObjectList<GTButtonElement> = ObjectArrayList<GTButtonElement>()
	private var section = "predicate"
	private var rule = -1
	private var pending: Supplier<PatternDefinition>? = null
	private var form: RuleForm? = null
	private var layout = fit(Size.of(MultiblockLayout.WIDTH, MultiblockLayout.HEIGHT), false)
	private var symbol = 0.toChar()

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant("require_air", "Require air here", [Translation(MinecraftLocale.ZH_CN, "所选设为必须空气")]),
			Variant("allow_any", "Allow anything here", [Translation(MinecraftLocale.ZH_CN, "所选改为任意")]),
		],
	)
	private var picked: ObjectList<PatternLayoutCell> = ObjectList.of<PatternLayoutCell>()

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant("dirty", "Apply or discard the current input first.", [Translation(MinecraftLocale.ZH_CN, "请先应用或放弃当前输入。")]),
			Variant("stale", "Select the block again in the updated preview.", [Translation(MinecraftLocale.ZH_CN, "请在更新后的预览中重新选择方块。")]),
		],
	)
	private var dirty = false
	private var includesController = false

	init {
		if (modified()) undo.push(source)
		this.validate = validate
		this.close = close
		setAllowHitTest(false)
		addChildren(options, previous, next, status, back, apply)
		for (page in SECTIONS) {
			val tab = action(0, MultiblockLayout.GAP, 50, RuleForm.tr(page), Runnable { showSection(page) })
			addChild(tab)
			tabs.add(tab)
		}
	}

	fun definition(): PatternDefinition = draft

	fun modified(): Boolean = draft !== source

	fun resize(layout: MultiblockLayout) {
		this.layout = layout
		val footer = layout.height
		UITemplate.setBounds<PatternEditor>(this, 0, 0, layout.width, footer + MultiblockLayout.STEP)
		val span = layout.width - MultiblockLayout.GAP
		for (i in tabs.indices) {
			val start: Int = i * span / tabs.size
			val end: Int = (i + 1) * span / tabs.size
			UITemplate.setBounds<GTButtonElement>(
				tabs.get(i),
				MultiblockLayout.GAP + start,
				MultiblockLayout.GAP,
				end - start - MultiblockLayout.GAP,
				MultiblockLayout.ROW,
			)
		}
		UITemplate.setBounds<GTButtonElement>(previous, MultiblockLayout.GAP, footer, 36, MultiblockLayout.ROW)
		UITemplate.setBounds<GTButtonElement>(next, MultiblockLayout.GAP + 40, footer, 36, MultiblockLayout.ROW)
		UITemplate.setBounds<GTLabelElement>(status, 86, footer + 3, layout.previewWidth() - 84, 10)
		val half = (layout.sidebar - MultiblockLayout.GAP) / 2
		UITemplate.setBounds<GTButtonElement>(back, layout.sideX(), footer, half, MultiblockLayout.ROW)
		UITemplate.setBounds<GTButtonElement>(
			apply,
			layout.sideX() + half + MultiblockLayout.GAP,
			footer,
			layout.sidebar - MultiblockLayout.GAP - half,
			MultiblockLayout.ROW,
		)
		form?.arrange() ?: refresh()
	}

	fun actions(menu: PreviewMenu, reveal: Runnable) {
		if (dirty) {
			menu.item(RuleForm.tr("apply"), Runnable { this.apply() })
			menu.item(RuleForm.tr("discard"), Runnable { this.back() })
			return
		}
		val cell = preview.primaryCell()
		if (cell != null) {
			if (preview.hasSelectedVoid(true)) {
				menu.item(
					RuleForm.tr("require_air"),
					Runnable { changeVoids(true, reveal) },
				)
			}
			if (preview.hasSelectedVoid(false)) {
				menu.item(
					RuleForm.tr("allow_any"),
					Runnable { changeVoids(false, reveal) },
				)
			}
			menu.item(
				text("edit"),
				Runnable {
					reveal.run()
					showSection("predicate")
				},
			)
		}
		menu.more(
			RuleForm.tr("edit"),
			Consumer { rules: PreviewMenu? ->
				for (page in SECTIONS) {
					rules!!.item(
						RuleForm.tr(page),
						Runnable {
							reveal.run()
							showSection(page)
						},
					)
				}
			},
		)
		if (!undo.isEmpty()) {
			menu.item(
				RuleForm.tr("undo"),
				Runnable { afterAction(move(undo, redo), reveal) },
			)
		}
		if (!redo.isEmpty()) {
			menu.item(
				RuleForm.tr("redo"),
				Runnable { afterAction(move(redo, undo), reveal) },
			)
		}
	}

	private fun changeVoids(requireAir: Boolean, reveal: Runnable) {
		afterAction(
			apply(
				Supplier {
					val cells: ObjectList<PatternLayoutCell> = selection.get()
					require(!cells.isEmpty()) { RuleForm.tr("stale").string }
					DraftPalette.edit(
						draft,
						cells.first().token[0],
						if (requireAir) DraftPalette.AIR else DraftPalette.ANY,
						cells,
					)
				},
			),
			reveal,
		)
	}

	private fun afterAction(success: Boolean, reveal: Runnable) {
		if (isDisplayed()) return
		if (success) {
			close.run()
		} else {
			val problem = status.getValue()
			reveal.run()
			message(problem, danger())
		}
	}

	private fun showSection(page: String) {
		if (page == "predicate") {
			pick(selection.get())
		} else {
			open(page, -1)
		}
	}

	fun followSelection() {
		if (!dirty && section == "predicate") pick(selection.get())
	}

	fun pick(cells: ObjectList<PatternLayoutCell>) {
		if (dirty) {
			message(RuleForm.tr("dirty"), danger())
			return
		}
		bind(cells)
		open("predicate", -1)
	}

	private fun bind(cells: ObjectList<PatternLayoutCell>) {
		val editable: ObjectArrayList<PatternLayoutCell> = ObjectArrayList<PatternLayoutCell>(cells.size)
		for (cell in cells) {
			val token: Char = cell.token[0]
			if (token != '~' && token != '@') editable.add(cell)
		}
		includesController = cells.size != editable.size
		picked = editable
		if (!picked.isEmpty()) symbol = picked.first().token[0]
	}

	private fun selectSymbol(token: Char) {
		if (dirty) {
			message(RuleForm.tr("dirty"), danger())
			return
		}
		symbol = token
		if (preview.primaryCell() != null) {
			preview.clearSelection()
		} else {
			pick(ObjectList.of<PatternLayoutCell>())
		}
	}

	private fun open(page: String, index: Int) {
		if (dirty) {
			message(RuleForm.tr("dirty"), danger())
			return
		}
		section = page
		if (section != "predicate") bind(ObjectList.of<PatternLayoutCell>())
		rule = index
		options.verticalScroller.setNormalizedValue(0f)
		refresh()
	}

	private fun refresh() {
		dirty = false
		preview.setSelectionLocked(false)
		back.setText(RuleForm.tr("back"))
		previous.setActive(!undo.isEmpty())
		next.setActive(!redo.isEmpty())
		options.begin(layout.sidebar)
		for (i in tabs.indices) selected(tabs.get(i), SECTIONS.get(i) == section)
		val controls = RuleForm(
			options,
			Runnable { this.changed() },
			IntConsumer { index: Int -> open(section, index) },
			Consumer { removal: Supplier<PatternDefinition> -> this.removeRule(removal) },
			Supplier { layout },
		)
		form = controls
		pending = when (section) {
			"predicate" -> {
				if (includesController && picked.isEmpty()) {
					controls.notice(RuleForm.tr("locked"))
					null
				} else {
					PredicateForm.show(
						controls,
						source,
						draft,
						symbol,
						picked,
						Consumer { token: Char? -> this.selectSymbol(token!!) },
					)
				}
			}

			"repeat" -> RepeatForm.show(controls, draft, rule)

			"measure" -> MeasurementForm.show(controls, draft, rule)

			"count" -> CountForm.show(controls, draft, rule)

			"size" -> SizeForm.show(controls, draft, rule)

			"branch" -> ChoiceForm.show(controls, draft, rule)

			"module" -> ModuleForm.show(controls, source, draft, rule)

			else -> throw IllegalStateException(section)
		}
		controls.arrange()
		primary(apply, false, pending != null)
		message(RuleForm.tr(if (includesController && !picked.isEmpty()) "locked" else "pick"), ink())
	}

	private fun changed() {
		if (dirty) return
		dirty = true
		if (section == "predicate") preview.setSelectionLocked(true)
		previous.setActive(false)
		next.setActive(false)
		back.setText(RuleForm.tr("discard"))
		message(RuleForm.tr("dirty"), ink())
	}

	private fun back() {
		if (dirty) {
			refresh()
		} else {
			close.run()
		}
	}

	private fun apply() {
		pending?.let { apply(it) }
	}

	private fun removeRule(removal: Supplier<PatternDefinition>) {
		if (dirty) {
			message(RuleForm.tr("dirty"), danger())
			return
		}
		apply(removal)
	}

	private fun apply(update: Supplier<PatternDefinition>): Boolean {
		try {
			val value = update.get()
			if (value != draft) {
				CountForm.validate(value)
				SizeExpression.validate(value)
				validate.accept(value)
				if (undo.size == 16) undo.removeFirst()
				undo.push(draft)
				redo.clear()
				draft = value
				if (!picked.isEmpty()) bind(selection.get())
				if (update !== pending) rule = -1
			}
		} catch (failure: RuntimeException) {
			error(failure)
			return false
		}
		if (isDisplayed()) {
			refresh()
			message(RuleForm.tr("applied"), success())
		} else {
			form = null
		}
		return true
	}

	private fun move(from: ObjectArrayList<PatternDefinition>, to: ObjectArrayList<PatternDefinition>): Boolean {
		if (dirty || from.isEmpty()) return false
		try {
			validate.accept(from.top())
		} catch (failure: RuntimeException) {
			error(failure)
			return false
		}
		to.push(draft)
		draft = from.pop()
		if (section == "predicate") bind(selection.get())
		rule = -1
		if (isDisplayed()) {
			refresh()
		} else {
			form = null
		}
		return true
	}

	private fun error(failure: RuntimeException) {
		message(
			Component.literal(failure.message ?: failure.toString()),
			danger(),
		)
	}

	private fun message(text: Component, color: Int) {
		status.setValue(text).setTextColor(color)
		status.style.tooltips(text)
	}

	companion object {
		@field:TransVariants(
			keyPrefix = "gtpm.multiblock.editor",
			value = [
				Variant("predicate", "Predicates", [Translation(MinecraftLocale.ZH_CN, "谓词")]),
				Variant("repeat", "Repeat", [Translation(MinecraftLocale.ZH_CN, "重复")]),
				Variant("measure", "Measure", [Translation(MinecraftLocale.ZH_CN, "测量")]),
				Variant("count", "Count", [Translation(MinecraftLocale.ZH_CN, "数量约束")]),
				Variant("size", "Size", [Translation(MinecraftLocale.ZH_CN, "尺寸约束")]),
				Variant("branch", "Branch", [Translation(MinecraftLocale.ZH_CN, "分支")]),
				Variant("module", "Modules", [Translation(MinecraftLocale.ZH_CN, "模块")]),
			],
		)
		private val SECTIONS: ObjectList<String> = ObjectList.of<String>(
			"predicate",
			"repeat",
			"measure",
			"count",
			"size",
			"branch",
			"module",
		)
	}
}
