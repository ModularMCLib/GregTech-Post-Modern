package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM

import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent

@EventBusSubscriber(modid = GTPM.MOD_ID)
object TeamEventListener {
	@JvmStatic
	@SubscribeEvent
	fun commonSetup(event: FMLCommonSetupEvent) {
		event.enqueueWork(TeamBindings::registerProviders)
	}

	@JvmStatic
	@SubscribeEvent
	fun serverStarted(event: ServerStartedEvent) {
		val teams = TeamDirectory.get(event.server)
		teams.bindings.start(event.server)
		teams.finishArchiveJobs()
		teams.recoverRequests()
	}

	@JvmStatic
	@SubscribeEvent
	fun tick(event: ServerTickEvent.Post) {
		val teams = TeamDirectory.get(event.server)
		teams.bindings.tick(event.server)
		if (event.server.tickCount % 1200 == 0) teams.recoverRequests()
	}
}
