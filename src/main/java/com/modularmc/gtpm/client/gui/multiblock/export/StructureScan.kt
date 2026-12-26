package com.modularmc.gtpm.client.gui.multiblock.export

import com.modularmc.gtpm.api.block.MetaMachineBlock
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.RelativeOffset
import com.modularmc.gtpm.api.multiblock.StructureDir
import com.modularmc.gtpm.api.multiblock.pattern.model.*
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternAxes.Companion.defaults
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin.Companion.controller
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftPalette.symbol
import com.modularmc.gtpm.common.item.behavior.StructureExporterBehavior
import com.modularmc.gtpm.data.pattern.StructurePatternKey.Companion.main

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.BlockPos.MutableBlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.Property
import net.minecraft.world.phys.AABB

import it.unimi.dsi.fastutil.chars.Char2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.*

/** A client-thread snapshot of loaded block states. Inventories and block entity data never enter the pattern. */
@JvmRecord
internal data class StructureScan(
	val owner: MultiblockMachineDefinition,
	val origin: BlockPos,
	val definition: PatternDefinition,
	val front: Direction,
	val up: Direction,
	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.scan",
		value = [
			Variant(
				id = "dimension",
				source = "Select both corners in the current dimension.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请在当前维度选择两个角点。")],
			), Variant(
				id = "unloaded",
				source = "Move closer. Some chunks in the selection are not loaded.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "部分选区尚未加载，请靠近后重试。")],
			), Variant(
				id = "limit",
				source = "Select at most %s cells, up to %s along each axis.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最多选取 %s 格，单边不超过 %s 格。")],
			), Variant(
				id = "missing",
				source = "Include a multiblock controller in the selection.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选区内需要一台多方块主机。")],
			), Variant(
				id = "multiple",
				source = "Several controllers found. Right-click the intended controller, then select Scan.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "找到多台主机。右键目标主机后切换到选区扫描。")],
			), Variant(
				id = "states",
				source = "Too many different block states. Select a smaller area.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块状态种类过多，请缩小选区。")],
			),
		],
	)
	val blocks: Int,
) {
	companion object {
		const val MAX_CELLS: Int = 65536
		private const val MAX_SIDE = 128
		private val AXES = StructureDir(
			RelativeDirection.LEFT,
			RelativeDirection.UP,
			RelativeDirection.FRONT,
		)

		fun capture(level: Level, selection: StructureExporterBehavior.Selection): StructureScan {
			val a = selection.first
			val b = selection.second
			if (a == null || b == null || (level.dimension().location() != selection.dimension)) {
				throw invalid("dimension")
			}
			val min = BlockPos.min(a, b)
			val max = BlockPos.max(a, b)
			if (!level.isInWorldBounds(min) || !level.isInWorldBounds(max)) throw invalid("unloaded")
			val size = max.subtract(min).offset(1, 1, 1)
			if (size.x > MAX_SIDE || size.y > MAX_SIDE || size.z > MAX_SIDE || size.x * size.y * size.z > MAX_CELLS) {
				throw invalid(
					"limit",
					MAX_CELLS,
					MAX_SIDE,
				)
			}
			for (x in (min.x shr 4)..(max.x shr 4)) {
				for (z in (min.z shr 4)..(max.z shr 4)) {
					if (!level.hasChunk(x, z)) throw invalid("unloaded")
				}
			}
			val machine: MultiblockControllerMachine = controller(level, min, max, selection.controller)
			val owner = machine.definition
			val origin = machine.blockPos.immutable()
			val front = if (machine.hasFrontFacing()) machine.getFrontFacing() else Direction.SOUTH
			val up = machine.getUpwardsFacing()
			val width = RelativeOffset(1, 0, 0, AXES, front, up, false).toBlockPos()
			val height = RelativeOffset(0, 1, 0, AXES, front, up, false).toBlockPos()
			val depth = RelativeOffset(0, 0, 1, AXES, front, up, false).toBlockPos()

			// Project both corners into the same local basis the matcher uses, including vertical controllers.
			val p: BlockPos = project(min.subtract(origin), width, height, depth)
			val q: BlockPos = project(max.subtract(origin), width, height, depth)
			val start = BlockPos.min(p, q)
			val end = BlockPos.max(p, q)
			val symbols = Reference2CharOpenHashMap<BlockState>()
			val predicates = Char2ObjectLinkedOpenHashMap<PatternPredicateDefinition>()
			val slices = ObjectArrayList<ObjectList<String>>()
			var blocks = 0
			val pos = MutableBlockPos()
			for (z in start.z..end.z) {
				val rows = ObjectArrayList<String>()
				for (y in start.y..end.y) {
					val row = StringBuilder(end.x - start.x + 1)
					for (x in start.x..end.x) {
						pos.set(
							origin.x + width.x * x + height.x * y + depth.x * z,
							origin.y + width.y * x + height.y * y + depth.y * z,
							origin.z + width.z * x + height.z * y + depth.z * z,
						)
						val state = level.getBlockState(pos)
						if (state.isAir()) {
							// The built-in space is unrestricted. Only explicitly reserved voids use '#'.
							row.append(' ')
						} else if (pos.equals(origin)) {
							row.append('~')
							blocks++
						} else {
							var token = symbols.getChar(state)
							if (token.code == 0) {
								token = symbol(symbols.size)
								symbols.put(state, token)
								predicates.put(token, predicate(state))
							}
							row.append(token)
							blocks++
						}
					}
					rows.add(row.toString())
				}
				slices.add(rows)
			}
			val pattern = PatternDefinition(
				main(owner.id),
				defaults(),
				PatternOrientation(owner.isAllowFlip(), owner.isAllowExtendedFacing()),
				controller(),
				Object2ObjectMaps.emptyMap<String, PatternParameter>(),
				Object2ObjectMaps.emptyMap<String, PatternFragment>(),
				predicates,
				Fixed(slices),
				ObjectList.of<PatternConstraint>(),
			)
			return StructureScan(owner, origin, pattern, front, up, blocks)
		}

		private fun controller(level: Level, min: BlockPos, max: BlockPos, marked: BlockPos?): MultiblockControllerMachine {
			if (marked != null && AABB.encapsulatingFullBlocks(min, max).contains(marked.center)) {
				val explicit = MetaMachine.getMachine(level, marked)
				if (explicit is MultiblockControllerMachine) return explicit
			}
			var selected: MultiblockControllerMachine? = null
			for (pos in BlockPos.betweenClosed(min, max)) {
				if (level.getBlockState(pos).block !is MetaMachineBlock) continue
				val candidate = MetaMachine.getMachine(level, pos) as? MultiblockControllerMachine ?: continue
				if (selected != null) throw invalid("multiple")
				selected = candidate
			}
			if (selected == null) throw invalid("missing")
			return selected
		}

		fun project(v: BlockPos, x: BlockPos, y: BlockPos, z: BlockPos): BlockPos = BlockPos(dot(v, x), dot(v, y), dot(v, z))

		private fun dot(a: BlockPos, b: BlockPos): Int = a.x * b.x + a.y * b.y + a.z * b.z

		private fun predicate(state: BlockState): PatternPredicateDefinition {
			val id = BuiltInRegistries.BLOCK.getKey(state.block).toString()
			if (state.getProperties().isEmpty()) {
				return PatternPredicateDefinition(
					"gtpm:block",
					"",
					Object2ObjectMaps.singleton<String, Any>("ids", id),
					ObjectList.of<String>(),
				)
			}
			val props = Object2ObjectLinkedOpenHashMap<String, String>()
			for (property in state.getProperties()) {
				props.put(
					property.name,
					propertyName(state, property),
				)
			}
			val data = Object2ObjectLinkedOpenHashMap<String, Any>()
			data.put("block", id)
			data.put("properties", props)
			return PatternPredicateDefinition("gtpm:block_state", "", data, ObjectList.of<String>())
		}

		private fun <T : Comparable<T>> propertyName(state: BlockState, property: Property<T>): String = property.getName(state.getValue(property))

		private fun invalid(key: String, vararg args: Any): IllegalArgumentException = IllegalArgumentException(Component.translatable("gtpm.multiblock.scan." + key, *args).string)
	}
}
