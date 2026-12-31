package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.data.RotationState
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHelper
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolder
import com.modularmc.gtpm.api.item.component.IItemUIFactory
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.BatchExecutor
import com.modularmc.gtpm.api.machine.multiblock.ConstructionQueue
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest
import com.modularmc.gtpm.api.multiblock.autobuild.batch.*
import com.modularmc.gtpm.api.multiblock.autobuild.bindSources
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.registry.GTRegistries
import com.modularmc.gtpm.api.sync_system.annotations.*
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.managed.SyncItem
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.terminal.TerminalDefinitionPage
import com.modularmc.gtpm.client.gui.multiblock.terminal.TerminalPage
import com.modularmc.gtpm.common.team.machine.allowed
import com.modularmc.gtpm.common.team.machine.canBreak
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.modularmc.mmclutils.api.collection.map.enums.Enum2IntMap
import com.modularmc.registrate.localization.annotation.EnUS
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN
import com.modularmc.registrate.localization.annotation.ZhCN

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.*

@TransPrefix(valuePrefix = "gtpm.multiblock.autobuild")
class TerminalBehavior(stack: ItemStack = ItemStack.EMPTY, registries: RegistryAccess = RegistryAccess.EMPTY) :
	ItemSyncHolder(stack, registries),
	IItemUIFactory,
	SyncItem {
	@field:VariantEnUS("terminal.bound", "Bound to %s at %s.")
	@field:VariantZhCN("terminal.bound", "已绑定至 %s，坐标：%s。")
	@SaveField
	var position: BlockPos = BlockPos.ZERO
		private set

	@SaveField var dimension: ResourceLocation = Level.OVERWORLD.location()
		private set

	@field:VariantEnUS("terminal.cleared", "Terminal binding cleared.")
	@field:VariantZhCN("terminal.cleared", "已清除终端绑定。")
	@SaveField
	internal var worldBound = false
		private set

	@field:VariantEnUS("terminal.controller_item_missing", "Keep one controller item in your inventory before placing the whole structure.")
	@field:VariantZhCN("terminal.controller_item_missing", "整体放置前，请在物品栏中准备一个主机方块。")
	@SaveField
	private var definitionId: ResourceLocation? = null

	@SaveField
	@SyncToClient
	private var planOwner: ResourceLocation? = null

	internal val canReusePlan get() = worldBound && planOwner == definitionId

	@field:VariantEnUS("terminal.preset", "Save plan")
	@field:VariantZhCN("terminal.preset", "保存方案")
	@field:VariantEnUS("terminal.saved", "Plan saved. Use the build menu on a matching controller to fill gaps.")
	@field:VariantZhCN("terminal.saved", "方案已保存。绑定同种主机后，可在预览右键菜单中按方案补齐。")
	@field:VariantEnUS("terminal.reuse", "Fill from saved plan")
	@field:VariantZhCN("terminal.reuse", "按已保存方案补齐")
	@SaveField
	private val savedPlan: ObjectList<StructureRequest> = ObjectArrayList()

	@SaveField private val savedHatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField private val placementTiers: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField private val placementHatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField private var savedCasings = true

	@SaveField private var savedWireless = false

	@SaveField
	@SyncBoth
	internal var placementFront = Direction.NORTH

	@SaveField @SyncBoth
	internal var placementUp = BatchPlanner.CANONICAL_UP

	@field:VariantEnUS("terminal.swap", "Replace")
	@field:VariantZhCN("terminal.swap", "替换")
	@field:VariantEnUS("terminal.keep", "Keep")
	@field:VariantZhCN("terminal.keep", "保留")
	@SaveField
	@SyncBoth
	internal var replaceMode = false

	@SaveField
	@SyncBoth
	internal var mode = StructureOperation.BUILD

	@SaveField @SyncBoth
	internal val retained: ObjectSet<String> = ObjectLinkedOpenHashSet()

	@SaveField @SyncBoth
	internal val area: ObjectSet<BlockPos> = ObjectLinkedOpenHashSet()

	@SaveField @SyncBoth
	internal var noHatchMode = true

	@SaveField @SyncBoth
	internal var flipMode = false

	@field:VariantEnUS("terminal.me", "ME supply")
	@field:VariantZhCN("terminal.me", "ME 取料")
	@SaveField
	@SyncBoth
	internal var wireless = false

	@field:VariantEnUS("terminal.favorite", "Default next time")
	@field:VariantZhCN("terminal.favorite", "收藏为下次默认")
	@field:VariantEnUS("terminal.unfavorite", "Clear default")
	@field:VariantZhCN("terminal.unfavorite", "取消收藏")
	@SaveField
	@SyncBoth
	internal val favorites: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@field:VariantEnUS("terminal.hatch_pick", "Assign hatches · %s")
	@field:VariantZhCN("terminal.hatch_pick", "指定仓室 · %s 格")
	@field:VariantEnUS("terminal.hatch_reset", "Auto-select · %s")
	@field:VariantZhCN("terminal.hatch_reset", "恢复自动选仓 · %s 格")
	@field:VariantEnUS("terminal.ports", "Hatch selection")
	@field:VariantZhCN("terminal.ports", "仓室选材")
	@SyncBoth
	internal val hatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SyncBoth
	internal val tierChoices: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField
	@SyncBoth
	internal val dimensions: Reference2IntMap<PatternAxis> = Enum2IntMap(PatternAxis::class.java)

	@SaveField @SyncBoth
	internal val choices: Object2ObjectMap<String, String> = Object2ObjectLinkedOpenHashMap()

	@SaveField
	@SyncBoth
	internal val selectedStructures: ObjectSet<String> = ObjectLinkedOpenHashSet(ObjectList.of(MultiblockControllerMachine.DEFAULT_STRUCTURE))

	@field:VariantEnUS("terminal.choose", "Choose blocks")
	@field:VariantZhCN("terminal.choose", "选材")
	internal val gradeOptions = Object2ObjectLinkedOpenHashMap<String, Object2ObjectMap<String, ObjectList<ResourceLocation>>>()

	@SyncToClient internal val structures: Object2ObjectMap<String, StructureRequest> = Object2ObjectLinkedOpenHashMap()

	@SyncToClient internal val included: ObjectSet<String> = ObjectLinkedOpenHashSet()

	@SyncToClient
	internal var preview: ResolvedStructure? = null

	@field:TransPrefix(valuePrefix = "status")
	@field:VariantEnUS("failed", "Failed")
	@field:VariantZhCN("failed", "失败")
	@field:VariantEnUS("partial_success", "Partially successful")
	@field:VariantZhCN("partial_success", "部分成功")
	@field:VariantEnUS("success", "Successful")
	@field:VariantZhCN("success", "成功")
	@SyncToClient
	internal var status: BatchStatus? = null

	@field:VariantEnUS("invalid_legacy_options", "The legacy auto-build options are invalid.")
	@field:VariantZhCN("invalid_legacy_options", "旧版自动搭建选项无效。")
	@field:VariantEnUS("invalid_tier", "Invalid tier %2\$d for category %1\$s.")
	@field:VariantZhCN("invalid_tier", "类别 %1\$s 的等级 %2\$d 无效。")
	@field:VariantEnUS("unknown_tier_category", "Unknown tier block category: %s.")
	@field:VariantZhCN("unknown_tier_category", "未知等级方块类别：%s。")
	@field:VariantEnUS("invalid_repeat", "Invalid repeat count: %d.")
	@field:VariantZhCN("invalid_repeat", "无效重复次数：%d。")
	@field:VariantEnUS("pattern_unavailable", "Multiblock structure pattern is not available: %s.")
	@field:VariantZhCN("pattern_unavailable", "多方块结构样式不可用：%s。")
	@field:VariantEnUS("pattern_reloaded_incompatible", "The multiblock pattern changed incompatibly. Reopen the terminal.")
	@field:VariantZhCN("pattern_reloaded_incompatible", "多方块结构样式发生了不兼容变更，请重新打开终端。")
	@field:VariantEnUS("execution_failed", "Automatic building failed; the bound terminal session was closed.")
	@field:VariantZhCN("execution_failed", "自动搭建失败，已关闭绑定的终端会话。")
	@field:VariantEnUS("failed", "Auto-build failed.")
	@field:VariantZhCN("failed", "自动搭建失败。")
	@field:VariantEnUS("execution_result", "Auto-build %s: %s placed, %s removed")
	@field:VariantZhCN("execution_result", "自动搭建%s：放置%s，拆除%s")
	@field:VariantEnUS("success", "Auto-build completed: placed %d, removed %d, stages %d.")
	@field:VariantZhCN("success", "自动搭建完成：放置 %d，拆除 %d，阶段 %d。")
	@field:VariantEnUS("player_inventory_unavailable", "The player's inventory is unavailable.")
	@field:VariantZhCN("player_inventory_unavailable", "玩家物品栏不可用。")
	@SyncToClient
	internal var firstProblem: Component? = null

	@SyncToClient
	internal var placed = 0

	@SyncToClient internal var removed = 0

	@SyncToClient internal var building = false

	@SyncToServer internal var settingsRevision = 0

	@SyncToClient internal var acceptedRevision = 0
	internal var refreshUI = false

	private var openedController: MultiblockControllerMachine? = null
	private var openedPlayer: ServerPlayer? = null
	private var boundSources: ObjectList<MaterialRequest.Result> = ObjectList.of()
	private var patternGeneration = 0L

	@ClientFieldChangeListener(fieldName = ["structures", "included", "preview", "acceptedRevision", "status", "firstProblem", "placed", "removed", "building"])
	fun onTerminalChanged() {
		refreshUI = true
	}

	// The revision changes even if the requested toggle produces an identical preview.
	@ServerFieldChangeListener(fieldName = ["settingsRevision"])
	private fun acknowledgeSettings() {
		if (openedPlayer == null) return
		status = null
		firstProblem = null
		refresh()
	}

	@RPCMethod
	fun savePlan(sender: RPCSender, revision: Int) {
		val player = sender.asPlayer() ?: return
		val definition = definitionId?.let { GTRegistries.MACHINES.get(it) as? MultiblockMachineDefinition } ?: return
		if (player !== openedPlayer || acceptedRevision != revision || mode != StructureOperation.BUILD || area.isNotEmpty()) return
		// Structure requests are immutable snapshots. Retain neither the menu's live selections nor its storage sessions.
		savedPlan.clear()
		for (name in definition.structureOrder) {
			if (name in included) savedPlan.add(structures.getValue(name))
		}
		planOwner = definition.id
		savedHatches.clear()
		if (!noHatchMode) savedHatches.putAll(hatches)
		savedCasings = noHatchMode
		savedWireless = wireless
		saveToStack()
		player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.saved"), true)
	}

	@RPCMethod
	fun applySavedPlan(sender: RPCSender, revision: Int) {
		val player = sender.asPlayer() ?: return
		val controller = openedController ?: return
		if (player !== openedPlayer || acceptedRevision != revision || mode != StructureOperation.BUILD || area.isNotEmpty() || !canReusePlan || !player.containerMenu.stillValid(player) || ConstructionQueue.active(controller)) return
		try {
			val request = savedRequest(controller.definition, player) ?: return
			executeBound(controller, player, request)
		} catch (failure: RuntimeException) {
			GTPM.LOGGER.error("Cannot apply saved terminal plan for {} at {}", definitionId, position, failure)
			player.terminalError(OPEN_FAILED)
		}
	}

	@RPCMethod
	fun preparePlacement(sender: RPCSender, revision: Int) {
		val player = sender.asPlayer() ?: return
		if (player !== openedPlayer || !player.containerMenu.stillValid(player) || acceptedRevision != revision || mode != StructureOperation.BUILD || replaceMode || area.isNotEmpty()) return
		placementTiers.clear()
		placementTiers.putAll(tierChoices)
		placementHatches.clear()
		placementHatches.putAll(hatches)
		saveToStack()
		preview?.let { TerminalProjection.prepare(player, stack, it) }
	}

	@RPCMethod
	fun shareProjection(sender: RPCSender, revision: Int, selected: ObjectSet<String>) {
		val player = sender.asPlayer() ?: return
		if (player !== openedPlayer || acceptedRevision != revision || !player.containerMenu.stillValid(player)) return
		if (selected.isEmpty()) return TerminalProjection.cancel(player)
		if (!included.containsAll(selected)) return
		val plan = preview ?: return
		TerminalProjection.prepare(player, stack, plan, position, selected)
	}

	@RPCMethod
	fun selectDefinition(sender: RPCSender, id: ResourceLocation) {
		val player = sender.asPlayer() ?: return
		if (player !== openedPlayer || player.isSpectator || definitionId != null) return
		val hand = when {
			player.mainHandItem === stack -> InteractionHand.MAIN_HAND
			player.offhandItem === stack -> InteractionHand.OFF_HAND
			else -> return
		}
		val definition = GTRegistries.MACHINES.get(id) as? MultiblockMachineDefinition ?: return
		selectMachine(definition.id)
		position = player.blockPosition().relative(player.direction).immutable()
		dimension = player.level().dimension().location()
		placementFront = if (definition.rotationState == RotationState.Y_AXIS) Direction.UP else player.direction
		placementUp = BatchPlanner.CANONICAL_UP
		saveToStack()
		player.closeContainer()
		if (!openConfigured(player, hand)) reject(player, OPEN_FAILED)
	}

	@RPCMethod
	fun execute(sender: RPCSender, fingerprint: Long) {
		val player = sender.asPlayer() ?: return
		val controller = openedController ?: return
		if (player !== openedPlayer || !player.containerMenu.stillValid(player) || preview?.fingerprint?.toULong(16)?.toLong() != fingerprint) return
		if (ConstructionQueue.active(controller)) return
		try {
			executeBound(controller, player, request(controller.definition), fingerprint)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Terminal execution failed for {}", definitionId, exception)
			player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.execution_failed"), true)
			player.closeContainer()
		}
	}

	private fun executeBound(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, fingerprint: Long? = null) {
		BatchExecutor.validateTarget(controller, player)?.let { return player.displayClientMessage(it.message, true) }
		val revision = acceptedRevision
		fun report(result: BatchResult) {
			if (player.hasDisconnected()) return
			player.displayClientMessage(result.message(), true)
			for ((val problems) in result.structures) problems.firstOrNull()?.let { player.sendSystemMessage(it.message) }
			if (openedPlayer !== player || openedController !== controller) return
			building = false
			if (revision != settingsRevision || !player.containerMenu.stillValid(player)) return
			refresh()
			status = result.status
			placed = result.placed
			removed = result.removed
			firstProblem = result.firstError() ?: firstProblem
		}
		if (mode == StructureOperation.DEMOLISH) return report(controller.autoBuildBatch(player, request, checkNotNull(fingerprint)))
		val plan = BatchPlanner().resolveWorld(controller, player, request)
		if (fingerprint == null) plan.firstProblem()?.let { return player.displayClientMessage(it.message, true) }
		TerminalProjection.cancel(player)
		ConstructionQueue.start(controller, player, request, plan, fingerprint, finish = ::report)
		building = ConstructionQueue.active(controller)
	}

	private fun BatchResult.firstError() = structures.firstNotNullOfOrNull { it.problems.firstOrNull()?.message }

	private fun BatchResult.message() = Component.translatable(
		"gtpm.multiblock.autobuild.execution_result",
		Component.translatable("gtpm.multiblock.autobuild.status." + status.name.lowercase()),
		placed,
		removed,
	)

	/** Place a fresh controller at a client-selected anchor, then reuse the normal batch transaction. */
	internal fun placeWhole(player: ServerPlayer, anchor: BlockPos, front: Direction, up: Direction, fingerprint: Long) {
		TerminalProjection.cancel(player)
		val hand = when {
			player.mainHandItem === stack -> InteractionHand.MAIN_HAND
			player.offhandItem === stack -> InteractionHand.OFF_HAND
			else -> return
		}
		if (mode != StructureOperation.BUILD || replaceMode || area.isNotEmpty()) return
		if (dimension != player.level().dimension().location()) return player.terminalError(WRONG_DIMENSION)
		val bound = boundController(player)
		if (worldBound && bound == null) return player.terminalError(CONTROLLER_MISSING)
		val definition = definitionId?.let { GTRegistries.MACHINES.get(it) as? MultiblockMachineDefinition }
			?: return player.terminalError(UNBOUND)
		if (bound != null && !canAccess(bound, player, hand)) return player.terminalError(ACCESS_DENIED)
		BatchExecutor.validatePlacement(player, anchor)?.let { return player.displayClientMessage(it.message, true) }

		if (placementTiers.isNotEmpty()) tierChoices.putAll(placementTiers)
		if (placementHatches.isNotEmpty()) {
			hatches.clear()
			hatches.putAll(placementHatches)
		}
		initialize(definition)
		boundSources = sources(player, wireless)
		val planner = BatchPlanner()
		val liveRequest = request(definition)
		val livePlan = if (bound != null) {
			planner.resolveBatch(bound, player, liveRequest)
		} else {
			planner.resolveUnbound(definition, player, liveRequest, position, placementFront, placementUp)
		}
		if (livePlan.plan.fingerprint != fingerprint) {
			player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.stale_plan"), true)
			return
		}
		val targetRequest = liveRequest.copy(scope = BuildScope(replace = false, retained, ObjectSet.of(), hatches))
		val target = planner.resolvePlacement(definition, player, targetRequest, anchor, front, up).plan
		target.firstProblem()?.let { return player.displayClientMessage(it.message, true) }
		if (target.mergedCells.isEmpty()) return
		// Whole placement cannot silently turn an obstructed destination into a partial fill.
		for (merged in target.mergedCells.values) {
			val cell = merged.representative()
			if (cell.action == CellAction.SKIP && cell.observedState != cell.blockState) {
				return player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.blocked", checkNotNull(cell.worldPos).toShortString()), true)
			}
		}
		val controllerItem = definition.block.asItem() as? BlockItem ?: return
		val sourceStack = player.inventory.items.firstOrNull { it.`is`(controllerItem) } ?: run {
			if (!player.isCreative) return player.terminalError("controller_item_missing")
			ItemStack(controllerItem)
		}
		val level = player.level()
		val previous = level.getBlockState(anchor)
		val placement = BlockPlaceContext(
			level,
			player,
			hand,
			sourceStack.copyWithCount(1),
			BlockHitResult.miss(Vec3.atCenterOf(anchor), Direction.UP, anchor),
		)
		if (!player.mayUseItemAt(anchor, Direction.UP, sourceStack)) return player.terminalError(ACCESS_DENIED)
		if (placement.clickedPos != anchor || controllerItem.updatePlacementContext(placement)?.clickedPos != anchor) return player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.blocked", anchor.toShortString()), true)
		fun placementFailure() = Component.translatable("gtpm.multiblock.autobuild.place_failed", anchor.toShortString())
		if (!controllerItem.place(placement).consumesAction()) return player.displayClientMessage(placementFailure(), true)
		val reserved = if (player.isCreative) ItemStack.EMPTY else sourceStack.split(1)
		val controller = level.getBlockEntity(anchor)
		fun rollback(message: Component) {
			// A placement callback may have replaced the controller. Never undo another block or duplicate its item.
			if (level.getBlockEntity(anchor) === controller && level.getBlockState(anchor).block === definition.block && level.setBlockAndUpdate(anchor, previous)) {
				if (!reserved.isEmpty && !player.inventory.add(reserved)) player.drop(reserved, false)
			} else {
				GTPM.LOGGER.warn("Could not roll back placement of {} at {}", definition.id, anchor)
			}
			player.displayClientMessage(message, true)
		}
		if (controller !is MultiblockControllerMachine || controller.definition.id != definition.id) return rollback(placementFailure())
		if (controller.hasFrontFacing() && controller.frontFacing != front) controller.frontFacing = front
		if (controller.upwardsFacing != up) controller.upwardsFacing = up
		if ((controller.hasFrontFacing() && controller.frontFacing != front) || controller.upwardsFacing != up) {
			return rollback(Component.translatable("gtpm.structure.issue.orientation"))
		}
		val plan = planner.resolveBatch(controller, player, targetRequest, front).plan
		plan.firstProblem()?.let { return rollback(it.message) }
		// Never undo a controller that was configured, filled or replaced while a batch was pending.
		val initialState = controller.blockState
		val initialData = controller.saveWithoutMetadata(level.registryAccess())
		// The source fingerprint was checked before placing the new controller. The destination now has its own plan.
		ConstructionQueue.start(controller, player, targetRequest, plan, placementFront = front) { result ->
			if (player.hasDisconnected() || !player.isAlive || player.level() !== level) return@start
			if (result.status == BatchStatus.FAILED && result.placed == 0 && result.removed == 0 &&
				BatchExecutor.validateTarget(controller, player, BatchExecutor.PLACEMENT_RANGE_SQUARED) == null && canBreak(player, controller) &&
				controller.blockState === initialState && controller.saveWithoutMetadata(level.registryAccess()) == initialData
			) {
				rollback(result.firstError() ?: placementFailure())
			} else {
				player.displayClientMessage(result.firstError() ?: result.message(), true)
			}
		}
	}

	internal fun initialize(definition: MultiblockMachineDefinition) {
		structures.clear()
		gradeOptions.clear()
		included.clear()
		val planner = BatchPlanner()
		for (name in definition.structureOrder) if (name in selectedStructures) included.add(name)
		if (included.isEmpty()) included.add(MultiblockControllerMachine.DEFAULT_STRUCTURE)
		if (mode == StructureOperation.BUILD) {
			for (name in ObjectArrayList(included)) included.addAll(definition.getRequiredStructures(name))
		}
		val shared = Object2ObjectLinkedOpenHashMap<String, ObjectList<ResourceLocation>>()
		for (name in definition.structureOrder) {
			var request = planner.defaultStructureOptions(definition, name)
			val pattern = definition.getPattern(name)
			for ([id, path, alternatives] in pattern.getChoiceDescriptors()) {
				val branch = choices[id] ?: continue
				if (branch in alternatives) request = request.withChoice(path, branch)
			}
			var restored = PatternSelections.of(request.choices)
			for ([key, value] in choices) restored = restored.with(key, value)
			request = BatchPlanner.normalizeChoices(pattern, StructureRequest(name, request.repetitions, request.tierChoices, definition.isAllowFlip && flipMode, mode, restored))
			var repetitions = request.repetitions.toIntArray()
			val axes = pattern.getSourceDefinition().axes
			for ((val index, val axis, val minimum, val maximum) in pattern.getRepeatDescriptors()) {
				if (minimum == maximum) continue
				val relative = axis.relativeTo(axes)
				if (relative in dimensions) repetitions = pattern.resizeLayout(repetitions, request.choices, index, dimensions.getInt(relative))
			}
			request = BatchPlanner.normalizeChoices(pattern, StructureRequest(name, IntArrayList(repetitions), request.tierChoices, request.flipMode, mode, request.choices))
			structures[name] = request
			val available = planner.activeTierChoiceOptions(definition, request)
			gradeOptions[name] = if (name in included && included.size > 1) Object2ObjectLinkedOpenHashMap(available) else available
			if (name !in included) continue
			for ([group, ids] in available) {
				shared[group] = shared[group]?.filterTo(ObjectArrayList()) { it in ids } ?: ids
			}
		}
		for ([name, request] in structures) {
			val tiers = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
			val available = gradeOptions.getValue(name)
			for ([group, ids] in available) {
				val common = shared[group]
				val values = if (name in included && !common.isNullOrEmpty()) common else ids
				val selected = tierChoices[group]?.takeIf { it in values } ?: favorites[group]?.takeIf { it in values } ?: values.first()
				tiers[group] = selected
				if (name in included) tierChoices[group] = selected
				if (values !== ids) available[group] = values
			}
			structures[name] = StructureRequest(name, request.repetitions, tiers, request.flipMode, mode, request.choices)
		}
		choices.keys.removeIf { key -> (key.startsWith("$") || key.startsWith("@measure:")) && structures.values.none { key in it.choices } }
		for (request in structures.values) choices.putAll(request.choices)
		patternGeneration = generation()
	}

	private fun request(definition: MultiblockMachineDefinition): BatchRequest {
		val ordered = ObjectArrayList<StructureRequest>(included.size)
		for (name in definition.structureOrder) if (name in included) ordered.add(structures.getValue(name))
		return BatchRequest(ordered, BuildScope(replaceMode, retained, area, hatches), noHatchMode, boundSources)
	}

	private fun BatchPlan.firstProblem() = sharedProblems.firstOrNull()
		?: demolitionPlans.firstNotNullOfOrNull { it.problems.firstOrNull() }
		?: buildPlans.firstNotNullOfOrNull { it.problems.firstOrNull() }

	private fun refresh() {
		val player = checkNotNull(openedPlayer)
		val definition = definitionId?.let { GTRegistries.MACHINES.get(it) as? MultiblockMachineDefinition }
			?: return
		if (settingsRevision != acceptedRevision || patternGeneration != generation()) initialize(definition)
		boundSources = sources(player, wireless)
		val resolved = openedController?.let { BatchPlanner().resolveBatch(it, player, request(definition)) }
			?: BatchPlanner().resolveUnbound(definition, player, request(definition), position, placementFront, placementUp)
		// Execution errors describe the previous attempt. Recheck the live plan even after a failed build.
		val problem = resolved.plan.firstProblem()?.message
		if (problem != firstProblem) status = null
		firstProblem = problem
		if (preview?.fingerprint?.toULong(16)?.toLong() != resolved.plan.fingerprint) {
			status = null
			preview = ResolvedStructure.bound(definition.id, resolved)
		}
		acceptedRevision = settingsRevision
	}

	private fun sources(player: ServerPlayer, useWireless: Boolean) = MaterialRequest(ObjectList.of(), stack, null).bindSources(player) { useWireless || it != WIRELESS }

	/** A saved plan can only fill gaps. Re-resolve at the new orientation and check the live supply before committing. */
	private fun savedRequest(definition: MultiblockMachineDefinition, player: ServerPlayer): BatchRequest? {
		if (planOwner != definition.id || savedPlan.isEmpty()) return null
		val names = ObjectLinkedOpenHashSet<String>()
		for (entry in savedPlan) {
			if (entry.mode != StructureOperation.BUILD || entry.structureName !in definition.structureOrder || !names.add(entry.structureName)) return null
			val pattern = definition.getPattern(entry.structureName)
			val repeats = pattern.getRepeatDescriptors()
			if (repeats.size != entry.repetitions.size || repeats.any { (val index, val minimum, val maximum) -> entry.repetitions.getInt(index) !in minimum..maximum }) return null
		}
		val scope = BuildScope(false, ObjectSet.of(), ObjectSet.of(), savedHatches)
		return BatchRequest(ObjectImmutableList(savedPlan), scope, savedCasings, sources(player, savedWireless))
	}

	override fun createSyncHolder(stack: ItemStack, registries: RegistryAccess) = TerminalBehavior(stack, registries)

	override fun onItemUseFirst(itemStack: ItemStack, context: UseOnContext): InteractionResult {
		val player = context.player ?: return InteractionResult.PASS
		if (!player.isShiftKeyDown) return InteractionResult.PASS
		val controller = MetaMachine.getMachine(context.level, context.clickedPos) as? MultiblockControllerMachine ?: return InteractionResult.PASS
		if (player is ServerPlayer) {
			val data = create(itemStack, player.registryAccess()) as TerminalBehavior
			if (!data.bind(controller, player, context.hand)) return InteractionResult.FAIL
		}
		return InteractionResult.sidedSuccess(context.level.isClientSide)
	}

	private fun bind(controller: MultiblockControllerMachine, player: ServerPlayer, hand: InteractionHand): Boolean {
		if (!canAccess(controller, player, hand)) return reject(player, ACCESS_DENIED)
		selectMachine(controller.definition.id)
		worldBound = true
		position = controller.blockPos.immutable()
		dimension = player.level().dimension().location()
		placementFront = controller.frontFacing
		placementUp = controller.upwardsFacing
		saveToStack()
		player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.bound", controller.definition.block.name, position.toShortString()), true)
		return true
	}

	internal fun clearBinding(player: ServerPlayer) {
		selectMachine(null)
		worldBound = false
		position = BlockPos.ZERO
		dimension = player.level().dimension().location()
		placementFront = player.direction
		placementUp = BatchPlanner.CANONICAL_UP
		saveToStack()
		player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.cleared"), true)
	}

	private fun selectMachine(id: ResourceLocation?) {
		if (definitionId == id && id != null) return
		definitionId = id
		dimensions.clear()
		choices.clear()
		selectedStructures.clear()
		selectedStructures.add(MultiblockControllerMachine.DEFAULT_STRUCTURE)
		placementTiers.clear()
		placementHatches.clear()
		area.clear()
		retained.clear()
		mode = StructureOperation.BUILD
		replaceMode = false
		flipMode = false
	}

	override fun use(item: ItemStack, level: Level, player: Player, usedHand: InteractionHand): InteractionResultHolder<ItemStack> {
		if (player is ServerPlayer) {
			val state = create(item, player.registryAccess()) as TerminalBehavior
			val opened = when {
				state.definitionId == null -> state.openUnbound(player, usedHand)
				state.worldBound -> state.openBound(player, usedHand)
				else -> state.openConfigured(player, usedHand)
			}
			if (!opened) return InteractionResultHolder.fail(item)
		}
		return InteractionResultHolder.sidedSuccess(item, level.isClientSide)
	}

	override fun canCreateUI(holder: HeldItemUIHolder, player: Player): Boolean {
		val id = definitionId
		return (id == null || GTRegistries.MACHINES.get(id) is MultiblockMachineDefinition) && isUIStillValid(holder, player)
	}

	override fun isUIStillValid(holder: HeldItemUIHolder, player: Player): Boolean {
		if (definitionId == null) return holder.isHoldingOpenedStack && !player.isSpectator
		if (!ItemStack.isSameItem(holder.held, holder.openedStack) || dimension != player.level().dimension().location()) return false
		if (player.level().isClientSide) return true
		if (!worldBound) return holder.held === stack && !player.isSpectator
		if (!player.level().isLoaded(position)) return false
		val controller = boundController(player) ?: return false
		return (openedController == null || openedController === controller) && holder.held === stack && canAccess(controller, player, holder.hand)
	}

	override fun createUI(holder: HeldItemUIHolder, player: Player): UI {
		val id = definitionId
		if (id == null) {
			if (player is ServerPlayer) {
				openedController = null
				openedPlayer = player
				return UI.of(UITemplate.setBounds(UIElement(), 0, 0, MultiblockLayout.WIDTH, MultiblockLayout.HEIGHT))
			}
			return TerminalDefinitionPage.create(this)
		}
		val definition = GTRegistries.MACHINES.get(id) as MultiblockMachineDefinition
		initialize(definition)
		if (player !is ServerPlayer) return TerminalPage.create(this, definition)
		openedController = boundController(player)
		openedPlayer = player
		building = openedController?.let(ConstructionQueue::active) == true
		refresh()
		val root = object : UIElement() {
			private var refreshTicks = 0

			override fun serverTick() {
				super.serverTick()
				val active = openedController?.let(ConstructionQueue::active) == true
				if (building != active) building = active
				if (active) return
				if (++refreshTicks < 20) return
				refreshTicks = 0
				try {
					refresh()
				} catch (exception: RuntimeException) {
					GTPM.LOGGER.error("Closed terminal after refresh failed for {}", definition.id, exception)
					player.closeContainer()
				}
			}

			override fun onRemoved() {
				openedController = null
				openedPlayer = null
				super.onRemoved()
			}
		}
		return UI.of(UITemplate.setBounds(root, 0, 0, MultiblockLayout.WIDTH, MultiblockLayout.HEIGHT))
	}

	internal fun boundController(player: Player): MultiblockControllerMachine? {
		if (!worldBound || dimension != player.level().dimension().location() || !player.level().isLoaded(position)) return null
		return (MetaMachine.getMachine(player.level(), position) as? MultiblockControllerMachine)?.takeIf { it.definition.id == definitionId }
	}

	private fun openUnbound(player: ServerPlayer, hand: InteractionHand): Boolean {
		if (player.isSpectator || player.getItemInHand(hand) !== stack) return false
		dimension = player.level().dimension().location()
		position = player.blockPosition().relative(player.direction).immutable()
		placementFront = player.direction
		placementUp = BatchPlanner.CANONICAL_UP
		saveToStack()
		return try {
			HeldItemUIHelper.open(player, hand) || reject(player, OPEN_FAILED)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Failed to open unbound terminal for {}", player.gameProfile.name, exception)
			reject(player, OPEN_FAILED)
		}
	}

	private fun openConfigured(player: ServerPlayer, hand: InteractionHand): Boolean {
		if (definitionId == null || player.isSpectator || player.getItemInHand(hand) !== stack) return false
		return try {
			HeldItemUIHelper.open(player, hand) || reject(player, OPEN_FAILED)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Failed to open terminal builder for {}", player.gameProfile.name, exception)
			reject(player, OPEN_FAILED)
		}
	}

	private fun openBound(player: ServerPlayer, hand: InteractionHand): Boolean {
		if (definitionId == null) return reject(player, UNBOUND)
		if (dimension != player.level().dimension().location()) return reject(player, WRONG_DIMENSION)
		if (!player.level().isLoaded(position)) return reject(player, UNLOADED)
		val controller = boundController(player) ?: return reject(player, CONTROLLER_MISSING)
		if (player.distanceToSqr(Vec3.atCenterOf(position)) > 64) return reject(player, OUT_OF_RANGE)
		if (!canAccess(controller, player, hand)) return reject(player, ACCESS_DENIED)
		return try {
			openConfigured(player, hand)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Failed to open terminal bound to {} at {} for {}", definitionId, position, player.gameProfile.name, exception)
			reject(player, OPEN_FAILED)
		}
	}

	private fun canAccess(controller: MultiblockControllerMachine, player: Player, hand: InteractionHand) = !player.isSpectator && player.getItemInHand(hand) === stack && controller.level === player.level() &&
		player.distanceToSqr(Vec3.atCenterOf(controller.blockPos)) <= 64 && player.level().mayInteract(player, controller.blockPos) &&
		allowed(player, controller, MachineAction.VIEW)

	private fun ServerPlayer.terminalError(reason: String) = displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.$reason"), true)

	private fun reject(player: ServerPlayer, reason: String): Boolean {
		player.terminalError(reason)
		return false
	}

	companion object {

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("You do not have permission to use this controller.")
		@field:ZhCN("你没有权限操作这台主机。")
		private const val ACCESS_DENIED = "access_denied"

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("The bound controller is missing or has been replaced.")
		@field:ZhCN("已绑定的主机不存在或已被替换。")
		private const val CONTROLLER_MISSING = "controller_missing"

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("Could not open the terminal interface.")
		@field:ZhCN("无法打开终端界面。")
		private const val OPEN_FAILED = "open_failed"

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("The bound controller is out of reach.")
		@field:ZhCN("已绑定的主机超出操作范围。")
		private const val OUT_OF_RANGE = "out_of_range"

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("Bind the terminal to a multiblock controller first.")
		@field:ZhCN("请先将终端绑定至多方块主机。")
		private const val UNBOUND = "unbound"

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("The bound controller's chunk is not loaded.")
		@field:ZhCN("已绑定主机所在的区块尚未加载。")
		private const val UNLOADED = "unloaded"

		@field:TransPrefix(valuePrefix = "terminal")
		@field:EnUS("The bound controller is in another dimension.")
		@field:ZhCN("已绑定的主机位于其他维度。")
		private const val WRONG_DIMENSION = "wrong_dimension"

		private val WIRELESS = ResourceLocation.parse("gtpm:ae2_wireless")
	}
}
