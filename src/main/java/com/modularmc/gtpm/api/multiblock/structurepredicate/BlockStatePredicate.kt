package com.modularmc.gtpm.api.multiblock.structurepredicate

import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.MultiblockState
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.Property

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import it.unimi.dsi.fastutil.objects.ObjectList

/** One block plus the properties actually constrained by this definition, shared by candidates and world matching. */
@JvmRecord
data class BlockStatePredicate(val block: Block, val properties: Map<String, String>) : StructurePredicate {
	override fun hasPositionDependencies(): Boolean = true
	override fun canReuseObservation(): Boolean = true
	private fun preview(): BlockState {
		var state = block.defaultBlockState()
		for ((name, value) in properties) {
			val property = block.stateDefinition.getProperty(name) ?: error("Unknown property $name")
			state = applyProperty(state, property, value)
		}
		return state
	}
	override fun type(): StructurePredicateType<*> = TYPE
	override fun candidateStates(): ObjectList<BlockState> = ObjectList.of(preview())
	override fun observeCandidate(candidateState: BlockState): PatternObservation = PatternObservation.of(
		candidateState.block == block && properties.all { (name, value) ->
			val property = block.stateDefinition.getProperty(name)
			property != null && property.getValue(value).orElse(null) == candidateState.getValue(property)
		},
	)
	override fun candidates(): ObjectList<MultiblockBlockInfo> = ObjectList.of(MultiblockBlockInfo(preview()))
	override fun blockCandidates(): ObjectList<Block> = ObjectList.of(block)
	override fun test(multiblockState: MultiblockState, mutateCount: Boolean): Boolean = observeCandidate(multiblockState.blockState).matched
	override fun hasAir(): Boolean = observeCandidate(Blocks.AIR.defaultBlockState()).matched

	companion object {
		val TYPE: StructurePredicateType<BlockStatePredicate> by lazy { REGISTRATE.structurePredicate("block_state").codec(CODEC).register() }
		val CODEC: MapCodec<BlockStatePredicate> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(BlockStatePredicate::block),
				Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("properties", emptyMap()).forGetter(BlockStatePredicate::properties),
			).apply(instance, ::BlockStatePredicate)
		}
		private fun <T : Comparable<T>> applyProperty(state: BlockState, property: Property<T>, value: String): BlockState = state.setValue(property, property.getValue(value).orElseThrow { IllegalArgumentException("Unknown value '$value' for ${property.name}") })
	}
}
