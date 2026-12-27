package com.modularmc.gtpm.client.gui.multiblock.editor

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternModuleDescriptor.Kind
import com.modularmc.gtpm.api.multiblock.pattern.model.*
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternFragment.Port
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Assembly
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin.Offset
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternModule
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternModuleSlot
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternModuleSlot.*
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternPortBoundary
import com.modularmc.gtpm.api.multiblock.pattern.model.module.PatternPortBoundary.Side

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** One host with face-relative ports. Local tokens refer to the palette of the scanned structure. */
internal object DraftModules {
	private const val HOST = "host"
	private val zero = Offset(0, 0, 0)

	@JvmRecord
	data class Mount(val id: String, val face: PatternDirection, val offset: Offset)

	@JvmRecord
	data class Length(val minimum: Int, val maximum: Int, val backtrack: Boolean)

	@JvmRecord
	data class Attachment(val mount: Mount, val kind: Kind, val body: PatternNode, val length: Length?, val alternate: PatternNode?)

	@JvmStatic
	fun entries(draft: PatternDefinition): ObjectList<Attachment> {
		val assembly = draft.body as? Assembly ?: return ObjectList.of()
		val host = draft.fragments.getValue(HOST)
		fun body(module: PatternModule) = draft.fragments.getValue(module.fragment).body
		return assembly.slots.mapTo(ObjectArrayList()) { slot: PatternModuleSlot ->
			val [offset, direction] = host.ports.getValue(slot.hostPort)
			val mount = Mount(slot.id, direction, offset)
			when (slot) {
				is One -> Attachment(mount, Kind.ONE, body(slot.module), null, null)
				is Optional -> Attachment(mount, Kind.OPTIONAL, body(slot.module), null, null)
				is Chain -> Attachment(mount, Kind.CHAIN, body(slot.module), Length(slot.minimum, slot.maximum, slot.backtrack), null)
				is OrderedChoice -> Attachment(mount, Kind.ORDERED_CHOICE, body(slot.alternatives.first().module), null, body(slot.alternatives.last().module))
			}
		}
	}

	@JvmStatic
	fun change(draft: PatternDefinition, index: Int, value: Attachment?): PatternDefinition {
		val modules = ObjectArrayList(entries(draft))
		if (value == null) {
			modules.removeAt(index)
		} else if (index < 0) {
			modules.add(value)
		} else {
			modules[index] = value
		}
		return assemble(draft, modules)
	}

	fun rebind(draft: PatternDefinition): PatternDefinition = if (draft.body is Assembly) assemble(draft, entries(draft)) else draft

	private fun assemble(draft: PatternDefinition, modules: ObjectList<Attachment>): PatternDefinition {
		val root = if (draft.body is Assembly) draft.fragments.getValue(HOST).body else draft.body
		if (modules.isEmpty()) return draft.copy(body = root, fragments = Object2ObjectMaps.emptyMap())

		val parameters = Object2ObjectLinkedOpenHashMap<String, PatternParameter>()
		val bindings = Object2ObjectLinkedOpenHashMap<String, PatternBinding>()
		fun token(symbol: Char) {
			val key = symbol.toString()
			require(key !in draft.parameters) { RuleForm.tr("duplicate", key).string }
			parameters[key] = PatternParameter.Token()
			bindings[key] = PatternBinding.Token(key)
		}
		token('~')
		val palette = draft.predicates.keys.iterator()
		while (palette.hasNext()) token(palette.nextChar())

		val fragments = Object2ObjectLinkedOpenHashMap<String, PatternFragment>()
		val ports = Object2ObjectLinkedOpenHashMap<String, Port>()
		val slots = ObjectArrayList<PatternModuleSlot>()
		fragments[HOST] = PatternFragment(parameters, Object2ObjectMaps.emptyMap(), ports, root)
		for ([mount, kind, body, length, alternate] in modules) {
			val [id, face, offset] = mount
			require(id !in ports) { RuleForm.tr("duplicate", id).string }
			ports[id] = port(face, offset)
			fun module(key: String, shape: PatternNode): PatternModule {
				val local = Object2ObjectLinkedOpenHashMap<String, Port>()
				local["in"] = port(PatternDirection.entries[face.ordinal xor 1], zero)
				if (kind == Kind.CHAIN) local["out"] = port(face, zero)
				// A unit binds only its own symbols. The host supplies the whole palette to every attachment.
				val inputs = Object2ObjectLinkedOpenHashMap<String, PatternParameter>()
				val arguments = Object2ObjectLinkedOpenHashMap<String, PatternBinding>()
				val symbols = DraftGeometry.symbols(shape).iterator()
				while (symbols.hasNext()) {
					val name = symbols.nextChar().toString()
					val parameter = parameters[name] ?: continue
					inputs[name] = parameter
					arguments[name] = bindings.getValue(name)
				}
				fragments[key] = PatternFragment(inputs, Object2ObjectMaps.emptyMap(), local, shape)
				return PatternModule(key, "in", if (kind == Kind.CHAIN) "out" else "", arguments)
			}
			val unit = module("unit.$id", body)
			slots.add(
				when (kind) {
					Kind.ONE -> One(id, id, unit)

					Kind.OPTIONAL -> Optional(id, id, unit)

					Kind.CHAIN -> {
						requireNotNull(length)
						Chain(id, id, unit, length.minimum, length.maximum, length.backtrack)
					}

					Kind.ORDERED_CHOICE -> {
						require(alternate != null && alternate != body) { RuleForm.tr("duplicate_variant").string }
						val other = module("alternate.$id", alternate)
						OrderedChoice(id, id, ObjectList.of(OrderedChoice.Alternative("base", unit), OrderedChoice.Alternative("alternate", other)))
					}
				},
			)
		}
		return draft.copy(fragments = fragments, body = Assembly(PatternNode.Fragment(HOST, bindings), slots))
	}

	private fun port(face: PatternDirection, point: Offset): Port {
		val side = if (face.ordinal % 2 == 0) Side.AFTER else Side.BEFORE
		return Port(point, face, boundary = PatternPortBoundary(PatternAxis.of(face), side))
	}
}
