package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.capability.IEnergyContainer
import com.modularmc.gtpm.api.capability.ILaserContainer
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.api.team.TeamErrorCode.*
import com.modularmc.gtpm.api.transfer.BulkResourceHandler
import com.modularmc.gtpm.config.GTPMConfigHolder
import com.modularmc.gtpm.utils.GTTransferUtils

import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.resource.Resource
import net.neoforged.neoforge.transfer.transaction.TransactionContext

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap

import java.util.UUID

internal fun TeamDirectory.configurePorts(actor: UUID, team: TeamRecord, selected: List<AssetSummary>, args: List<String>): TeamResult<*> {
	if (args.size != 5 || (args[1] !in listOf("any", "unsided") && Direction.byName(args[1]) == null) ||
		args[2] !in listOf("item", "fluid", "energy", "laser") || args[3] !in listOf("in", "out") ||
		args[4] !in listOf("inherit", "allow", "deny")
	) {
		return failure(INVALID_ARGUMENT)
	}
	for (asset in selected) {
		val rules = data.portRules.getOrPut(asset.key) { Object2ObjectOpenHashMap() }
		val key = "${args[1]}|${args[2]}|${args[3]}"
		if (args[4] == "inherit") rules.remove(key) else rules[key] = args[4] == "allow"
	}
	return changed(actor, team, "machine/port", args.joinToString(" "))
}

/** Wrappers retain the instance and owner they were issued for. Recheck both simulation and execution. */
class MachinePort(private val machine: MetaMachine, side: Direction?, medium: String) {
	private val instance = machine.assetInstanceId
	private val owner = machine.ownerRef
	private val key = "$machines|$instance"
	private val port = side?.serializedName ?: "unsided"
	private val incoming = GTPM.id("port/$port/$medium/in")
	private val outgoing = GTPM.id("port/$port/$medium/out")
	private val input = "$port|$medium|in"
	private val output = "$port|$medium|out"
	private val anyInput = "any|$medium|in"
	private val anyOutput = "any|$medium|out"

	private fun permits(insert: Boolean): Boolean {
		if (machine.isRemoved || machine.assetInstanceId != instance || owner != machine.ownerRef) return false
		val level = machine.level as? ServerLevel ?: return true
		// An anonymous pipe has no player privileges, even when the machine itself has no player owner.
		if (owner == null) return GTPMConfigHolder.INSTANCE.machines.allowUnidentifiedAutomation
		val directory = TeamDirectory.get(level.server)
		val data = directory.data
		val asset = data.assets[key] ?: return false
		if (asset.owner != owner || data.locations[key] != machine.location()) return false
		val isPublic = asset.status == "PUBLIC"
		if (!isPublic && asset.status != "ACTIVE") return false
		var teamRule = Rule.INHERIT
		if (owner is OwnerRef.Team) {
			if (owner.teamId in directory.isolated) return false
			if (!isPublic && data.teams[owner.teamId]?.status != TeamStatus.ACTIVE) return false
			if (!isPublic) {
				teamRule = directory.rule(owner.teamId, if (insert) incoming else outgoing)
				if (teamRule == Rule.DENY || teamRule == Rule.REVIEW) return false
			}
		}
		val rules = data.portRules[key]
		val explicit = rules?.get(if (insert) input else output) ?: rules?.get(if (insert) anyInput else anyOutput)
		if (explicit != null) return explicit
		if (teamRule == Rule.ALLOW) return true
		return GTPMConfigHolder.INSTANCE.machines.allowUnidentifiedAutomation
	}

	companion object {
		@JvmStatic
		fun permits(machine: MetaMachine, side: Direction?, medium: String, insert: Boolean): Boolean = MachinePort(machine, side, medium).permits(insert)
	}

	fun items(source: ResourceHandler<ItemResource>?) = source?.let { restrict(it, ItemResource.EMPTY) }

	fun fluids(source: ResourceHandler<FluidResource>?) = source?.let { restrict(it, FluidResource.EMPTY) }

	private fun <T : Resource> restrict(source: ResourceHandler<T>, empty: T): ResourceHandler<T> = object : BulkResourceHandler<T> {
		override fun size() = source.size()
		override fun getResource(index: Int) = if (permits(false) || permits(true)) source.getResource(index) else empty
		override fun getAmountAsLong(index: Int) = if (permits(false) || permits(true)) source.getAmountAsLong(index) else 0L
		override fun getCapacityAsLong(index: Int, resource: T) = source.getCapacityAsLong(index, resource)
		override fun isValid(index: Int, resource: T) = permits(true) && source.isValid(index, resource)
		override fun insert(index: Int, resource: T, amount: Long, transaction: TransactionContext) =
			if (permits(true)) GTTransferUtils.insert(source, index, resource, amount, transaction) else 0L
		override fun insert(resource: T, amount: Long, transaction: TransactionContext) =
			if (permits(true)) GTTransferUtils.insert(source, resource, amount, transaction) else 0L
		override fun extract(index: Int, resource: T, amount: Long, transaction: TransactionContext) =
			if (permits(false)) GTTransferUtils.extract(source, index, resource, amount, transaction) else 0L
		override fun extract(resource: T, amount: Int, transaction: TransactionContext) =
			if (permits(false)) source.extract(resource, amount, transaction) else 0
	}

	fun forge(source: EnergyHandler) = object : EnergyHandler by source {
		override fun insert(amount: Int, transaction: TransactionContext) = if (permits(true)) source.insert(amount, transaction) else 0
		override fun extract(amount: Int, transaction: TransactionContext) = if (permits(false)) source.extract(amount, transaction) else 0
	}

	fun energy(source: IEnergyContainer): IEnergyContainer = object : IEnergyContainer by source {
		override fun inputsEnergy(side: Direction?) = permits(true) && source.inputsEnergy(side)
		override fun outputsEnergy(side: Direction?) = permits(false) && source.outputsEnergy(side)
		override fun acceptEnergyFromNetwork(side: Direction?, voltage: Long, amperage: Long) = if (permits(true)) source.acceptEnergyFromNetwork(side, voltage, amperage) else 0L
		override fun changeEnergy(differenceAmount: Long) = if (permits(differenceAmount > 0)) source.changeEnergy(differenceAmount) else 0L
		override fun addEnergy(energyToAdd: Long) = changeEnergy(energyToAdd)
		override fun removeEnergy(energyToRemove: Long) = -changeEnergy(-energyToRemove)
	}

	fun laser(source: ILaserContainer): ILaserContainer = object : ILaserContainer, IEnergyContainer by energy(source) {}
}
