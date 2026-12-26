package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM

import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.server.ServerStartingEvent

@EventBusSubscriber(modid = GTPM.MOD_ID)
object TeamEventListener {
	@JvmStatic
	@SubscribeEvent
	fun serverStarting(event: ServerStartingEvent) {
		TeamDirectory.get(event.server)
	}
}
