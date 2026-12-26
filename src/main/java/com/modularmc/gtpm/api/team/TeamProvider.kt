package com.modularmc.gtpm.api.team

import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.util.Optional
import java.util.UUID

data class ExternalMember(val playerId: UUID, val role: String, val formal: Boolean)

data class ExternalTeamSnapshot(
	val provider: ResourceLocation,
	val externalId: String,
	val name: String,
	val members: List<ExternalMember>,
	val preferredLeader: Optional<UUID>,
	val revision: Long,
	val complete: Boolean = true,
)

/**
 * Supplies a stable external team snapshot to GTPM.
 *
 * Providers are registered during mod setup and queried on the logical server thread. A provider
 * must return formal membership facts only. Invitations, allies and display-only relationships
 * stay in the snapshot as non-formal entries or are omitted.
 */
interface TeamProvider {
	val id: ResourceLocation

	fun snapshot(server: MinecraftServer, externalId: String): ExternalTeamSnapshot?
}

/**
 * Registry for optional team integrations.
 *
 * The registry does not load provider classes by name. An integration registers a provider only
 * when its dependency is present, so a missing third-party mod leaves native teams available.
 */
object TeamProviderRegistry {
	private val providers = Object2ObjectOpenHashMap<ResourceLocation, TeamProvider>()

	@JvmStatic
	fun register(provider: TeamProvider) {
		check(providers.putIfAbsent(provider.id, provider) == null) { "Duplicate team provider ${provider.id}" }
	}

	@JvmStatic
	fun unregister(providerId: ResourceLocation) {
		providers.remove(providerId)
	}

	internal operator fun get(provider: ResourceLocation): TeamProvider? = providers[provider]
}
