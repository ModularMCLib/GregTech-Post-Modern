package com.modularmc.gtpm.api.multiblock.preview

import com.modularmc.gtpm.api.block.MetaMachineBlock
import com.modularmc.gtpm.api.block.property.GTBlockStateProperties.UPWARDS_FACING
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlan
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchResolution
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PatternCellKey
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PlannedBlockInfo
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.serialization.StreamFieldCodec

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Immutable result of resolving a structure. Only bound results include actual stock and installed block states. */
@JvmRecord
data class ResolvedStructure(val definitionId: Identifier, val fingerprint: String, val availabilityKnown: Boolean, val structures: ObjectList<Structure>, val cells: ObjectList<Cell>, val materials: ObjectList<Material>) {
	fun verticalBounds(): IntArray {
		if (cells.isEmpty()) return intArrayOf(0, 0)
		var low = Int.MAX_VALUE
		var high = Int.MIN_VALUE
		for (cell in cells) {
			low = minOf(low, cell.relativePos.y)
			high = maxOf(high, cell.relativePos.y)
		}
		return intArrayOf(low, high)
	}

	enum class Mode { BUILD, DEMOLISH }

	@JvmRecord
	data class Structure(val name: String, val mode: Mode)

	@JvmRecord
	data class Cell(val relativePos: BlockPos, val worldPos: BlockPos?, val contributions: ObjectList<Contribution>, val conflict: Boolean) {
		fun state() = representative().targetState
		fun renderState() = renderRepresentative().targetState
		fun renderInfo() = renderRepresentative().renderInfo

		/** A wildcard cannot mask the last actual target. */
		fun representative(): Contribution = contributions.lastOrNull { it.action != CellAction.IGNORE_ANY } ?: contributions.last()

		/** A conflict must remain selectable even if every target is air. */
		fun renderRepresentative(): Contribution {
			val last = representative()
			if (!conflict || !last.targetState.isAir) return last
			return contributions.lastOrNull { (val targetState, val action) -> action != CellAction.IGNORE_ANY && !targetState.isAir }
				?: last.copy(targetState = conflictMarker.blockState, renderInfo = conflictMarker)
		}

		fun contributorNames(): ObjectList<String> = contributions.stream().map { it.structureName }.distinct().collect(ObjectImmutableList.toList())
		fun controller() = contributions.any { it.action == CellAction.CONTROLLER }
		fun demolitionTarget() = contributions.any { it.action == CellAction.DEMOLISH_CANDIDATE }
	}

	@JvmRecord
	data class Contribution(val structureName: String, val cellKey: PatternCellKey, val relativePos: BlockPos, val targetState: BlockState, val action: CellAction, val requiredDirection: Direction?, val renderInfo: RenderInfo, val hatchReplaceable: Boolean, val installed: BlockState?)

	/** Local previews keep the initializer. The network carries only block state and item components. */
	class RenderInfo internal constructor(val blockState: BlockState, internal val hasBlockEntity: Boolean, private val stack: ItemStack, private val local: PlannedBlockInfo? = null) {
		internal constructor(info: PlannedBlockInfo) : this(info.blockState(), info.hasBlockEntity(), info.itemStack(), info)

		fun itemStack(): ItemStack = stack.copy()

		fun createBlockInfo(): MultiblockBlockInfo = local?.createBlockInfo() ?: MultiblockBlockInfo(blockState, hasBlockEntity, stack.copy(), null)

		internal fun createBlockInfo(level: LevelAccessor, pos: BlockPos, rotation: Rotation): MultiblockBlockInfo {
			if (rotation == Rotation.NONE) return createBlockInfo()
			var rotated = blockState.rotate(level, pos, rotation)
			val block = blockState.block
			if (block is MetaMachineBlock && blockState.hasProperty(UPWARDS_FACING) && block.getFrontFacing(blockState).axis.isVertical) {
				rotated = rotated.setValue(UPWARDS_FACING, rotation.rotate(blockState.getValue(UPWARDS_FACING)))
			}
			return local?.withState(rotated)?.createBlockInfo() ?: MultiblockBlockInfo(rotated, hasBlockEntity, stack.copy(), null)
		}

		override fun equals(other: Any?): Boolean = this === other || (
			other is RenderInfo && blockState == other.blockState &&
				hasBlockEntity == other.hasBlockEntity && ItemStack.isSameItemSameComponents(stack, other.stack)
			)

		override fun hashCode() = 31 * (31 * blockState.hashCode() + hasBlockEntity.hashCode()) + ItemStack.hashItemAndComponents(stack)
	}

	@JvmRecord
	data class Material(private val items: ObjectList<ItemStack>, val required: Long, val available: Long, val missing: Long, val unlimited: Boolean, val structures: ObjectList<StructureAmount>) {
		fun candidates(): ObjectList<ItemStack> = items.stream().map(ItemStack::copy).collect(ObjectImmutableList.toList())
		fun displayStack(): ItemStack = items.first().copyWithCount(required.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
	}

	@JvmRecord
	data class StructureAmount(val structureName: String, val required: Long)

	companion object {
		private val conflictMarker by lazy(LazyThreadSafetyMode.PUBLICATION) {
			RenderInfo(PlannedBlockInfo.from(Blocks.WHITE_STAINED_GLASS.defaultBlockState()))
		}

		@JvmField
		val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, ResolvedStructure> = PreviewStreamCodec

		@JvmField
		val CODEC: ContextualFieldCodec<ResolvedStructure> = object : ContextualFieldCodec<ResolvedStructure> {
			override fun codec(context: ContextualFieldCodec.Context<ResolvedStructure>) = StreamFieldCodec.create(STREAM_CODEC, (context.holder as ItemSyncHolder).registries)

			override fun isImmutable() = true
		}

		init {
			FieldCodecs.registerContextual(ResolvedStructure::class.java, CODEC)
		}

		fun canonical(definitionId: Identifier, plan: BatchPlan) = PreviewProjection.create(definitionId, plan, null)

		fun bound(definitionId: Identifier, resolved: BatchResolution) = PreviewProjection.create(definitionId, resolved.plan, resolved)
	}
}
