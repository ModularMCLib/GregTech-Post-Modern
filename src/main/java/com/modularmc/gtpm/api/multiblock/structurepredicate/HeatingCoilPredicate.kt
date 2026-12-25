package com.modularmc.gtpm.api.multiblock.structurepredicate

import com.modularmc.gtpm.api.GTCEuAPI
import com.modularmc.gtpm.api.multiblock.MultiblockState
import com.modularmc.gtpm.api.multiblock.autobuild.BlockCategories
import com.modularmc.gtpm.api.multiblock.error.PatternStringError
import com.modularmc.gtpm.api.multiblock.error.StructureIssue
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternDiagnostic
import com.modularmc.gtpm.common.data.GTStructureTiers.COIL
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE

import net.minecraft.world.level.block.state.BlockState

import com.mojang.serialization.MapCodec
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectList

enum class HeatingCoilPredicate : CategoryPredicate {
	INSTANCE,
	;

	override fun hasPositionDependencies(): Boolean = true

	override val category: String = BlockCategories.HEATING_COILS
	override fun type(): StructurePredicateType<*> = TYPE
	override fun diagnose(state: MultiblockState, failure: PatternDiagnostic): PatternDiagnostic {
		val actual = observeCandidate(state.blockState)
		val mixed = actual.matched && state.facts.get<Any>(COIL.key) != actual.properties[COIL.key]
		val issue = if (mixed) {
			StructureIssue.mixed(failure, StructureIssue.text("coils"))
		} else {
			StructureIssue.mismatch(failure, state.predicate.description(state, failure.actual?.block))
		}
		return failure.copy(issue = issue)
	}

	override fun observeCandidate(candidateState: BlockState): PatternObservation {
		val stats = GTCEuAPI.HEATING_COILS.entries.firstOrNull { it.value.get() == candidateState.block }?.key
			?: return PatternObservation.of(false)
		val properties = Object2ObjectLinkedOpenHashMap<String, Any>()
		properties[COIL.key] = stats
		properties["coil.temperature"] = stats.coilTemperature
		properties["coil.tier"] = stats.tier
		return PatternObservation.of(true, ObjectList.of("coil"), properties)
	}

	override fun observePosition(state: MultiblockState): PatternObservation {
		val observed = observeCandidate(state.blockState)
		if (!observed.matched) return observed
		val current = state.facts.get<Any>(COIL.key)
		return if (current == null || current == observed.properties[COIL.key]) observed else PatternObservation.of(false)
	}
	override fun acceptPosition(state: MultiblockState, observation: PatternObservation): Boolean {
		if (!observation.matched) return false
		state.facts.getOrPut(COIL.key, observation.properties[COIL.key]!!)
		return true
	}

	override fun test(multiblockState: MultiblockState, mutateCount: Boolean): Boolean {
		for ((stats, block) in GTCEuAPI.HEATING_COILS.entries) {
			if (!multiblockState.blockState.`is`(block.get())) continue
			val currentCoil: Any = multiblockState.facts.getOrPut(COIL.key, stats)
			if (currentCoil != stats) {
				multiblockState.setError(PatternStringError("gtpm.multiblock.pattern.error.coils"))
				return false
			}
			return true
		}
		return false
	}

	companion object {
		val TYPE: StructurePredicateType<HeatingCoilPredicate> by lazy { REGISTRATE.structurePredicate("coil").codec(CODEC).register() }

		@JvmField
		val CODEC: MapCodec<HeatingCoilPredicate> = MapCodec.unit(INSTANCE)
	}
}
