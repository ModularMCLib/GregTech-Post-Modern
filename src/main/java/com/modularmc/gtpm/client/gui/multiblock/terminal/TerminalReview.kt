package com.modularmc.gtpm.client.gui.multiblock.terminal

import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.GAP
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.ROW
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.STEP
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.danger
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.common.item.behavior.TerminalBehavior

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap

internal fun terminal(key: String, vararg values: Any): Component = Component.translatable("gtpm.multiblock.autobuild.terminal.$key", *values)

/** Use the same classification for the whole plan and a single visible layer. */
internal class ActionCounts {
	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.added", source = "Fill %s · Replace %s · Skip %s", translations = [Translation(MinecraftLocale.ZH_CN, "补 %s · 换 %s · 跳过 %s")])
	private var fills = 0
	private var changes = 0

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.no_changes", source = "No changes", translations = [Translation(MinecraftLocale.ZH_CN, "无需更改")])
	private var skipped = 0

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.targets", source = "Remove %s blocks", translations = [Translation(MinecraftLocale.ZH_CN, "待拆 %s 个方块")])
	private var removals = 0
	val hasWork get() = fills + changes + removals > 0

	fun add(part: ResolvedStructure.Contribution) {
		when (part.action) {
			CellAction.PLACE -> if (part.installed == null) fills++ else changes++
			CellAction.UPDATE_DIRECTION, CellAction.CLEAR_FOR_AIR -> changes++
			CellAction.DEMOLISH_CANDIDATE -> removals++
			CellAction.SKIP -> skipped++
			else -> Unit
		}
	}

	fun summary(demolish: Boolean = removals > 0): Component = when {
		demolish -> terminal("targets", removals)
		!hasWork && skipped == 0 -> terminal("no_changes")
		else -> terminal("added", fills, changes, skipped)
	}
}

/** Summarize a single server snapshot once. Controls never read the potentially stale client world. */
internal class TerminalReview(val plan: ResolvedStructure, state: TerminalBehavior) {
	private class Group(val from: BlockState, val to: BlockState, var count: Int = 0)

	private val groups = Object2ObjectLinkedOpenHashMap<String, Group>()

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild.terminal",
		value = [
			Variant("materials", "Need %s · Short %s", [Translation(MinecraftLocale.ZH_CN, "需 %s · 缺 %s")]),
			Variant("items", "%s × %s", [Translation(MinecraftLocale.ZH_CN, "%s × %s")]),
		],
	)
	private val totals = Reference2IntOpenHashMap<Block>()
	private val counts = ActionCounts()

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.protect", source = "Protected", translations = [Translation(MinecraftLocale.ZH_CN, "已保护")])
	private var protectedCount = 0
	val missing = plan.materials.sumOf { it.missing }

	@field:Trans(key = "gtpm.multiblock.autobuild.terminal.demand", source = "%s needed · %s available · %s missing", translations = [Translation(MinecraftLocale.ZH_CN, "需要 %s · 可用 %s · 缺 %s")])
	val required = plan.materials.sumOf { it.required }
	val hasWork get() = counts.hasWork

	init {
		for (cell in plan.cells) {
			val part = cell.representative()
			val old = part.installed
			totals.addTo(part.targetState.block, 1)
			if (state.area.isNotEmpty() && cell.relativePos !in state.area) continue
			counts.add(part)
			if (old == null || part.action == CellAction.KEEP || part.action == CellAction.CONTROLLER ||
				part.action == CellAction.IGNORE_ANY
			) {
				continue
			}
			if (state.replaceMode && part.action == CellAction.SKIP && old.hasBlockEntity()) {
				protectedCount++
				continue
			}
			val key = BuildScope.group(old, part.targetState)
			if (part.action == CellAction.SKIP && key !in state.retained) continue
			groups.getOrPut(key) { Group(old, part.targetState) }.count++
		}
	}

	fun count(block: Block): Int = totals.getInt(block)

	fun summary(demolish: Boolean): Component = if (missing > 0) terminal("materials", required, missing) else counts.summary(demolish)

	fun showGroups(options: MultiblockOptions, state: TerminalBehavior, change: () -> Unit) {
		if (protectedCount > 0) options.caption(terminal("protect").copy().append(" × $protectedCount"))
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

	fun stock(options: MultiblockOptions, height: Int? = null) {
		if (plan.materials.isEmpty()) {
			if (height == null) options.caption(counts.summary())
			return
		}
		val available = height?.let { options.remainingHeight(it) - 12 }
		if (available != null && available < STEP) return
		val compact = available != null && available / (STEP + GAP) < plan.materials.size
		val columns = if (compact) maxOf(1, options.rowWidth() / 64) else 1
		val width = options.rowWidth() / columns
		options.caption(terminal("stock").copy().append("  ·  ").append(terminal("materials", required, missing)))
		var top = 0
		for ((index, material) in plan.materials.withIndex()) {
			val column = index % columns
			if (column == 0) top = options.nextRow(if (compact) ROW else STEP)
			val x = column * width
			val stack = material.displayStack()
			val amount = if (material.unlimited) "∞" else material.available.toString()
			val demand = terminal("demand", material.required, amount, material.missing)
			val icon = GTImageElement(x, top + (if (compact) 0 else 2), ROW, ROW, ItemStackTexture(stack.copyWithCount(1)))
			val counts = Component.literal("$amount / ${material.required}")
			if (!compact) {
				val name = label(x + STEP, top, width - STEP, stack.hoverName).setFontSize(8f)
				name.style.tooltips(stack.hoverName, demand)
				options.addScrollViewChild(name)
				if (material.missing > 0) counts.append("   −${material.missing}")
			}
			val line = label(x + STEP, top + (if (compact) 3 else 10), width - STEP, counts).setFontSize(8f)
			if (material.missing > 0) line.setTextColor(danger())
			icon.style.tooltips(stack.hoverName, demand)
			line.style.tooltips(stack.hoverName, demand)
			options.addScrollViewChild(icon)
			options.addScrollViewChild(line)
		}
	}
}
