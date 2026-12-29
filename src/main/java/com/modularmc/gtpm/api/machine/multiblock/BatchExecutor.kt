package com.modularmc.gtpm.api.machine.multiblock

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialSource
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialSource.Reservation
import com.modularmc.gtpm.api.multiblock.autobuild.batch.*
import com.modularmc.gtpm.api.multiblock.autobuild.bindSources
import com.modularmc.gtpm.api.multiblock.autobuild.plan.*
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.position
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternDiagnostic
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.common.machine.owner.MachineOwner
import com.modularmc.gtpm.common.team.machine.allowed
import com.modularmc.gtpm.common.team.machine.allowedAt
import com.modularmc.gtpm.common.team.machine.canBuild
import com.modularmc.gtpm.common.team.machine.canClear

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.neoforged.neoforge.common.CommonHooks

import it.unimi.dsi.fastutil.objects.*

/** Executes an already resolved batch without selecting new candidates. */
internal object BatchExecutor {
	private const val BOUND_RANGE_SQUARED = 8.0 * 8.0
	private const val PLACEMENT_RANGE_SQUARED = 64.0 * 64.0

	@field:Trans(source = "The automatic-build preview changed before execution.", translations = [Translation(MinecraftLocale.ZH_CN, "自动搭建预览在执行前已发生变化。")])
	private const val STALE_PLAN = "gtpm.multiblock.autobuild.stale_plan"

	@JvmStatic
	fun execute(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, plan: BatchPlan, expectedFingerprint: Long): BatchResult {
		validateTarget(controller, player)?.let { return failAll(plan, it) }
		if (plan.fingerprint != expectedFingerprint) return failAll(plan, problem(controller.blockPos, STALE_PLAN))
		return executePlan(controller, player, request, plan, controller.frontFacing, BOUND_RANGE_SQUARED)
	}

	/** The terminal checked the source fingerprint before placing this controller and resolving the target plan. */
	fun executePlacement(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, plan: BatchPlan, front: Direction): BatchResult {
		validateTarget(controller, player, PLACEMENT_RANGE_SQUARED)?.let { return failAll(plan, it) }
		return executePlan(controller, player, request, plan, front, PLACEMENT_RANGE_SQUARED)
	}

	private fun executePlan(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, plan: BatchPlan, front: Direction, rangeSquared: Double): BatchResult {
		if (plan.sharedProblems.isNotEmpty()) return failAll(plan, plan.sharedProblems)
		val order = plan.executionOrder()
		val results = order.mapTo(ObjectArrayList(order.size)) { executeStructure(controller, player, request, it, rangeSquared) }
		finalizeSuccessfulBuilds(controller, results, request, order, front)
		return BatchResult.of(results)
	}

	@field:Trans(source = "Spectators cannot execute automatic building.", translations = [Translation(MinecraftLocale.ZH_CN, "旁观者不能执行自动搭建。")])
	private const val SPECTATOR_DENIED = "gtpm.multiblock.autobuild.spectator_denied"

	@field:Trans(source = "The player and multiblock controller are not in the same server level.", translations = [Translation(MinecraftLocale.ZH_CN, "玩家与多方块主机不在同一个服务端维度。")])
	private const val INVALID_TARGET_LEVEL = "gtpm.multiblock.autobuild.invalid_target_level"

	@field:Trans(source = "Auto-build can only run on the server.", translations = [Translation(MinecraftLocale.ZH_CN, "自动搭建只能在服务端执行。")])
	private const val SERVER_ONLY = "gtpm.multiblock.autobuild.server_only"

	@field:Trans(source = "The bound multiblock controller is not loaded.", translations = [Translation(MinecraftLocale.ZH_CN, "绑定的多方块主机未加载。")])
	private const val CONTROLLER_UNLOADED = "gtpm.multiblock.autobuild.controller_unloaded"

	@field:Trans(source = "The bound multiblock controller changed before execution.", translations = [Translation(MinecraftLocale.ZH_CN, "绑定的多方块主机在执行前已发生变化。")])
	private const val CONTROLLER_CHANGED = "gtpm.multiblock.autobuild.controller_changed"

	@field:Trans(source = "The player is too far from the bound multiblock controller.", translations = [Translation(MinecraftLocale.ZH_CN, "玩家距离绑定的多方块主机过远。")])
	private const val TOO_FAR = "gtpm.multiblock.autobuild.too_far"

	@field:Trans(source = "No permission at %s.", translations = [Translation(MinecraftLocale.ZH_CN, "没有权限操作 %s。")])
	private const val PERMISSION_DENIED = "gtpm.multiblock.autobuild.permission_denied"

	@JvmStatic
	fun validateTarget(controller: MultiblockControllerMachine, player: ServerPlayer) = validateTarget(controller, player, BOUND_RANGE_SQUARED)

	fun validatePlacement(player: ServerPlayer, anchor: BlockPos): BuildProblem? {
		validatePosition(player, anchor, PLACEMENT_RANGE_SQUARED)?.let { return it }
		if (!MachineOwner.canPlace(player) || player.level().getBlockState(anchor).hasBlockEntity()) return problem(anchor, PERMISSION_DENIED, position(anchor))
		return null
	}

	private fun validateTarget(controller: MultiblockControllerMachine, player: ServerPlayer, rangeSquared: Double): BuildProblem? {
		val pos = controller.blockPos
		if (controller.level !== player.level()) return problem(pos, INVALID_TARGET_LEVEL)
		validatePosition(player, pos, rangeSquared)?.let { return it }
		return when {
			MetaMachine.getMachine(player.level(), pos) !== controller -> problem(pos, CONTROLLER_CHANGED)
			!allowed(player, controller, MachineAction.VIEW) -> problem(pos, PERMISSION_DENIED, position(pos))
			else -> null
		}
	}

	private fun validatePosition(player: ServerPlayer, pos: BlockPos, rangeSquared: Double): BuildProblem? {
		val level = player.level()
		return when {
			player.isSpectator -> problem(pos, SPECTATOR_DENIED)
			level !is ServerLevel -> problem(pos, INVALID_TARGET_LEVEL)
			!level.server.isSameThread -> problem(pos, SERVER_ONLY)
			!level.isLoaded(pos) -> problem(pos, CONTROLLER_UNLOADED)
			player.distanceToSqr(Vec3.atCenterOf(pos)) > rangeSquared -> problem(pos, TOO_FAR)
			!level.mayInteract(player, pos) -> problem(pos, PERMISSION_DENIED, position(pos))
			else -> null
		}
	}

	private fun executeStructure(controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, structure: StructurePlan, rangeSquared: Double): StructureResult {
		fun validateOperation(): BuildProblem? {
			validateTarget(controller, player, rangeSquared)?.let { return it }
			if (!canBuild(player, controller, structure.mode)) return problem(controller.blockPos, PERMISSION_DENIED, position(controller.blockPos))
			return null
		}

		validateOperation()?.let { return failed(structure, ObjectList.of(it)) }
		if (structure.problems.isNotEmpty()) return failed(structure, structure.problems)
		val level = player.serverLevel()

		val sessions = ObjectArrayList<MaterialSource.Session>(request.materialSources.size)
		val bindings = ObjectArrayList<MaterialRequest.Result>(request.materialSources.size)
		for ((val providerId, val source, val excludedContainer, val materials) in request.materialSources) {
			val session = source.openSession()
			if (session.problem() != null) continue
			sessions.add(session)
			bindings.add(MaterialRequest.Result(providerId, source, session, excludedContainer, materials))
		}
		val work = assess(controller, player, level, request, structure, sessions)
		if (work.problems.isNotEmpty()) return failed(structure, work.problems)
		if (!player.isCreative && !reserveMaterials(player, bindings, work)) {
			return failed(structure, work.problems)
		}
		if (!approveClears(player, level, work)) {
			return failed(structure, work.problems)
		}
		// Material sources and break events can change the controller or its permissions.
		validateOperation()?.let { return failed(structure, ObjectList.of(it)) }
		try {
			if (!commitMaterials(controller.blockPos, work)) {
				refundCommitted(controller.blockPos, work, 0)
				return failed(structure, work.problems)
			}

			val removed = clearBlocks(controller, player, level, structure, work)
			if (work.problems.isNotEmpty() || !applyStateCorrections(player, level, work)) {
				refundCommitted(controller.blockPos, work, 0)
				return StructureResult(structure.structureName, structure.mode, false, 0, removed, work.problems)
			}
			val placed = placeBlocks(player, level, work)
			if (work.problems.isNotEmpty()) {
				refundCommitted(controller.blockPos, work, work.consumedPlacements)
				controller.invalidateStructure(structure.structureName)
				return StructureResult(structure.structureName, structure.mode, false, placed, removed, work.problems)
			}

			if (structure.mode == StructureOperation.DEMOLISH) {
				if (removed > 0) controller.invalidateStructure(structure.structureName)
				return StructureResult(structure.structureName, structure.mode, true, 0, removed, ObjectList.of())
			}
			return StructureResult(structure.structureName, structure.mode, true, placed, removed, ObjectList.of())
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error(
				"Automatic-build transaction failed for {} at {}",
				structure.structureName,
				controller.blockPos,
				exception,
			)
			val active = work.activePlacement
			if (active != null) {
				val actual = level.getBlockState(checkNotNull(active.cell.worldPos))
				if (actual != work.stateBeforePlacement && actual.`is`(active.cell.blockState.block)) {
					work.consumedPlacements++
				}
			}
			try {
				refundCommitted(controller.blockPos, work, work.consumedPlacements)
			} catch (refundException: RuntimeException) {
				exception.addSuppressed(refundException)
				GTPM.LOGGER.error(
					"Automatic-build compensation failed for {} at {}",
					structure.structureName,
					controller.blockPos,
					refundException,
				)
			}
			controller.invalidateStructure(structure.structureName)
			throw exception
		}
	}

	@field:Trans(source = "Target position is not loaded: %s.", translations = [Translation(MinecraftLocale.ZH_CN, "目标位置未加载：%s。")])
	private const val UNLOADED = "gtpm.multiblock.autobuild.unloaded"

	@field:Trans(source = "Target position is blocked: %s.", translations = [Translation(MinecraftLocale.ZH_CN, "目标位置被阻挡：%s。")])
	private const val BLOCKED = "gtpm.multiblock.autobuild.blocked"

	@field:Trans(source = "No placeable candidate for %s.", translations = [Translation(MinecraftLocale.ZH_CN, "位置 %s 没有可放置候选。")])
	private const val NO_CANDIDATE = "gtpm.multiblock.autobuild.no_candidate"

	private fun assess(controller: MultiblockControllerMachine, player: ServerPlayer, level: ServerLevel, request: BatchRequest, structure: StructurePlan, sessions: ObjectList<MaterialSource.Session>): StructureWork {
		val work = StructureWork(player, sessions)
		for (cell in structure.cells) {
			val pos = cell.worldPos
			if (pos == null || !level.isLoaded(pos)) {
				work.problems.add(
					problem(
						pos,
						UNLOADED,
						position(pos),
					),
				)
				return work
			}
			if (cell.action == CellAction.CONTROLLER || cell.action == CellAction.IGNORE_ANY || cell.action == CellAction.SKIP) {
				continue
			}
			val current = level.getBlockState(pos)
			if (current !== cell.observedState) {
				work.problems.add(problem(pos, STALE_PLAN))
				return work
			}
			if (structure.mode == StructureOperation.DEMOLISH) {
				if (cell.action == CellAction.DEMOLISH_CANDIDATE && !current.isAir) {
					val clearProblem = validateClear(controller, player, level, pos, current)
					if (clearProblem != null) {
						work.problems.add(clearProblem)
						return work
					}
					work.clears.add(cell)
				}
				continue
			}
			if (cell.blockState.isAir) {
				if (!current.isAir) {
					if (!request.scope.replace) {
						work.problems.add(
							problem(
								pos,
								BLOCKED,
								position(pos),
							),
						)
						return work
					}
					val clearProblem = validateClear(controller, player, level, pos, current)
					if (clearProblem != null) {
						work.problems.add(clearProblem)
						return work
					}
					work.clears.add(cell)
				}
				continue
			}
			if (current == cell.blockState) continue
			if (cell.action == CellAction.UPDATE_DIRECTION && current.`is`(cell.blockState.block)) {
				val correctionProblem = validateStateCorrection(player, level, pos, cell)
				if (correctionProblem != null) {
					work.problems.add(correctionProblem)
					return work
				}
				work.stateCorrections.add(cell)
				continue
			}
			val replaceable = current.isAir || (current.canBeReplaced() && !current.hasBlockEntity())
			if (!current.isAir && !request.scope.replace) {
				work.problems.add(
					problem(
						pos,
						BLOCKED,
						position(pos),
					),
				)
				return work
			}
			if (!replaceable) {
				val clearProblem = validateClear(controller, player, level, pos, current)
				if (clearProblem != null) {
					work.problems.add(clearProblem)
					return work
				}
				work.clears.add(cell)
			}
			val materialKey = cell.materialKey
			if (materialKey == null || materialKey.prototype().item !is BlockItem) {
				work.problems.add(
					problem(
						pos,
						NO_CANDIDATE,
						position(pos),
					),
				)
				return work
			}
			val placementProblem = validatePlacement(player, level, pos, cell, !replaceable)
			if (placementProblem != null) {
				work.problems.add(placementProblem)
				return work
			}
			work.placements.add(Placement(cell))
		}
		return work
	}

	@field:Trans(source = "Missing material for %s.", translations = [Translation(MinecraftLocale.ZH_CN, "位置 %s 缺少材料。")])
	private const val MISSING_MATERIAL = "gtpm.multiblock.autobuild.missing_material"

	private fun reserveMaterials(player: ServerPlayer, bindings: ObjectList<MaterialRequest.Result>, work: StructureWork): Boolean {
		val demands = work.placements.mapTo(ObjectArrayList(work.placements.size)) { MaterialRequest.Demand(it.cell.materialKey, 1) }
		val excluded = bindings.firstOrNull()?.excludedContainer ?: ItemStack.EMPTY
		val request = MaterialRequest(demands, excluded, bindings)
		for ((val session, val materials) in request.bindSources(player)) {
			for ((val demandIndex, val reservation) in materials.allocations) {
				work.placements[demandIndex].reservations.add(SourcedReservation(checkNotNull(session), reservation))
			}
		}
		val missing = request.firstUnfulfilled()
		if (missing >= 0) {
			val pos = work.placements[missing].cell.worldPos
			work.problems.add(
				problem(
					pos,
					MISSING_MATERIAL,
					position(pos),
				),
			)
			return false
		}
		return true
	}

	@field:Trans(source = "A block-break event denied automatic building at %s.", translations = [Translation(MinecraftLocale.ZH_CN, "方块破坏事件拒绝了对 %s 的自动搭建操作。")])
	private const val BREAK_EVENT_DENIED = "gtpm.multiblock.autobuild.break_event_denied"

	private fun approveClears(player: ServerPlayer, level: ServerLevel, work: StructureWork): Boolean {
		for (cell in work.clears) {
			val pos = checkNotNull(cell.worldPos)
			val state = level.getBlockState(pos)
			if (state != cell.observedState) {
				work.problems.add(problem(pos, STALE_PLAN))
				return false
			}
			if (!state.isAir && CommonHooks.fireBlockBreak(
					level,
					player.gameMode.gameModeForPlayer,
					player,
					pos,
					state,
				).isCanceled()
			) {
				work.problems.add(
					problem(
						pos,
						BREAK_EVENT_DENIED,
						position(pos),
					),
				)
				return false
			}
		}
		return true
	}

	@field:Trans(source = "Reserved material became unavailable during extraction for %s.", translations = [Translation(MinecraftLocale.ZH_CN, "提取 %s 所需材料时，预留材料已不可用。")])
	private const val EXTRACTION_CHANGED = "gtpm.multiblock.autobuild.extraction_changed"

	private fun commitMaterials(fallbackPos: BlockPos, work: StructureWork): Boolean {
		for (placement in work.placements) {
			for (sourced in placement.reservations) {
				sourced.commitAttempted = true
				val result = sourced.reservation.commitExact()
				drainRejectedStacks(fallbackPos, work, sourced)
				if (result.problem != null) {
					work.problems.add(result.problem)
					return false
				}
				if (work.problems.isNotEmpty()) return false
				if (!result.complete()) {
					work.problems.add(
						problem(
							placement.cell.worldPos,
							EXTRACTION_CHANGED,
							position(placement.cell.worldPos),
						),
					)
					return false
				}
			}
		}
		return true
	}

	@field:Trans(source = "Could not demolish block at %s.", translations = [Translation(MinecraftLocale.ZH_CN, "无法拆除位置 %s 的方块。")])
	private const val DEMOLITION_FAILED = "gtpm.multiblock.autobuild.demolition_failed"

	private fun clearBlocks(controller: MultiblockControllerMachine, player: ServerPlayer, level: ServerLevel, structure: StructurePlan, work: StructureWork): Int {
		if (work.clears.isEmpty) return 0
		var removed = 0
		val match = if (structure.mode == StructureOperation.DEMOLISH) {
			StructureCellMatcher(
				controller,
				structure.structureName,
				structure.flipped,
			)
		} else {
			null
		}
		match.use { matcher ->
			for (cell in work.clears) {
				val pos = checkNotNull(cell.worldPos)
				val state = level.getBlockState(pos)
				if (state.isAir) continue
				// Break callbacks and earlier removals can change a later position after preflight.
				if (state != cell.observedState || (matcher != null && !matcher.matches(pos, cell.predicate))) {
					work.problems.add(problem(pos, STALE_PLAN))
					return removed
				}
				validateClear(controller, player, level, pos, state)?.let {
					work.problems.add(it)
					return removed
				}
				val drops = Block.getDrops(
					state,
					level,
					pos,
					level.getBlockEntity(pos),
					player,
					player.mainHandItem,
				)
				if (!level.destroyBlock(pos, false, player)) {
					work.problems.add(
						problem(
							pos,
							DEMOLITION_FAILED,
							position(pos),
						),
					)
					return removed
				}
				for (drop in drops) insertOrDrop(work, drop, null)
				removed++
			}
		}
		return removed
	}

	@field:Trans(source = "Could not apply the required block direction at %s.", translations = [Translation(MinecraftLocale.ZH_CN, "无法在 %s 应用所需的方块朝向。")])
	private const val DIRECTION_UPDATE_FAILED = "gtpm.multiblock.autobuild.direction_update_failed"

	private fun applyStateCorrections(player: ServerPlayer, level: ServerLevel, work: StructureWork): Boolean {
		for (cell in work.stateCorrections) {
			val pos = checkNotNull(cell.worldPos)
			validateStateCorrection(player, level, pos, cell)?.let {
				work.problems.add(it)
				return false
			}
			if (!level.setBlock(pos, cell.blockState, Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE) || level.getBlockState(pos) != cell.blockState) {
				work.problems.add(problem(pos, DIRECTION_UPDATE_FAILED, position(pos)))
				return false
			}
		}
		return true
	}

	@field:Trans(source = "%s cannot be placed.", translations = [Translation(MinecraftLocale.ZH_CN, "%s 无法放置。")])
	private const val NOT_PLACEABLE = "gtpm.multiblock.autobuild.not_placeable"

	@field:Trans(source = "Could not place block at %s.", translations = [Translation(MinecraftLocale.ZH_CN, "无法在 %s 放置方块。")])
	private const val PLACE_FAILED = "gtpm.multiblock.autobuild.place_failed"

	private fun placeBlocks(player: ServerPlayer, level: ServerLevel, work: StructureWork): Int {
		var placed = 0
		for (placement in work.placements) {
			val cell = placement.cell
			val pos = checkNotNull(cell.worldPos)
			validatePlacement(player, level, pos, cell, willClear = false)?.let {
				work.problems.add(it)
				return placed
			}
			val stack = checkNotNull(cell.materialKey).prototype()
			val item = stack.item
			if (item !is BlockItem) {
				work.problems.add(problem(pos, NOT_PLACEABLE, position(pos)))
				return placed
			}
			fun failure(): Int {
				work.problems.add(problem(pos, PLACE_FAILED, position(pos)))
				return placed
			}

			val context = ExactPlaceContext(level, player, stack, pos)
			work.activePlacement = placement
			work.stateBeforePlacement = level.getBlockState(pos)
			val result = item.place(context)
			work.activePlacement = null
			if (result == InteractionResult.FAIL) return failure()
			work.consumedPlacements++
			val actual = level.getBlockState(pos)
			if (actual.block !== cell.blockState.block) return failure()
			if (actual != cell.blockState && !level.setBlock(pos, cell.blockState, Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE)) return failure()
			if (level.getBlockState(pos) != cell.blockState) return failure()
			if (cell.blockInfo.hasBlockEntity()) {
				val entity = level.getBlockEntity(pos) ?: return failure()
				try {
					cell.blockInfo.initialize(entity)
					entity.setChanged()
				} catch (exception: RuntimeException) {
					GTPM.LOGGER.error("Failed to initialize automatic-build block entity at {}", pos, exception)
					return failure()
				}
				if (level.getBlockState(pos) != cell.blockState) return failure()
			}
			placed++
		}
		return placed
	}

	@field:Trans(source = "Committed automatic-build material could not be returned to its source.", translations = [Translation(MinecraftLocale.ZH_CN, "已提交的自动搭建材料无法返还原来源。")])
	private const val REFUND_FAILED = "gtpm.multiblock.autobuild.refund_failed"

	private fun refundCommitted(fallbackPos: BlockPos, work: StructureWork, consumedPlacements: Int) {
		if (work.refundStarted) return
		work.refundStarted = true
		for (index in consumedPlacements..<work.placements.size) {
			val placement = work.placements[index]
			for (sourced in placement.reservations) {
				if (!sourced.commitAttempted) {
					drainRejectedStacks(fallbackPos, work, sourced)
					continue
				}
				(val requested, val restored, val failure = problem) = sourced.reservation.rollback()
				var remainder = requested - restored
				while (remainder-- > 0) {
					insertOrDrop(
						work,
						sourced.reservation.key().prototype(),
						sourced.sourceSession,
					)
				}
				drainRejectedStacks(fallbackPos, work, sourced)
				if (failure != null || restored < requested) {
					val rollbackProblem = failure ?: problem(fallbackPos, REFUND_FAILED)
					GTPM.LOGGER.error(
						"Failed to return automatic-build material at {}: {}",
						fallbackPos,
						rollbackProblem.message.string,
					)
					work.problems.add(rollbackProblem)
				}
			}
		}
	}

	@field:Trans(source = "A material source returned unexpected stacks during its transaction.", translations = [Translation(MinecraftLocale.ZH_CN, "材料来源在事务中返回了意外物品。")])
	private const val REJECTED_STACKS = "gtpm.multiblock.autobuild.rejected_stacks"

	private fun drainRejectedStacks(fallbackPos: BlockPos, work: StructureWork, sourced: SourcedReservation) {
		val rejected = sourced.reservation.rejectedStacks()
		if (rejected.size <= sourced.rejectedStacksDrained) return
		for (index in sourced.rejectedStacksDrained..<rejected.size) {
			val stack = rejected[index]
			if (stack.isEmpty) continue
			insertOrDrop(work, stack, sourced.sourceSession)
		}
		val newlyRejected = rejected.size - sourced.rejectedStacksDrained
		sourced.rejectedStacksDrained = rejected.size
		val problem = problem(
			fallbackPos,
			REJECTED_STACKS,
		)
		GTPM.LOGGER.error(
			"Material source returned {} rejected stack(s) during automatic building at {}",
			newlyRejected,
			fallbackPos,
		)
		work.problems.add(problem)
	}

	private fun insertOrDrop(work: StructureWork, stack: ItemStack, excludedSource: MaterialSource.Session?) {
		var remainder = stack.copy()
		for (index in work.sessions.indices.reversed()) {
			val session = work.sessions[index]
			if (session === excludedSource) continue
			if (remainder.isEmpty) return
			remainder = session.insert(remainder, false)
		}
		if (!remainder.isEmpty) {
			val player = work.player
			val dropped = ItemEntity(
				player.serverLevel(),
				player.x,
				player.y,
				player.z,
				remainder,
				0.0,
				0.0,
				0.0,
			)
			dropped.setDefaultPickUpDelay()
			player.serverLevel().addFreshEntity(dropped)
		}
	}

	@field:Trans(source = "The controller cannot be removed.", translations = [Translation(MinecraftLocale.ZH_CN, "不能移除多方块主机。")])
	private const val CONTROLLER_PROTECTED = "gtpm.multiblock.autobuild.controller_protected"

	@field:Trans(source = "Target block is unbreakable: %s.", translations = [Translation(MinecraftLocale.ZH_CN, "目标方块不可破坏：%s。")])
	private const val UNBREAKABLE = "gtpm.multiblock.autobuild.unbreakable"

	private fun validateClear(controller: MultiblockControllerMachine, player: ServerPlayer, level: ServerLevel, pos: BlockPos, state: BlockState): BuildProblem? {
		if (pos == controller.blockPos) {
			return problem(
				pos,
				CONTROLLER_PROTECTED,
			)
		}
		if (!level.isLoaded(pos)) {
			return problem(
				pos,
				UNLOADED,
				position(pos),
			)
		}
		if (!level.mayInteract(player, pos) ||
			!player.mayUseItemAt(pos.relative(Direction.UP), Direction.UP, player.mainHandItem)
		) {
			return problem(
				pos,
				PERMISSION_DENIED,
				position(pos),
			)
		}
		if (!canClear(player, level, pos)) {
			return problem(
				pos,
				PERMISSION_DENIED,
				position(pos),
			)
		}
		if (state.getDestroySpeed(level, pos) < 0) {
			return problem(
				pos,
				UNBREAKABLE,
				position(pos),
			)
		}
		return null
	}

	private fun validateStateCorrection(player: ServerPlayer, level: ServerLevel, pos: BlockPos, cell: PlannedCell): BuildProblem? {
		val stack = cell.materialKey?.prototype() ?: player.mainHandItem
		if (!allowedAt(player, level, pos, MachineAction.CONFIGURE) || !level.mayInteract(player, pos) ||
			!player.mayUseItemAt(pos.relative(Direction.UP), Direction.UP, stack)
		) {
			return problem(pos, PERMISSION_DENIED, position(pos))
		}
		if (!level.getBlockState(pos).`is`(cell.blockState.block)) return problem(pos, STALE_PLAN)
		if (!cell.blockState.canSurvive(level, pos) ||
			!level.isUnobstructed(cell.blockState, pos, CollisionContext.of(player))
		) {
			return problem(
				pos,
				NOT_PLACEABLE,
				position(pos),
			)
		}
		return null
	}

	private fun validatePlacement(player: ServerPlayer, level: ServerLevel, pos: BlockPos, cell: PlannedCell, willClear: Boolean): BuildProblem? {
		val stack = checkNotNull(cell.materialKey).prototype()
		val blockItem = stack.item
		if (blockItem !is BlockItem || !blockItem.block.isEnabled(level.enabledFeatures()) || blockItem.block !== cell.blockState.block) {
			return problem(
				pos,
				NOT_PLACEABLE,
				position(pos),
			)
		}
		if (!level.isLoaded(pos) || !MachineOwner.canPlace(player) || !level.mayInteract(player, pos) ||
			(!willClear && level.getBlockState(pos).hasBlockEntity()) ||
			!player.mayUseItemAt(pos.relative(Direction.UP), Direction.UP, stack)
		) {
			return problem(
				pos,
				PERMISSION_DENIED,
				position(pos),
			)
		}
		val context: BlockPlaceContext = ExactPlaceContext(level, player, stack, pos)
		if (!willClear && !context.canPlace()) {
			return problem(
				pos,
				NOT_PLACEABLE,
				position(pos),
			)
		}
		val updated = blockItem.updatePlacementContext(context)
		if (updated == null || updated.clickedPos != pos) return problem(pos, NOT_PLACEABLE, position(pos))
		val placementState = blockItem.block.getStateForPlacement(updated)
		if (placementState == null || !cell.blockState.canSurvive(level, pos) || !level.isUnobstructed(
				cell.blockState,
				pos,
				CollisionContext.of(player),
			)
		) {
			return problem(
				pos,
				NOT_PLACEABLE,
				position(pos),
			)
		}
		return null
	}

	private fun commitExactStructure(controller: MultiblockControllerMachine, options: StructureRequest, plan: StructurePlan, noHatchMode: Boolean, front: Direction): Boolean {
		val pattern = controller.getPattern(options.structureName)
		if (options.repetitions.size != pattern.getRepeatDescriptors().size) return false
		val state = controller.getMultiblockState(options.structureName)
		pattern.beginExactCheck(
			state,
			front,
			controller.upwardsFacing,
			options.flipMode,
			options.repetitions.toIntArray(),
			options.choices,
		).use { check ->
			val matched = check.finish()
			if (controller.commitStructure(check.state, matched)) return true
			// A shell can be complete while its controller still reports the missing hatches.
			if (!noHatchMode || matched || state.matchResult !== check.state.matchResult) return false
			val failures = state.matchResult?.diagnostics ?: return false
			return failures.isNotEmpty() && failures.all { it.isOmittedHatch(plan) }
		}
	}

	private fun PatternDiagnostic.isOmittedHatch(plan: StructurePlan): Boolean {
		val candidates = issue?.minimumCandidates?.invoke()
		return if (candidates != null) {
			candidates.isNotEmpty() && candidates.all { CandidateExpansion.isHatch(it.block) }
		} else {
			plan.cells.any { it.worldPos == world && it.hatchReplaceable && it.action == CellAction.IGNORE_ANY }
		}
	}

	@field:Trans(source = "Auto-built structure failed final pattern check: %s.", translations = [Translation(MinecraftLocale.ZH_CN, "自动搭建后的结构检查失败：%s。")])
	private const val STRUCTURE_CHECK_FAILED = "gtpm.multiblock.autobuild.structure_check_failed"

	private fun finalizeSuccessfulBuilds(controller: MultiblockControllerMachine, results: ObjectList<StructureResult>, request: BatchRequest, plans: ObjectList<StructurePlan>, front: Direction) {
		val optionsByName = request.structures.associateByTo(Object2ObjectOpenHashMap(request.structures.size)) { it.structureName }
		for ([index, result] in results.withIndex()) {
			if (!result.success || result.mode != StructureOperation.BUILD) continue
			val options = optionsByName.getValue(result.structureName)
			val plan = plans[index]
			if (commitExactStructure(controller, options, plan, request.noHatchMode, front) || plan.cells.any { it.action == CellAction.SKIP }) continue
			val problems = ObjectArrayList(result.problems)
			problems.add(problem(controller.blockPos, STRUCTURE_CHECK_FAILED, result.structureName))
			results[index] = StructureResult(result.structureName, result.mode, false, result.placed, result.removed, problems)
		}
	}

	private fun failAll(plan: BatchPlan, problem: BuildProblem): BatchResult = failAll(plan, ObjectList.of(problem))

	private fun failAll(plan: BatchPlan, problems: ObjectList<BuildProblem>) = BatchResult.of(plan.executionOrder().mapTo(ObjectArrayList()) { failed(it, problems) })

	private fun failed(structure: StructurePlan, problems: ObjectList<BuildProblem>) = StructureResult(structure.structureName, structure.mode, false, 0, 0, problems)

	@TransPrefix(valuePrefix = "gtpm.multiblock.autobuild")
	@Variant("commit_material_failed", "Could not commit material for %s.", [Translation(MinecraftLocale.ZH_CN, "无法提交位置 %s 的材料。")])
	@Variant("invalid_reservation", "The material source returned an invalid reservation.", [Translation(MinecraftLocale.ZH_CN, "材料来源返回了无效预留。")])
	private class StructureWork(val player: ServerPlayer, val sessions: ObjectList<MaterialSource.Session>) {
		val clears = ObjectArrayList<PlannedCell>()
		val stateCorrections = ObjectArrayList<PlannedCell>()
		val placements = ObjectArrayList<Placement>()
		val problems = ObjectArrayList<BuildProblem>()
		var consumedPlacements = 0
		var refundStarted = false
		var activePlacement: Placement? = null
		var stateBeforePlacement: BlockState? = null
	}

	private class Placement(val cell: PlannedCell) {
		val reservations = ObjectArrayList<SourcedReservation>()
	}

	private class SourcedReservation(val sourceSession: MaterialSource.Session, val reservation: Reservation) {
		var commitAttempted = false
		var rejectedStacksDrained = 0
	}

	private class ExactPlaceContext(level: ServerLevel, player: ServerPlayer, stack: ItemStack, pos: BlockPos) :
		BlockPlaceContext(
			level,
			player,
			InteractionHand.MAIN_HAND,
			stack,
			BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false),
		) {
		init {
			replaceClicked = true
		}
	}
}
