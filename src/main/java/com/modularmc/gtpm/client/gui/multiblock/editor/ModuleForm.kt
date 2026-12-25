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
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.*
import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.Supplier

@TransVariants(
	keyPrefix = "gtpm.multiblock.editor",
	value = [
		Variant(
			id = "module",
			source = "Modules",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "模块")],
		), Variant(
			id = "kind",
			source = "Attachment",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "连接方式")],
		), Variant(
			id = "one",
			source = "Required",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "必选")],
		), Variant(
			id = "optional",
			source = "Optional",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可选")],
		), Variant(
			id = "chain",
			source = "Chain",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "链式")],
		), Variant(
			id = "ordered_choice",
			source = "Ordered choice",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "顺序选择")],
		), Variant(
			id = "face",
			source = "Host face",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "主结构连接面")],
		), Variant(
			id = "port",
			source = "Port offset · W / H / D",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "端口偏移 · 宽 / 高 / 深")],
		), Variant(
			id = "port_tip",
			source = "Relative to the first cell of the selected face. The port follows the face when resized.",
			translations = [
				Translation(
					locale = MinecraftLocale.ZH_CN,
					text = "以所选面第一格为原点。尺寸变化时，端口跟随该面移动。",
				),
			],
		), Variant(
			id = "unit",
			source = "Module template",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "模块模板")],
		), Variant(
			id = "alternate",
			source = "Alternative template",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "备选模板")],
		), Variant(
			id = "surface",
			source = "Scanned face · %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "扫描面 · %s")],
		), Variant(
			id = "template",
			source = "Current module",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "当前模块")],
		), Variant(
			id = "section_template",
			source = "Section %s · %s × %s × %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "区段 %s · %s × %s × %s")],
		), Variant(
			id = "length",
			source = "Min / max chain length",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最短 / 最长链")],
		), Variant(
			id = "search",
			source = "Chain matching",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "链匹配方式")],
		), Variant(
			id = "backtrack",
			source = "Allow backtracking",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "允许回溯")],
		), Variant(
			id = "greedy",
			source = "Longest first, no backtracking",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "优先最长，不回溯")],
		), Variant(
			id = "overlap",
			source = "Module overlap at %s, %s, %s.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "模块在 %s, %s, %s 处与其他方块重叠。")],
		), Variant(
			id = "no_template",
			source = "Scan at least one block besides the controller.",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请在主机之外至少扫描一个方块。")],
		),
	],
)
internal object ModuleForm {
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
			RuleForm.tr("kind"),
			ObjectList.of<PatternModuleDescriptor.Kind>(*PatternModuleDescriptor.Kind.values()),
			if (current == null) PatternModuleDescriptor.Kind.OPTIONAL else current.kind,
			Function { value: PatternModuleDescriptor.Kind ->
				RuleForm.tr(
					value.name.lowercase(),
				)
			},
		)
		val face: Selector<PatternDirection> = form.direction(
			RuleForm.tr("face"),
			if (current == null) PatternDirection.UP else current.mount.face,
		)
		face.style.tooltips(RuleForm.tr("port_tip"))
		val port: Supplier<PatternOrigin.Offset> = form.offset(
			RuleForm.tr("port"),
			if (current == null) PatternOrigin.Offset(0, 0, 0) else current.mount.offset,
		)
		val templates = templates(source, draft)
		if (templates.isEmpty()) {
			form.notice(RuleForm.tr("no_template"))
			return null
		}
		if (current != null) templates.addFirst(Template(RuleForm.tr("template"), Supplier { current.body }))
		val unit: Selector<Template> =
			form.choice<Template>(RuleForm.tr("unit"), templates, templates.first(), Function { it.title })
		val variants = ObjectArrayList<Template>(templates)
		if (current != null && current.alternate != null) {
			variants.addFirst(
				Template(
					RuleForm.tr("alternate"),
					Supplier { current.alternate },
				),
			)
		}
		val other: Selector<Template> = form.choice<Template>(
			RuleForm.tr("alternate"),
			variants,
			if (variants.size > 1 && current == null) variants.get(1) else variants.first(),
			Function { it.title },
		)
		form.visibleWhen(BooleanSupplier { kind.getValue() == PatternModuleDescriptor.Kind.ORDERED_CHOICE })
		val length = current?.length ?: DraftModules.Length(1, 3, true)
		val range = form.bounds(RuleForm.tr("length"), length.minimum, length.maximum)
		form.visibleWhen(BooleanSupplier { kind.getValue() == PatternModuleDescriptor.Kind.CHAIN })
		val search: Selector<Boolean> = form.choice<Boolean>(
			RuleForm.tr("search"),
			ObjectList.of<Boolean>(true, false),
			length.backtrack,
			Function { enabled: Boolean -> RuleForm.tr(if (enabled) "backtrack" else "greedy") },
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
				values.add(Template(RuleForm.tr("surface", label), Supplier { Fixed(layer.layers) }))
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
								"section_template",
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
