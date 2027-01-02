package com.modularmc.gtpm.api.multiblock.pattern.fragment

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternFragment

import net.minecraft.resources.Identifier

import org.jspecify.annotations.NullMarked

import java.util.concurrent.ConcurrentHashMap

/** Namespace-aware registry for reusable recursive fragments. */
@NullMarked
object FragmentRegistry {
	private val fragments = ConcurrentHashMap<Identifier, PatternFragment>()

	@JvmStatic
	fun register(id: Identifier, fragment: PatternFragment) {
		require(fragments.putIfAbsent(id, fragment) == null) {
			"Pattern fragment is already registered: $id"
		}
	}

	@JvmStatic
	fun require(id: Identifier): PatternFragment = fragments[id] ?: error("Unknown pattern fragment: $id")

	@JvmStatic
	fun clearForReload() {
		fragments.clear()
	}
}
