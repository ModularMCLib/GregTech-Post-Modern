package com.modularmc.gtpm.common.team.machine

import com.modularmc.gtpm.api.sync_system.ClassSyncData
import com.modularmc.gtpm.api.sync_system.FieldSyncHandler
import com.modularmc.gtpm.api.sync_system.PackedFields
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine
import com.modularmc.gtpm.common.network.MachineObservers
import com.modularmc.gtpm.common.network.MachineSyncBatch

import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.util.Optional
import java.util.UUID

/** Server-side view of one monitor. A group keeps its slot and index even when its data source disappears. */
class MonitorViews(private val monitor: CentralMonitorMachine) {
	private val hidden = Object2ObjectOpenHashMap<UUID, Set<UUID>>()

	private fun restricted(player: ServerPlayer): Set<UUID> {
		if (monitor.monitorGroups.isEmpty()) return emptySet()
		val denied = ObjectOpenHashSet<UUID>()
		for (group in monitor.monitorGroups) if (!canViewGroup(player, monitor, group)) denied.add(group.identity)
		return denied
	}

	/** Target chunk loading and expiring grants can change visibility without changing any machine field. */
	fun refresh() {
		if (monitor.offsetTimer % 20L != 0L) return
		val level = monitor.level as? ServerLevel ?: return
		val viewers = MachineObservers.viewers(level, monitor)
		if (viewers.isEmpty()) {
			hidden.clear()
			return
		}
		val present = ObjectOpenHashSet<UUID>()
		for (player in viewers) {
			present.add(player.uuid)
			val current = if (allowed(player, monitor, MachineAction.VIEW)) restricted(player) else null
			if (hidden[player.uuid] != current) {
				MachineSyncBatch.enqueue(player, monitor, monitor.getSyncDataHolder().getClientData(level.registryAccess()), true)
			}
		}
		hidden.keys.retainAll(present)
	}

	/** Replace only the groups field on this viewer's copy. Never modify the shared tracking packet. */
	fun forPlayer(player: ServerPlayer, data: SyncFieldData): SyncFieldData {
		val visible = allowed(player, monitor, MachineAction.VIEW)
		val denied = if (visible) restricted(player) else emptySet()
		val previous = if (visible) hidden.put(player.uuid, denied) else hidden.remove(player.uuid)
		val key = groups.componentKey
		if (visible && denied.isEmpty() && previous.isNullOrEmpty()) return data
		if (visible && previous == denied && key !in data) return data
		if (!visible && previous == null && key !in data) return data
		val rows = monitor.monitorGroups
		val filtered = if (visible) rows.mapTo(ObjectArrayList(rows.size)) { if (it.identity in denied) it.withoutTarget() else it } else emptyList()
		val fields = data.network?.let(::PackedFields) ?: PackedFields(1)
		fields[key] = Optional.of(FieldSyncHandler.encodeNetwork(player.registryAccess(), monitor, groups, filtered, full = true, readOnly = true))
		return SyncFieldData.packed(fields, data.patches?.minus(key))
	}

	private companion object {
		val groups = ClassSyncData.getClassData(CentralMonitorMachine::class.java).getClientSyncFields().single { it.fieldName == "monitorGroups" }
	}
}
