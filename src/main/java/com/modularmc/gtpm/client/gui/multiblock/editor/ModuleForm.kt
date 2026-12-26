package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternModuleDescriptor
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.face
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftGeometry.nodes
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftModules.change
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftModules.entries

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransPrefix(valuePrefix = "gtpm.multiblock.editor")
internal object ModuleForm {
	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.editor",
		value = [
			Variant("one", "Required", [Translation(MinecraftLocale.ZH_CN, "必选")]),
			Variant("optional", "Optional", [Translation(MinecraftLocale.ZH_CN, "可选")]),
			Variant("chain", "Chain", [Translation(MinecraftLocale.ZH_CN, "链式")]),
			Variant("ordered_choice", "Ordered choice", [Translation(MinecraftLocale.ZH_CN, "顺序选择")]),
		],
	)
	private val KINDS = ObjectList.of<PatternModuleDescriptor.Kind>(*PatternModuleDescriptor.Kind.values())

	@field:Trans(source = "Attachment", translations = [Translation(MinecraftLocale.ZH_CN, "连接方式")])
	private const val KIND = "kind"

	@field:Trans(source = "Host face", translations = [Translation(MinecraftLocale.ZH_CN, "主结构连接面")])
	private const val FACE = "face"

	@field:Trans(source = "Port offset · W / H / D", translations = [Translation(MinecraftLocale.ZH_CN, "端口偏移 · 宽 / 高 / 深")])
	private const val PORT = "port"

	@field:Trans(source = "Relative to the first cell of the selected face. The port follows the face when resized.", translations = [Translation(MinecraftLocale.ZH_CN, "以所选面第一格为原点。尺寸变化时，端口跟随该面移动。")])
	private const val PORT_TIP = "port_tip"

	@field:Trans(source = "Module template", translations = [Translation(MinecraftLocale.ZH_CN, "模块模板")])
	private const val UNIT = "unit"

	@field:Trans(source = "Alternative template", translations = [Translation(MinecraftLocale.ZH_CN, "备选模板")])
	private const val ALTERNATE = "alternate"

	@field:Trans(source = "Current module", translations = [Translation(MinecraftLocale.ZH_CN, "当前模块")])
	private const val TEMPLATE = "template"

	@field:Trans(source = "Min / max chain length", translations = [Translation(MinecraftLocale.ZH_CN, "最短 / 最长链")])
	private const val LENGTH = "length"

	@field:Trans(source = "Chain matching", translations = [Translation(MinecraftLocale.ZH_CN, "链匹配方式")])
	private const val SEARCH = "search"

	@field:Trans(source = "Allow backtracking", translations = [Translation(MinecraftLocale.ZH_CN, "允许回溯")])
	private const val BACKTRACK = "backtrack"

	@field:Trans(source = "Longest first, no backtracking", translations = [Translation(MinecraftLocale.ZH_CN, "优先最长，不回溯")])
	private const val GREEDY = "greedy"

	@field:Trans(source = "Scan at least one block besides the controller.", translations = [Translation(MinecraftLocale.ZH_CN, "请在主机之外至少扫描一个方块。")])
	private const val NO_TEMPLATE = "no_template"

	fun show(form: RuleForm, source: PatternDefinition, draft: PatternDefinition, index: Int): Supplier<PatternDefinition>? {
		val modules = entries(draft)
		val selected = if (index < modules.size) index else -1
		form.target(
			modules.stream().map<String>(Function { item: DraftModules.Attachment -> item.mount.id })
				.collect(ObjectArrayList.toList<String>()),
			selected,
		)
		val current = if (selected < 0) null else modules.get(selected)
		val id = form.field(
			RuleForm.tr("name"),
			if (current == null) "module_" + (modules.size + 1) else current.mount.id,
		)
		id.setActive(current == null)
		val kind = form.choice<PatternModuleDescriptor.Kind>(
			RuleForm.tr(KIND),
			KINDS,
			if (current == null) PatternModuleDescriptor.Kind.OPTIONAL else current.kind,
			Function { value: PatternModuleDescriptor.Kind ->
				RuleForm.tr(
					value.name.lowercase(),
				)
			},
		)
		val face: Selector<PatternDirection> = form.direction(
			RuleForm.tr(FACE),
			if (current == null) PatternDirection.UP else current.mount.face,
		)
		face.style.tooltips(RuleForm.tr(PORT_TIP))
		val port: Supplier<PatternOrigin.Offset> = form.offset(
			RuleForm.tr(PORT),
			if (current == null) PatternOrigin.Offset(0, 0, 0) else current.mount.offset,
		)
		val templates = templates(source, draft)
		if (templates.isEmpty()) {
			form.notice(RuleForm.tr(NO_TEMPLATE))
			return null
		}
		if (current != null) templates.addFirst(Template(RuleForm.tr(TEMPLATE), Supplier { current.body }))
		val unit: Selector<Template> =
			form.choice<Template>(RuleForm.tr(UNIT), templates, templates.first(), Function { it.title })
		val variants = ObjectArrayList<Template>(templates)
		if (current != null && current.alternate != null) {
			variants.addFirst(
				Template(
					RuleForm.tr(ALTERNATE),
					Supplier { current.alternate },
				),
			)
		}
		val other: Selector<Template> = form.choice<Template>(
			RuleForm.tr(ALTERNATE),
			variants,
			if (variants.size > 1 && current == null) variants.get(1) else variants.first(),
			Function { it.title },
		)
		form.visibleWhen(BooleanSupplier { kind.getValue() == PatternModuleDescriptor.Kind.ORDERED_CHOICE })
		val length = current?.length ?: DraftModules.Length(1, 3, true)
		val range = form.bounds(RuleForm.tr(LENGTH), length.minimum, length.maximum, 0, 128)
		form.visibleWhen(BooleanSupplier { kind.getValue() == PatternModuleDescriptor.Kind.CHAIN })
		val search: Selector<Boolean> = form.choice<Boolean>(
			RuleForm.tr(SEARCH),
			ObjectList.of<Boolean>(true, false),
			length.backtrack,
			Function { enabled: Boolean -> RuleForm.tr(if (enabled) BACKTRACK else GREEDY) },
		)
		form.visibleWhen(BooleanSupplier { kind.getValue() == PatternModuleDescriptor.Kind.CHAIN })
		if (current != null) form.removeRule(Supplier { change(draft, selected, null) })
		return Supplier {
			val mount = DraftModules.Mount(RuleForm.identifier(id), face.getValue()!!, port.get())
			val type = kind.getValue()
			var chain: DraftModules.Length? = null
			if (type == PatternModuleDescriptor.Kind.CHAIN) {
				val bounds = range.read(0, 128)
				chain = DraftModules.Length(bounds[0], bounds[1], search.getValue()!!)
			}
			val alternate =
				if (type == PatternModuleDescriptor.Kind.ORDERED_CHOICE) other.getValue()!!.build.get() else null
			val module = DraftModules.Attachment(mount, type!!, unit.getValue()!!.build.get(), chain, alternate)
			change(draft, selected, module)
		}
	}

	@field:Trans(source = "Scanned face · %s", translations = [Translation(MinecraftLocale.ZH_CN, "扫描面 · %s")])
	private const val SURFACE = "surface"

	@field:Trans(source = "Section %s · %s × %s × %s", translations = [Translation(MinecraftLocale.ZH_CN, "区段 %s · %s × %s × %s")])
	private const val SECTION_TEMPLATE = "section_template"

	private fun templates(source: PatternDefinition, draft: PatternDefinition): ObjectList<Template> {
		val values = ObjectArrayList<Template>()
		val symbols = draft.predicates.keys.iterator()
		while (symbols.hasNext()) {
			val symbol = symbols.nextChar()
			if (symbol != '#') {
				values.add(
					Template(
						PredicateForm.label(draft, symbol),
						Supplier { Fixed.fromSlices(arrayOf(symbol.toString())) },
					),
				)
			}
		}
		for (face in PatternDirection.values()) {
			val layer = face(source.body as Fixed, face)
			if (portable(layer)) {
				val label: Component = RuleForm.tr(
					if (face == PatternDirection.BACK) "back_dir" else face.name.lowercase(),
				)
				values.add(Template(RuleForm.tr(SURFACE, label), Supplier { Fixed(layer.layers) }))
			}
		}
		var i = 0
		for (node in nodes(draft)) {
			if (node is Fixed) {
				i++
				if (portable(node)) {
					values.add(
						Template(
							RuleForm.tr(
								SECTION_TEMPLATE,
								i,
								node.width(),
								node.height(),
								node.depth(),
							),
							Supplier { Fixed(node.layers) },
						),
					)
				}
			}
		}
		return values
	}

	private fun portable(section: Fixed): Boolean {
		for (layer in section.layers) {
			for (row in layer) if (row.indexOf('~') >= 0 || row.indexOf('@') >= 0) return false
		}
		return true
	}

	@JvmRecord
	private data class Template(val title: Component, val build: Supplier<PatternNode>)
}
