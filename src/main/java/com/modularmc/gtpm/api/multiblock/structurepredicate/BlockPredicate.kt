package com.modularmc.gtpm.api.multiblock.structurepredicate

import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.MultiblockState
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.common.util.Lazy

import com.mojang.serialization.MapCodec
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

import java.util.function.Supplier

class BlockPredicate(blockIds: Supplier<ObjectList<Identifier>>) : StructurePredicate {
	override fun hasPositionDependencies(): Boolean = true
	override fun canReuseObservation(): Boolean = true
	private val resolvedBlockIds = Lazy.of(blockIds)
	private val resolvedBlocks = Lazy.of {
		this.blockIds.stream().map(::resolveBlock).collect(ObjectImmutableList.toList())
	}

	constructor(blockIds: ObjectList<Identifier>) : this(Supplier { blockIds })

	val blockIds: ObjectList<Identifier> get() = resolvedBlockIds.get()
	val blocks: ObjectList<Block> get() = resolvedBlocks.get()

	override fun type(): StructurePredicateType<*> = TYPE
	override fun candidates(): ObjectList<MultiblockBlockInfo> = blocks.stream().map(::MultiblockBlockInfo).collect(ObjectImmutableList.toList())
	override fun blockCandidates(): ObjectList<Block> = blocks
	override fun test(multiblockState: MultiblockState, mutateCount: Boolean): Boolean = blocks.contains(multiblockState.blockState.block)
	override fun hasAir(): Boolean = blocks.contains(Blocks.AIR)
	override fun equals(other: Any?): Boolean = other === this || (other is BlockPredicate && blockIds == other.blockIds)
	override fun hashCode(): Int = blockIds.hashCode()
	override fun toString(): String = "BlockPredicate[blockIds=$blockIds]"

	companion object {
		val TYPE: StructurePredicateType<BlockPredicate> by lazy { REGISTRATE.structurePredicate("block").codec(CODEC).register() }
		val CODEC: MapCodec<BlockPredicate> = PredicateCodecs.oneOrMore(Identifier.CODEC).fieldOf("ids").xmap(::BlockPredicate, BlockPredicate::blockIds)

		private fun resolveBlock(id: Identifier): Block {
			val block = BuiltInRegistries.BLOCK.getValue(id)
			if (id != BuiltInRegistries.BLOCK.getKey(block)) {
				throw IllegalStateException("Unknown block id in structure block predicate: $id")
			}
			return block
		}
	}
}
