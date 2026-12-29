package com.modularmc.gtpm.api.multiblock.autobuild

import com.modularmc.gtpm.api.registry.GTRegistries

import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Filter before opening any storage. Execution must use the exact bindings that produced the preview. */
internal fun MaterialRequest.bindSources(player: ServerPlayer, enabled: (ResourceLocation) -> Boolean = { true }): ObjectList<MaterialRequest.Result> {
	val registry = GTRegistries.MATERIAL_SOURCES
	val selected = bindings
	if (selected != null) {
		return selected.mapTo(ObjectArrayList(selected.size)) { binding ->
			select(binding.providerId, binding)
			checkNotNull(registry.get(binding.providerId)).provider.request(player, this)
		}
	}
	val providers = registry.stream().sorted(compareBy { it.priority }).collect(ObjectArrayList.toList())
	val results = ObjectArrayList<MaterialRequest.Result>(providers.size)
	for (registration in providers) {
		val id = checkNotNull(registry.getKey(registration))
		if (!enabled(id)) continue
		select(id, null)
		results.add(registration.provider.request(player, this))
	}
	return results
}
