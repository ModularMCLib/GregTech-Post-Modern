package com.modularmc.gtpm.api.machine.multiblock

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.multiblock.autobuild.BuildProblem
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialSource
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialSource.Reservation
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialSources
import com.modularmc.gtpm.api.multiblock.autobuild.batch.*
import com.modularmc.gtpm.api.multiblock.autobuild.plan.*
import com.modularmc.gtpm.common.machine.owner.MachineOwner
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import it.unimi.dsi.fastutil.objects.*
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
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

import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.position
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner.Companion.problem

/** Executes an already resolved batch without selecting new candidates. */
@TransVariants(
	keyPrefix = "gtpm.multiblock.autobuild",
	value = [Variant(
		id = "blocked",
		source = "Target position is blocked: %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "目标位置被阻挡：%s。")]
	), Variant(
		id = "break_event_denied",
		source = "A block-break event denied automatic building at %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方块破坏事件拒绝了对 %s 的自动搭建操作。")]
	), Variant(
		id = "controller_changed",
		source = "The bound multiblock controller changed before execution.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "绑定的多方块主机在执行前已发生变化。")]
	), Variant(
		id = "controller_protected",
		source = "The controller cannot be removed.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "不能移除多方块主机。")]
	), Variant(
		id = "controller_unloaded",
		source = "The bound multiblock controller is not loaded.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "绑定的多方块主机未加载。")]
	), Variant(
		id = "demolition_failed",
		source = "Could not demolish block at %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无法拆除位置 %s 的方块。")]
	), Variant(
		id = "direction_update_failed",
		source = "Could not apply the required block direction at %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无法在 %s 应用所需的方块朝向。")]
	), Variant(
		id = "extraction_changed",
		source = "Reserved material became unavailable during extraction for %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "提取 %s 所需材料时，预留材料已不可用。")]
	), Variant(
		id = "not_placeable",
		source = "%s cannot be placed.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s 无法放置。")]
	), Variant(
		id = "permission_denied",
		source = "No permission at %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "没有权限操作 %s。")]
	), Variant(
		id = "place_failed",
		source = "Could not place block at %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无法在 %s 放置方块。")]
	), Variant(
		id = "rejected_stacks",
		source = "A material source returned unexpected stacks during its transaction.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "材料来源在事务中返回了意外物品。")]
	), Variant(
		id = "server_only",
		source = "Auto-build can only run on the server.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建只能在服务端执行。")]
	), Variant(
		id = "spectator_denied",
		source = "Spectators cannot execute automatic building.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "旁观者不能执行自动搭建。")]
	), Variant(
		id = "stale_plan",
		source = "The automatic-build preview changed before execution.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建预览在执行前已发生变化。")]
	), Variant(
		id = "structure_check_failed",
		source = "Auto-built structure failed final pattern check: %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建后的结构检查失败：%s。")]
	), Variant(
		id = "too_far",
		source = "The player is too far from the bound multiblock controller.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "玩家距离绑定的多方块主机过远。")]
	), Variant(
		id = "unbreakable",
		source = "Target block is unbreakable: %s.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "目标方块不可破坏：%s。")]
	)]
)
internal object BatchExecutor {
    @JvmStatic
    fun execute(
        controller: MultiblockControllerMachine, player: ServerPlayer, request: BatchRequest, plan: BatchPlan, expectedFingerprint: Long
    ): BatchResult {
        validateTarget(controller, player)?.let { return failAll(plan, it) }
        if (plan.fingerprint != expectedFingerprint) return failAll(plan, problem(controller.blockPos, "gtpm.multiblock.autobuild.stale_plan"))
        if (plan.sharedProblems.isNotEmpty()) return failAll(plan, plan.sharedProblems)
        val optionsByName = Object2ObjectLinkedOpenHashMap<String, StructureRequest>()
        for (options in request.structures) optionsByName[options.structureName] = options
        val order = plan.executionOrder()
        val results = order.mapTo(ObjectArrayList(order.size)) { executeStructure(controller, player, request, it) }
        finalizeSuccessfulBuilds(controller, results, optionsByName, order)
        return BatchResult.of(results)
    }

    @JvmStatic
    fun validateTarget(controller: MultiblockControllerMachine, player: ServerPlayer): BuildProblem? {
        val pos = controller.blockPos
        val level = player.level()
        return when {
            player.isSpectator -> problem(pos, "gtpm.multiblock.autobuild.spectator_denied")
            level !is ServerLevel || controller.level !== level -> problem(pos, "gtpm.multiblock.autobuild.invalid_target_level")
            !level.server.isSameThread -> problem(pos, "gtpm.multiblock.autobuild.server_only")
            !level.isLoaded(pos) -> problem(pos, "gtpm.multiblock.autobuild.controller_unloaded")
            MetaMachine.getMachine(level, pos) !== controller -> problem(pos, "gtpm.multiblock.autobuild.controller_changed")
            player.distanceToSqr(Vec3.atCenterOf(pos)) > 64 -> problem(pos, "gtpm.multiblock.autobuild.too_far")
            !level.mayInteract(player, pos) || !MachineOwner.canBreakOwnerMachine(player, controller) ->
                problem(pos, "gtpm.multiblock.autobuild.permission_denied", position(pos))
            else -> null
        }
    }

    private fun executeStructure(
        controller: MultiblockControllerMachine,
        player: ServerPlayer,
        request: BatchRequest,
        structure: StructurePlan
    ): StructureResult {
        if (!structure.problems.isEmpty()) {
            return failed(structure, structure.problems)
        }
        val level = player.serverLevel()

        val sessions = ObjectArrayList<MaterialSource.Session>()
        val bindings: ObjectList<MaterialRequest.Result> = ObjectArrayList<MaterialRequest.Result>()
        for (binding in request.materialSources) {
            val source = binding.source
            val session = source.openSession()
            val sessionProblem = session.problem()
            if (sessionProblem != null) continue
            sessions.add(session)
            bindings.add(
                MaterialRequest.Result(
                    binding.providerId, source, session,
                    binding.excludedContainer, binding.materials
                )
            )
        }
        val work = assess(controller, player, level, request, structure, sessions)
        if (!work.problems.isEmpty()) {
            return failed(structure, work.problems)
        }
        if (!player.isCreative() && !reserveMaterials(player, bindings, work)) {
            return failed(structure, work.problems)
        }
        if (!approveClears(player, level, work)) {
            return failed(structure, work.problems)
        }
        try {
            if (!commitMaterials(controller.blockPos, work)) {
                refundCommitted(controller.blockPos, work, 0)
                return failed(structure, work.problems)
            }

            val removed = clearBlocks(controller, player, level, structure, work)
            if (!work.problems.isEmpty()) {
                refundCommitted(controller.blockPos, work, 0)
                return StructureResult(
                    structure.structureName, structure.mode, false, 0, removed,
                    work.problems
                )
            }
            if (!applyStateCorrections(level, work)) {
                refundCommitted(controller.blockPos, work, 0)
                return StructureResult(
                    structure.structureName, structure.mode, false, 0, removed,
                    work.problems
                )
            }
            val placed = placeBlocks(player, level, work)
            if (!work.problems.isEmpty()) {
                refundCommitted(controller.blockPos, work, work.consumedPlacements)
                controller.invalidateStructure(structure.structureName)
                return StructureResult(
                    structure.structureName, structure.mode, false, placed, removed,
                    work.problems
                )
            }

            if (structure.mode == StructureOperation.DEMOLISH) {
                if (removed > 0) controller.invalidateStructure(structure.structureName)
                return StructureResult(
                    structure.structureName, structure.mode, true, 0, removed,
                    ObjectList.of<BuildProblem>()
                )
            }
            return StructureResult(
                structure.structureName, structure.mode, true, placed, removed,
                ObjectList.of<BuildProblem>()
            )
        } catch (exception: RuntimeException) {
            GTPM.LOGGER.error(
                "Automatic-build transaction failed for {} at {}", structure.structureName,
                controller.blockPos, exception
            )
            val active = work.activePlacement
            if (active != null) {
                val actual: BlockState = level.getBlockState(checkNotNull(active.cell.worldPos))
                if (actual != work.stateBeforePlacement && actual.`is`(active.cell.blockState.getBlock())) {
                    work.consumedPlacements++
                }
            }
            try {
                refundCommitted(controller.blockPos, work, work.consumedPlacements)
            } catch (refundException: RuntimeException) {
                exception.addSuppressed(refundException)
                GTPM.LOGGER.error(
                    "Automatic-build compensation failed for {} at {}", structure.structureName,
                    controller.blockPos, refundException
                )
            }
            controller.invalidateStructure(structure.structureName)
            throw exception
        }
    }

    private fun assess(
        controller: MultiblockControllerMachine, player: ServerPlayer,
        level: ServerLevel, request: BatchRequest,
        structure: StructurePlan,
        sessions: ObjectList<MaterialSource.Session>
    ): StructureWork {
        val work = StructureWork(player, sessions)
        for (cell in structure.cells) {
            val pos = cell.worldPos
            if (pos == null || !level.isLoaded(pos)) {
                work.problems.add(
                    problem(
                        pos,
                        "gtpm.multiblock.autobuild.unloaded", position(pos)
                    )
                )
                return work
            }
            if (cell.action == CellAction.CONTROLLER || cell.action == CellAction.IGNORE_ANY || cell.action == CellAction.SKIP) {
                continue
            }
            val current = level.getBlockState(pos)
            if (current !== cell.observedState) {
                work.problems.add(problem(pos, "gtpm.multiblock.autobuild.stale_plan"))
                return work
            }
            if (structure.mode == StructureOperation.DEMOLISH) {
                if (cell.action == CellAction.DEMOLISH_CANDIDATE && !current.isAir()) {
                    val clearProblem = validateClear(controller, player, level, pos, current)
                    if (clearProblem != null) {
                        work.problems.add(clearProblem)
                        return work
                    }
                    work.clears.add(cell)
                }
                continue
            }
            if (cell.blockState.isAir()) {
                if (!current.isAir()) {
                    if (!request.scope.replace) {
                        work.problems.add(
                            problem(
                                pos,
                                "gtpm.multiblock.autobuild.blocked", position(pos)
                            )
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
            if (cell.action == CellAction.UPDATE_DIRECTION &&
                current.`is`(cell.blockState.getBlock())
            ) {
                val correctionProblem = validateStateCorrection(player, level, pos, cell)
                if (correctionProblem != null) {
                    work.problems.add(correctionProblem)
                    return work
                }
                work.stateCorrections.add(StateCorrection(pos, cell.blockState))
                continue
            }
            val replaceable = current.isAir() || current.canBeReplaced()
            if (!current.isAir() && !request.scope.replace) {
                work.problems.add(
                    problem(
                        pos,
                        "gtpm.multiblock.autobuild.blocked", position(pos)
                    )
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
            if (materialKey == null || materialKey.prototype().getItem() !is BlockItem) {
                work.problems.add(
                    problem(
                        pos,
                        "gtpm.multiblock.autobuild.no_candidate", position(pos)
                    )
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

    private fun reserveMaterials(
        player: ServerPlayer, bindings: ObjectList<MaterialRequest.Result>,
        work: StructureWork
    ): Boolean {
        val demands: ObjectList<MaterialRequest.Demand> =
            ObjectArrayList<MaterialRequest.Demand>(work.placements.size)
        for (placement in work.placements) {
            demands.add(MaterialRequest.Demand(placement.cell.materialKey, 1))
        }
        val excluded = bindings.firstOrNull()?.excludedContainer ?: ItemStack.EMPTY
        val request = MaterialRequest(demands, excluded, bindings)
        for (result in MaterialSources.request(player, request)) {
            val session = result.session
            for (allocation in result.materials.allocations) {
                work.placements.get(allocation.demandIndex).reservations
                    .add(SourcedReservation(checkNotNull(session), allocation.reservation))
            }
        }
        val missing = request.firstUnfulfilled()
        if (missing >= 0) {
            val pos = work.placements.get(missing).cell.worldPos
            work.problems.add(
                problem(
                    pos,
                    "gtpm.multiblock.autobuild.missing_material", position(pos)
                )
            )
            return false
        }
        return true
    }

    private fun approveClears(player: ServerPlayer, level: ServerLevel, work: StructureWork): Boolean {
        for (cell in work.clears) {
            val pos = checkNotNull(cell.worldPos)
            val state = level.getBlockState(pos)
            if (state != cell.observedState) {
                work.problems.add(problem(pos, "gtpm.multiblock.autobuild.stale_plan"))
                return false
            }
            if (!state.isAir() && CommonHooks.fireBlockBreak(
                    level, player.gameMode.getGameModeForPlayer(), player,
                    pos, state
                ).isCanceled()
            ) {
                work.problems.add(
                    problem(
                        pos,
                        "gtpm.multiblock.autobuild.break_event_denied", position(pos)
                    )
                )
                return false
            }
        }
        return true
    }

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
                if (!work.problems.isEmpty()) return false
                if (!result.complete()) {
                    work.problems.add(
                        problem(
                            placement.cell.worldPos,
                            "gtpm.multiblock.autobuild.extraction_changed",
                            position(placement.cell.worldPos)
                        )
                    )
                    return false
                }
            }
        }
        return true
    }

    private fun clearBlocks(
        controller: MultiblockControllerMachine, player: ServerPlayer, level: ServerLevel,
        structure: StructurePlan, work: StructureWork
    ): Int {
        if (work.clears.isEmpty()) return 0
        var removed = 0
        val match = if (structure.mode == StructureOperation.DEMOLISH) StructureCellMatcher(
            controller,
            structure.structureName,
            structure.flipped
        ) else null
        match.use { matcher ->
            for (cell in work.clears) {
                val pos = checkNotNull(cell.worldPos)
                val state = level.getBlockState(pos)
                if (state.isAir()) continue
                // Break callbacks and earlier removals can change a later position after preflight.
                if (state != cell.observedState || matcher != null && !matcher.matches(pos, cell.predicate)) {
                    work.problems.add(problem(pos, "gtpm.multiblock.autobuild.stale_plan"))
                    return removed
                }
                val drops = Block.getDrops(
                    state, level, pos, level.getBlockEntity(pos), player,
                    player.getMainHandItem()
                )
                if (!level.destroyBlock(pos, false, player)) {
                    work.problems.add(
                        problem(
                            pos,
                            "gtpm.multiblock.autobuild.demolition_failed", position(pos)
                        )
                    )
                    return removed
                }
                for (drop in drops) insertOrDrop(work, drop, null)
                removed++
            }
        }
        return removed
    }

    private fun applyStateCorrections(level: ServerLevel, work: StructureWork): Boolean {
        for (correction in work.stateCorrections) {
            if (!level.setBlock(
                    correction.pos, correction.state,
                    Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE
                ) || level.getBlockState(correction.pos) != correction.state
            ) {
                work.problems.add(
                    problem(
                        correction.pos,
                        "gtpm.multiblock.autobuild.direction_update_failed", position(correction.pos)
                    )
                )
                return false
            }
        }
        return true
    }

    private fun placeBlocks(player: ServerPlayer, level: ServerLevel, work: StructureWork): Int {
        var placed = 0
        for (placement in work.placements) {
            val cell = placement.cell
            val pos = checkNotNull(cell.worldPos)
            val stack = checkNotNull(cell.materialKey).prototype()
            val item = stack.item
            if (item !is BlockItem) {
                work.problems.add(problem(pos, "gtpm.multiblock.autobuild.not_placeable", position(pos)))
                return placed
            }
            fun failure(): Int {
                work.problems.add(problem(pos, "gtpm.multiblock.autobuild.place_failed", position(pos)))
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

    private fun refundCommitted(
        fallbackPos: BlockPos, work: StructureWork,
        consumedPlacements: Int
    ) {
        if (work.refundStarted) return
        work.refundStarted = true
        for (index in consumedPlacements..<work.placements.size) {
            val placement = work.placements.get(index)
            for (sourced in placement.reservations) {
                if (!sourced.commitAttempted) {
                    drainRejectedStacks(fallbackPos, work, sourced)
                    continue
                }
                val rollback = sourced.reservation.rollback()
                val restored = rollback.restored
                var remainder = rollback.requested - restored
                while (remainder-- > 0) {
                    insertOrDrop(
                        work, sourced.reservation.key().prototype(),
                        sourced.sourceSession
                    )
                }
                drainRejectedStacks(fallbackPos, work, sourced)
                if (rollback.problem != null || restored < rollback.requested) {
                    val rollbackProblem = rollback.problem ?: problem(fallbackPos, "gtpm.multiblock.autobuild.refund_failed")
                    GTPM.LOGGER.error(
                        "Failed to return automatic-build material at {}: {}", fallbackPos,
                        rollbackProblem.message.getString()
                    )
                    work.problems.add(rollbackProblem)
                }
            }
        }
    }

    private fun drainRejectedStacks(
        fallbackPos: BlockPos, work: StructureWork,
        sourced: SourcedReservation
    ) {
        val rejected = sourced.reservation.rejectedStacks()
        if (rejected.size <= sourced.rejectedStacksDrained) return
        for (index in sourced.rejectedStacksDrained..<rejected.size) {
            val stack = rejected.get(index)
            if (stack.isEmpty()) continue
            insertOrDrop(work, stack, sourced.sourceSession)
        }
        val newlyRejected = rejected.size - sourced.rejectedStacksDrained
        sourced.rejectedStacksDrained = rejected.size
        val problem = problem(
            fallbackPos,
            "gtpm.multiblock.autobuild.rejected_stacks"
        )
        GTPM.LOGGER.error(
            "Material source returned {} rejected stack(s) during automatic building at {}",
            newlyRejected, fallbackPos
        )
        work.problems.add(problem)
    }

    private fun insertOrDrop(
        work: StructureWork, stack: ItemStack,
        excludedSource: MaterialSource.Session?
    ) {
        var remainder = stack.copy()
        for (index in work.sessions.indices.reversed()) {
            val session = work.sessions.get(index)
            if (session === excludedSource) continue
            if (remainder.isEmpty()) return
            remainder = session.insert(remainder, false)
        }
        if (!remainder.isEmpty()) {
            val player = work.player
            val dropped = ItemEntity(
                player.serverLevel(), player.getX(), player.getY(), player.getZ(),
                remainder, 0.0, 0.0, 0.0
            )
            dropped.setDefaultPickUpDelay()
            player.serverLevel().addFreshEntity(dropped)
        }
    }

    private fun validateClear(
        controller: MultiblockControllerMachine,
        player: ServerPlayer, level: ServerLevel,
        pos: BlockPos, state: BlockState
    ): BuildProblem? {
        if (pos == controller.blockPos) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.controller_protected"
            )
        }
        if (!level.isLoaded(pos)) {
            return problem(
                pos, "gtpm.multiblock.autobuild.unloaded",
                position(pos)
            )
        }
        if (!level.mayInteract(player, pos) ||
            !player.mayUseItemAt(pos.relative(Direction.UP), Direction.UP, player.getMainHandItem())
        ) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.permission_denied", position(pos)
            )
        }
        val machine = if (state.hasBlockEntity()) level.getBlockEntity(pos) else null
        if (machine is MetaMachine && !MachineOwner.canBreakOwnerMachine(player, machine)) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.permission_denied", position(pos)
            )
        }
        if (state.getDestroySpeed(level, pos) < 0) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.unbreakable", position(pos)
            )
        }
        return null
    }

    private fun validateStateCorrection(
        player: ServerPlayer, level: ServerLevel,
        pos: BlockPos, cell: PlannedCell
    ): BuildProblem? {
        val stack = cell.materialKey?.prototype() ?: player.mainHandItem
        if (!level.mayInteract(player, pos) ||
            !player.mayUseItemAt(pos.relative(Direction.UP), Direction.UP, stack)
        ) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.permission_denied", position(pos)
            )
        }
        val machine = level.getBlockEntity(pos)
        if (machine is MetaMachine && !MachineOwner.canBreakOwnerMachine(player, machine)) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.permission_denied", position(pos)
            )
        }
        if (!cell.blockState.canSurvive(level, pos) ||
            !level.isUnobstructed(cell.blockState, pos, CollisionContext.of(player))
        ) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.not_placeable", position(pos)
            )
        }
        return null
    }

    private fun validatePlacement(
        player: ServerPlayer, level: ServerLevel,
        pos: BlockPos, cell: PlannedCell, willClear: Boolean
    ): BuildProblem? {
        val stack = checkNotNull(cell.materialKey).prototype()
        val blockItem = stack.item
        if (blockItem !is BlockItem || !blockItem.block.isEnabled(level.enabledFeatures()) || blockItem.block !== cell.blockState.block) {
            return problem(
                pos, "gtpm.multiblock.autobuild.not_placeable",
                position(pos)
            )
        }
        if (!level.mayInteract(player, pos) ||
            !player.mayUseItemAt(pos.relative(Direction.UP), Direction.UP, stack)
        ) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.permission_denied", position(pos)
            )
        }
        val context: BlockPlaceContext = ExactPlaceContext(level, player, stack, pos)
        if (!willClear && !context.canPlace()) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.not_placeable", position(pos)
            )
        }
        val updated: BlockPlaceContext? = blockItem.updatePlacementContext(context)
        if (updated == null) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.not_placeable", position(pos)
            )
        }
        val placementState: BlockState? = blockItem.getBlock().getStateForPlacement(updated)
        if (placementState == null || !cell.blockState.canSurvive(level, pos) || !level.isUnobstructed(
                cell.blockState,
                pos,
                CollisionContext.of(player)
            )
        ) {
            return problem(
                pos,
                "gtpm.multiblock.autobuild.not_placeable", position(pos)
            )
        }
        return null
    }

    private fun commitExactStructure(
        controller: MultiblockControllerMachine,
        options: StructureRequest
    ): Boolean {
        val pattern = controller.getPattern(options.structureName)
        if (options.repetitions.size != pattern.getRepeatDescriptors().size) return false
        val repetitions = options.repetitions.toIntArray()
        pattern.beginExactCheck(
            controller.getMultiblockState(options.structureName),
            controller.getFrontFacing(), controller.getUpwardsFacing(), options.flipMode, repetitions,
            options.choices
        ).use { check ->
            val matched = check.finish()
            return controller.commitStructure(check.state, matched)
        }
    }

    private fun finalizeSuccessfulBuilds(
        controller: MultiblockControllerMachine,
        results: ObjectList<StructureResult>,
        optionsByName: Object2ObjectMap<String, StructureRequest>,
        plans: ObjectList<StructurePlan>
    ) {
        for (index in results.indices) {
            val result = results.get(index)
            if (!result.success || result.mode != StructureOperation.BUILD) continue
            val options = optionsByName.getValue(result.structureName)
            if (!commitExactStructure(controller, options) &&
                plans[index].cells.none { it.action == CellAction.SKIP }
            ) {
                val problems = ObjectArrayList<BuildProblem>(result.problems)
                problems.add(
                    problem(
                        controller.blockPos,
                        "gtpm.multiblock.autobuild.structure_check_failed", result.structureName
                    )
                )
                results.set(
                    index, StructureResult(
                        result.structureName, result.mode, false,
                        result.placed, result.removed, problems
                    )
                )
            }
        }
    }

    private fun failAll(plan: BatchPlan, problem: BuildProblem): BatchResult {
        return failAll(plan, ObjectList.of<BuildProblem>(problem))
    }

    private fun failAll(plan: BatchPlan, problems: ObjectList<BuildProblem>) =
        BatchResult.of(plan.executionOrder().mapTo(ObjectArrayList()) { failed(it, problems) })

    private fun failed(structure: StructurePlan, problems: ObjectList<BuildProblem>) =
        StructureResult(structure.structureName, structure.mode, false, 0, 0, problems)

    private class StructureWork(val player: ServerPlayer, val sessions: ObjectList<MaterialSource.Session>) {
        val clears = ObjectArrayList<PlannedCell>()
        val stateCorrections = ObjectArrayList<StateCorrection>()
        val placements = ObjectArrayList<Placement>()
        val problems = ObjectArrayList<BuildProblem>()
        var consumedPlacements = 0
        var refundStarted = false
        var activePlacement: Placement? = null
        var stateBeforePlacement: BlockState? = null
    }

    private class StateCorrection(val pos: BlockPos, val state: BlockState)

    private class Placement(val cell: PlannedCell) {
        val reservations = ObjectArrayList<SourcedReservation>()
    }

    private class SourcedReservation(val sourceSession: MaterialSource.Session, val reservation: Reservation) {
        var commitAttempted = false
        var rejectedStacksDrained = 0
    }

    private class ExactPlaceContext(level: ServerLevel, player: ServerPlayer, stack: ItemStack, pos: BlockPos) :
        BlockPlaceContext(
            level, player, InteractionHand.MAIN_HAND, stack,
            BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)
        ) {
        init {
            replaceClicked = true
        }
    }
}
