package com.modularmc.gtpm.common.cover

import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.capability.GTCapabilityHelper
import com.modularmc.gtpm.api.capability.ICoverable
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.cover.CoverBehavior
import com.modularmc.gtpm.api.cover.CoverDefinition
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.TickableSubscription
import com.modularmc.gtpm.api.machine.TieredEnergyMachine
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.common.team.MachinePort

import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

class CreativeEnergyCover(definition: CoverDefinition, coverHolder: ICoverable, attachedSide: Direction) : CoverBehavior(definition, coverHolder, attachedSide) {
	private var subscription: TickableSubscription? = null

	@SaveField
	private var tier: Int = GTValues.LV

	@SaveField
	private var amperage: Int = 1

	@SaveField
	private var energyPerTick: Long = GTValues.VEX[tier] * amperage

	@SaveField
	private var machineMaxEnergy: Long = 0L

	override fun canAttach(): Boolean {
		if (!super.canAttach()) return false
		val machine = getMachine()
		if (machine is TieredEnergyMachine && machine.energyContainer.handlerIO == IO.IN) {
			return machine.coverContainer.covers.none { it is CreativeEnergyCover }
		}
		return false
	}

	override fun onLoad() {
		super.onLoad()
		updateCoverSub()
	}

	override fun onRemoved() {
		super.onRemoved()
		subscription?.unsubscribe()
		subscription = null
	}

	override fun onAttached(itemStack: ItemStack, player: ServerPlayer?) {
		super.onAttached(itemStack, player)
		val machine = getMachine()
		if (machine is TieredEnergyMachine) {
			tier = machine.tier
			energyPerTick = GTValues.VEX[tier] * amperage
			machineMaxEnergy = maxOf(machine.energyContainer.energyCapacity, GTValues.VEX[tier] shl 6)
		}
		updateCoverSub()
	}

	private fun updateCoverSub() {
		subscription = coverHolder.subscribeServerTick(subscription, ::updateEnergy)
	}

	private fun updateEnergy() {
		val machine = getMachine()
		if (machine != null && !MachinePort.permits(machine, attachedSide, "energy", true)) return
		val energyContainer = GTCapabilityHelper.getEnergyContainer(
			coverHolder.level,
			coverHolder.blockPos,
			attachedSide,
		) ?: (machine as? TieredEnergyMachine)?.energyContainer ?: return

		val maxEnergy = maxOf(machineMaxEnergy, energyContainer.energyCapacity)
		val changeStored = minOf(maxEnergy - energyContainer.energyStored, energyPerTick)
		if (changeStored > 0L) {
			energyContainer.addEnergy(changeStored)
		}
	}

	private fun getMachine(): MetaMachine? = MetaMachine.getMachine(coverHolder.level, coverHolder.blockPos)
}
