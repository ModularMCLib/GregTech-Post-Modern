@file:JvmName("MachineInteractions")

package com.modularmc.gtpm.common.team.machine

import com.modularmc.gtpm.api.block.MetaMachineBlock
import com.modularmc.gtpm.api.blockentity.ConfigCopyHelper
import com.modularmc.gtpm.api.capability.GTCapabilityHelper
import com.modularmc.gtpm.api.gui.factory.CoverUIHolder
import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.item.tool.GTToolType
import com.modularmc.gtpm.api.machine.MachineCoverContainer
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.sync_system.rpc.ManagedRPC
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.common.cover.WirelessTransmitterCover
import com.modularmc.gtpm.common.cover.ender.AbstractEnderLinkCover
import com.modularmc.gtpm.common.cover.ender.AbstractEnderLinkCover.Permissions
import com.modularmc.gtpm.common.data.GTCovers
import com.modularmc.gtpm.common.data.GTDataComponents
import com.modularmc.gtpm.common.data.datacomponents.CoverConfigCopyData
import com.modularmc.gtpm.common.machine.electric.ConverterMachine
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup
import com.modularmc.gtpm.common.machine.multiblock.part.DiodePartMachine
import com.modularmc.gtpm.common.machine.owner.MachineOwner
import com.modularmc.gtpm.common.machine.storage.CreativeTankMachine
import com.modularmc.gtpm.common.machine.storage.QuantumChestMachine
import com.modularmc.gtpm.common.team.MachineAssets
import com.modularmc.gtpm.common.team.TeamDirectory
import com.modularmc.gtpm.utils.ExtendedUseOnContext

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.items.IItemHandler

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu

/** Recheck the current server instance. A missing owner is never a public machine, including for old saves. */
fun allowed(player: Player, machine: MetaMachine, action: MachineAction): Boolean {
	if (player.level().isClientSide) return true
	return !player.isSpectator && machine.ownerRef != null && !machine.isRemoved &&
		MachineOwner.canPerform(player, machine, action)
}

fun allowedAt(player: Player, level: Level, pos: BlockPos, action: MachineAction): Boolean {
	if (!level.isLoaded(pos)) return false
	val machine = level.getBlockEntity(pos) as? MetaMachine ?: return level.getBlockState(pos).block !is MetaMachineBlock
	return allowed(player, machine, action)
}

fun canUseItem(context: UseOnContext, action: MachineAction): Boolean {
	val player = context.player ?: return false
	return allowedAt(player, context.level, context.clickedPos, action)
}

/** Private channels span the whole owner partition. One device grant cannot authorize that partition. */
private fun canUsePartition(player: ServerPlayer, machine: MetaMachine, action: MachineAction): Boolean {
	val owner = machine.ownerRef ?: return false
	return MachineAssets.canStart(machine, privateChannel = true) && TeamDirectory.get(player.server).canPerformMachineAction(player.uuid, owner, action)
}

@JvmOverloads
fun canUseLink(player: Player, link: AbstractEnderLinkCover<*>, action: MachineAction, requested: Permissions = link.permission): Boolean {
	if (player !is ServerPlayer) return player.level().isClientSide
	val privateChannel = link.permission == Permissions.PRIVATE || requested == Permissions.PRIVATE
	val machine = (link.coverHolder as? MachineCoverContainer)?.machine ?: return !privateChannel
	return allowed(player, machine, action) && (!privateChannel || canUsePartition(player, machine, action))
}

fun canCopyLinks(player: ServerPlayer, machine: MetaMachine, config: SyncFieldData?): Boolean {
	val action = if (config == null) MachineAction.VIEW else MachineAction.CONFIGURE
	if (machine.coverContainer.covers.any { it is AbstractEnderLinkCover<*> && !canUseLink(player, it, action) }) return false
	val data = config?.read(CoverConfigCopyData.KEY, CoverConfigCopyData.CODEC, player.registryAccess()) ?: return true
	return data.covers().values.none { (val id, val config) ->
		(id == GTCovers.ENDER_ITEM_LINK.id || id == GTCovers.ENDER_FLUID_LINK.id || id == GTCovers.ENDER_REDSTONE_LINK.id) &&
			ConfigCopyHelper.getInt(config, "permission") == Permissions.PRIVATE.ordinal && !canUsePartition(player, machine, action)
	}
}

fun canUseDataStick(context: UseOnContext, receiver: Any): Boolean {
	val copy = context.isSecondaryUseActive || receiver is WirelessTransmitterCover
	if (!canUseItem(context, if (copy) MachineAction.VIEW else MachineAction.CONFIGURE)) return false
	if (copy || context.level.isClientSide) return true
	val pos = context.itemInHand.get(GTDataComponents.DATA_COPY_POS) ?: return true
	if (!context.level.isLoaded(pos)) return false
	val remote = context.level.getBlockEntity(pos) as? MetaMachine ?: return false
	return allowed(context.player ?: return false, remote, MachineAction.CONFIGURE)
}

/** Ordinary held items may fall through to a read-only UI without invoking a resource-changing callback. */
fun canUseMachine(player: Player, machine: MetaMachine, context: ExtendedUseOnContext): Boolean {
	val tools = context.toolType
	if (context.clickedFace == machine.frontFacing) {
		if (machine is QuantumChestMachine && !context.itemInHand.isEmpty) return allowed(player, machine, MachineAction.INSERT)
		if (machine is CreativeTankMachine) return allowed(player, machine, MachineAction.CONFIGURE) && allowed(player, machine, MachineAction.EXTRACT)
	}
	if (tools.isNotEmpty()) {
		val action = if (machine !is ConverterMachine && machine !is DiodePartMachine && tools.size == 1 && GTToolType.SOFT_MALLET in tools) MachineAction.RUN else MachineAction.CONFIGURE
		return allowed(player, machine, action) && (GTToolType.CROWBAR !in tools || allowed(player, machine, MachineAction.EXTRACT))
	}
	if (context.itemInHand.isEmpty) return allowed(player, machine, MachineAction.VIEW)
	if (context.isSecondaryUseActive && !allowed(player, machine, MachineAction.CONFIGURE)) return false
	return canExchange(player, machine)
}

private fun canExchange(player: Player, machine: MetaMachine) = allowed(player, machine, MachineAction.INSERT) && allowed(player, machine, MachineAction.EXTRACT)

fun canBuild(player: Player, machine: MetaMachine, mode: StructureOperation): Boolean = when (mode) {
	StructureOperation.BUILD -> MachineOwner.canPlace(player) && allowed(player, machine, MachineAction.PLACE)
	StructureOperation.DEMOLISH -> allowed(player, machine, MachineAction.BREAK)
}

fun canClear(player: Player, level: Level, pos: BlockPos): Boolean {
	if (!level.isLoaded(pos)) return false
	val machine = level.getBlockEntity(pos) as? MetaMachine ?: return level.getBlockState(pos).block !is MetaMachineBlock
	return canBreak(player, machine)
}

fun canBreak(player: Player, machine: MetaMachine): Boolean {
	if (!allowed(player, machine, MachineAction.BREAK)) return false
	if (allowed(player, machine, MachineAction.EXTRACT)) return true
	return machine.allTraits.none { trait ->
		(trait is IItemHandler && (0 until trait.slots).any { !trait.getStackInSlot(it).isEmpty }) ||
			(trait is IFluidHandler && (0 until trait.tanks).any { !trait.getFluidInTank(it).isEmpty })
	}
}

/** Resolve the opening from the server menu. The client cannot choose the interaction anchor. */
fun canUseMenu(player: ServerPlayer, action: MachineAction): Boolean {
	val menu = player.containerMenu as? ModularUIContainerMenu ?: return true
	return when (val holder = menu.uiHolder) {
		is MachineUIHolder -> {
			val machine = holder.machine ?: return false
			inReach(player, holder.pos) && player.level().getBlockEntity(holder.pos) === machine &&
				allowed(player, machine, action)
		}

		is CoverUIHolder -> canUseCover(player, holder, action)

		else -> true
	}
}

fun canExchangeSlots(player: Player): Boolean = player !is ServerPlayer ||
	(canUseMenu(player, MachineAction.INSERT) && canUseMenu(player, MachineAction.EXTRACT))

private fun inReach(player: ServerPlayer, pos: BlockPos): Boolean = !player.isSpectator && player.level().isLoaded(pos) && player.canInteractWithBlock(pos, 0.0)

private fun canUseCover(player: ServerPlayer, holder: CoverUIHolder, action: MachineAction): Boolean = inReach(player, holder.interactionAnchor) && holder.isStillValid(player) &&
	allowedAt(player, player.level(), holder.interactionAnchor, MachineAction.VIEW) &&
	allowedAt(player, player.level(), holder.pos, action)

internal fun canChangeCoverFields(player: ServerPlayer): Boolean {
	val cover = (player.containerMenu as? GTMachineUIContainerMenu)?.directionalCover ?: return false
	return canUseMenu(player, MachineAction.VIEW) && canUseCover(player, cover, MachineAction.CONFIGURE)
}

internal fun canWriteFields(player: ServerPlayer, machine: MetaMachine): Boolean {
	val menu = player.containerMenu as? ModularUIContainerMenu ?: return false
	return (menu.uiHolder as? MachineUIHolder)?.machine === machine && menu.stillValid(player) &&
		player.level().mayInteract(player, machine.blockPos) && canUseMenu(player, MachineAction.VIEW) &&
		allowed(player, machine, MachineAction.CONFIGURE)
}

fun canInvokeMenu(player: ServerPlayer, name: String): Boolean {
	if (!canUseMenu(player, MachineAction.VIEW)) return false
	val menu = player.containerMenu as? ModularUIContainerMenu ?: return true
	val machine = when (val holder = menu.uiHolder) {
		is MachineUIHolder -> holder.machine ?: return false
		is CoverUIHolder -> player.level().getBlockEntity(holder.pos) as? MetaMachine ?: return true
		else -> return true
	}
	return player.level().mayInteract(player, machine.blockPos) && canInvoke(player, machine, name)
}

internal fun canSendToBlock(player: ServerPlayer, pos: BlockPos, call: ManagedRPC): Boolean {
	val menu = player.containerMenu as? ModularUIContainerMenu ?: return false
	if (!menu.stillValid(player) || !canUseMenu(player, MachineAction.VIEW)) return false
	val cover = (menu.uiHolder as? CoverUIHolder) ?: (menu as? GTMachineUIContainerMenu)?.directionalCover
	val anchor = if (cover != null && cover.pos == pos) cover.interactionAnchor else (menu.uiHolder as? MachineUIHolder)?.pos
	if (anchor == null || !inReach(player, anchor)) return false
	if (anchor != pos && cover?.pos != pos) {
		if (!player.level().isLoaded(pos)) return false
		val part = player.level().getBlockEntity(pos) as? MetaMachine ?: return false
		val shell = menu.modularUI.ui.rootElement as? FancyMachineUIWidget ?: return false
		if (!shell.hasCoverPage(part.coverContainer) || !allowed(player, part, MachineAction.VIEW)) return false
	}
	val level = player.level()
	if (!level.mayInteract(player, pos)) return false
	val machine = level.getBlockEntity(pos) as? MetaMachine ?: return level.getBlockState(pos).block !is MetaMachineBlock
	return canInvoke(player, machine, call.name)
}

private fun canInvoke(player: ServerPlayer, machine: MetaMachine, name: String): Boolean = when (name) {
	"openDirectionalCover", "requestChannels" -> allowed(player, machine, MachineAction.VIEW)

	"setWorkingEnabled", "setPatternPaused", "requestStructureCheck" -> allowed(player, machine, MachineAction.RUN)

	"clickQuantumChestImportSlot" -> allowed(player, machine, MachineAction.INSERT)

	"exportQuantumChestItem", "pickupMEItemConfigStock", "refundMEPatternBufferContents" -> allowed(player, machine, MachineAction.EXTRACT)

	"clickFluidHatchSlot", "clickFluidSlot", "clickSteamHatchFluidSlot", "clickPumpHatchFluidSlot",
	"clickMultiblockTankFluidSlot", "clickSteamBoilerFluidSlot", "clickBufferFluidSlot", "clickPumpFluidSlot",
	"clickQuantumTankFluidSlot", "clickMEPatternBufferShareTank", "clickSupplyCatalyst", "clickPatternItem",
	"clickPatternFluid",
	-> canExchange(player, machine)

	"removeDirectionalCover", "placeDirectionalCover" -> allowed(player, machine, MachineAction.CONFIGURE) && allowed(player, machine, MachineAction.EXTRACT)

	else -> allowed(player, machine, MachineAction.CONFIGURE)
}

fun canViewGroup(player: Player, monitor: CentralMonitorMachine, group: MonitorGroup): Boolean = group.hiddenTarget == null &&
	(player.level().isClientSide || canViewTarget(player, monitor, group.targetRaw, group.dataSlot))

fun canEditModule(sender: RPCSender, monitor: CentralMonitorMachine, group: MonitorGroup?): Boolean {
	val player = sender.asPlayer() ?: return false
	return group != null && allowed(player, monitor, MachineAction.CONFIGURE) && canViewGroup(player, monitor, group)
}

private fun canViewTarget(player: Player, monitor: CentralMonitorMachine, pos: BlockPos?, slot: Int): Boolean {
	if (pos == null) return true
	val level = monitor.level ?: return false
	if (!allowedAt(player, level, pos, MachineAction.VIEW)) return false
	val component = GTCapabilityHelper.getMonitorComponent(level, pos, null) ?: return false
	val items = component.dataItems ?: return slot == 0
	if (slot !in 0 until items.slots) return false
	val link = items.getStackInSlot(slot).get(GTDataComponents.MONITOR_TARGET) ?: return true
	val remote = level.server?.getLevel(link.dimension()) ?: return false
	return allowedAt(player, remote, link.pos(), MachineAction.VIEW) && !remote.isEmptyBlock(link.pos())
}

fun canSelectTarget(sender: RPCSender, monitor: CentralMonitorMachine, pos: BlockPos?, slot: Int): Boolean {
	val player = sender.asPlayer() ?: return false
	return canViewTarget(player, monitor, pos, slot)
}

fun canEditGroup(sender: RPCSender, monitor: CentralMonitorMachine, positions: List<BlockPos>, removing: MonitorGroup?): Boolean {
	val player = sender.asPlayer() ?: return false
	val level = monitor.level ?: return false
	if (positions.isEmpty() || positions.size > monitor.centralMonitorMembershipCapacity) return false
	if (removing != null && positions.containsAll(removing.monitorPositions) &&
		(!removing.itemStackHandler.getStackInSlot(0).isEmpty || removing.placeholderSlotsHandler.hasContents()) &&
		!allowed(player, monitor, MachineAction.EXTRACT)
	) {
		return false
	}
	return positions.all { allowedAt(player, level, it, MachineAction.CONFIGURE) }
}

private fun IItemHandler.hasContents() = (0 until slots).any { !getStackInSlot(it).isEmpty }
