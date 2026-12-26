package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM

import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent

@EventBusSubscriber(modid = GTPM.MOD_ID)
object TeamEventListener {
	@JvmStatic
	@SubscribeEvent
	fun serverStarted(event: ServerStartedEvent) {
		TeamDirectory.get(event.server).bindings.start(event.server)
	}

	@JvmStatic
	@SubscribeEvent
	fun tick(event: ServerTickEvent.Post) {
		TeamDirectory.get(event.server).bindings.tick(event.server)
	}
}
