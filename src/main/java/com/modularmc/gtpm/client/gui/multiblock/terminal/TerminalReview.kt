package com.modularmc.gtpm.client.gui.multiblock.terminal

import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.danger
import com.modularmc.gtpm.common.item.behavior.TerminalBehavior

import net.minecraft.network.chat.Component
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap

internal fun terminal(key: String, vararg values: Any): Component = Component.translatable("gtpm.multiblock.autobuild.terminal.$key", *values)

/** Summarize a single server snapshot once. Controls never read the potentially stale client world. */
internal class TerminalReview(val plan: StructurePreview, state: TerminalBehavior) {
	private class Group(val from: BlockState, val to: BlockState, var count: Int = 0)

	private val groups = Object2ObjectLinkedOpenHashMap<String, Group>()
	private var fills = 0
	private var changes = 0
	private var skipped = 0
	private var removals = 0
	val missing = plan.materials.sumOf { it.missing }
	val required = plan.materials.sumOf { it.required }
	val hasWork get() = fills + changes + removals > 0

	init {
		for (cell in plan.cells) {
			val part = cell.representative()
			val old = part.installed
			when (part.action) {
				CellAction.PLACE -> if (old == null) fills++ else changes++
				CellAction.UPDATE_DIRECTION, CellAction.CLEAR_FOR_AIR -> changes++
				CellAction.DEMOLISH_CANDIDATE -> removals++
				CellAction.SKIP -> skipped++
				else -> continue
			}
			if (old == null || state.area.isNotEmpty() && cell.relativePos !in state.area) continue
			val key = BuildScope.group(old, part.targetState)
			if (part.action == CellAction.SKIP && key !in state.retained) continue
			groups.getOrPut(key) { Group(old, part.targetState) }.count++
		}
	}

	fun summary(demolish: Boolean): Component = when {
		demolish -> terminal("targets", removals)
		missing > 0 -> terminal("materials", required, missing)
		!hasWork && skipped == 0 -> terminal("no_changes")
		else -> terminal("added", fills, changes, skipped)
	}

	fun showGroups(options: MultiblockOptions, state: TerminalBehavior, change: () -> Unit) {
		for ((key, group) in groups) {
			val label = group.from.block.name.copy()
			if (group.from !== group.to) label.append(" → ").append(if (group.to.isAir) Component.translatable("block.minecraft.air") else group.to.block.name)
			label.append(" × ${group.count}")
			options.toggle(label, key !in state.retained) {
				if (!state.retained.remove(key)) state.retained.add(key)
				change()
			}
		}
	}

	fun stock(options: MultiblockOptions) {
		for (material in plan.materials) {
			val stack = material.displayStack()
			val amount = if (material.unlimited) "∞" else (material.required - material.missing).toString()
			val demand = terminal("demand", material.required, amount, material.missing)
			val label = options.caption(stack.hoverName.copy().append("  $amount / ${material.required}"))
			if (material.missing > 0) label.setTextColor(danger())
			label.style.tooltips(stack.hoverName, demand)
		}
	}
}
