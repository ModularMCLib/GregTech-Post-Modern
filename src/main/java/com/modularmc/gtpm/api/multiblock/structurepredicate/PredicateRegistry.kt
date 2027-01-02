package com.modularmc.gtpm.api.multiblock.structurepredicate

import com.modularmc.gtpm.api.registry.GTRegistries

import net.minecraft.resources.Identifier

/** Setup registers actual codec/compiler entries; reload compilation only reads the published registry. */
object PredicateRegistry {
	@JvmStatic
	fun require(id: Identifier): PredicateType<*> = find(id) ?: error("Unknown predicate type: $id")

	fun find(id: Identifier): PredicateType<*>? = GTRegistries.lookup(GTRegistries.PREDICATE_TYPES, id)
}
