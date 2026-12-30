package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.*

import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

import java.util.UUID

internal fun TeamDirectory.assetPage(actor: UUID, team: TeamRecord, archive: Boolean): Page? {
	val all = canViewAsset(actor, team)
	val leader = team.leader.orElse(null) == actor
	val archived = team.status == TeamStatus.ARCHIVED
	val rows: List<Row> = buildList {
		for (asset in visibleAssets(actor, team)) {
			(val instanceId, val displayName, val status) = asset
			val key = asset.key
			val row = Row(
				instanceId,
				Component.translatable(displayName),
				type = RowType.MACHINE,
				code = data.number("EQ", key),
				subtitle = Component.literal(data.categories[key].orEmpty()),
				state = valueLabel(status),
				icon = displayName,
				category = status,
				online = key in loaded,
			)
			if (leader && !archived) {
				if (!archive) {
					row.actions.addAll(listOf("classify", "port"))
				} else if (status != "PUBLIC") {
					row.actions.add("plan")
				}
			}
			if ((leader || archived) && key !in data.offers && status != "PUBLIC") row.actions.add("offer")
			if ((leader || archived) && (status == "FROZEN" || status == "HELD")) row.actions.add("dispose")
			add(row)
		}
		sortBy { it.code }
		if (archive && !archived && leader && isNotEmpty()) {
			val summary = Row(team.id.value.toString(), actionLabel("plan"), subtitle = RecordLabel.MACHINES(size))
			val counts = groupingBy { (val key, val category) ->
				if (category == "PUBLIC") "PUBLIC" else data.assetPlans["$machines|$key"] ?: "FREEZE"
			}.eachCount()
			for ([plan, count] in counts) summary.details.add(RecordLabel.ARCHIVE_COUNT(valueLabel(plan), count))
			add(0, summary)
		}
		for ([key, provider] in TeamExtensions.assets) {
			if (!permitted(actor, team, provider.permission)) continue
			try {
				for ((val source = provider, val instanceId, val owner, val displayName, val status) in provider.list(team.id, actor)) {
					if (owner == OwnerRef.Team(team.id) && source == key) {
						add(Row(instanceId, Component.literal(displayName), subtitle = Component.literal(key.toString()), state = Component.literal(status)))
					}
				}
			} catch (error: RuntimeException) {
				GTPM.LOGGER.error("Asset provider {} failed for team {}", key, team.id, error)
			}
		}
		if (!all && isEmpty()) return null
		if (archived && archive && all) {
			for ([job, owner] in data.archiveJobs) {
				if (owner == team.id) add(Row(job.toString(), Component.literal(data.jobProviders.getValue(job).toString()), subtitle = valueLabel(data.jobPolicies.getValue(job)), state = Component.literal(data.jobResults[job].orEmpty())))
			}
		}
	}
	val actions = when {
		!archive || !leader -> emptyList()
		archived -> listOf("recover")
		else -> listOf("archive")
	}
	return Page(rows, actions)
}

internal fun TeamSavedData.machineLocation(key: String): Component? {
	val location = locations[key] ?: return null
	val pos = location.substringAfterLast('|').toLongOrNull()?.let(BlockPos::of) ?: return null
	val dimension = when (val id = location.substringBeforeLast('|')) {
		"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end" -> Component.translatable("block.gtpm.${id.substringAfter(':')}_marker")
		else -> Component.literal(id)
	}
	return RecordLabel.LOCATION(TeamText.ITEM(pos.toShortString(), dimension))
}

internal fun TeamDirectory.machineDetails(actor: UUID, team: TeamRecord?, server: MinecraftServer, row: Row) {
	val key = "$machines|${row.key}"
	data.machineLocation(key)?.let(row.details::add)
	val internalViewer = team != null && (
		roster.active(actor, team.id) != null ||
			(team.status == TeamStatus.ARCHIVED && (team.leader.orElse(null) == actor || canViewAsset(actor, team, row.key)))
		)
	if (!internalViewer) return
	data.assetPlans[key]?.let { row.details.add(RecordLabel.PLAN(valueLabel(it))) }
	data.offers[key]?.let { recipient ->
		val display = when (recipient) {
			is OwnerRef.Player -> server.playerName(recipient.playerId)

			is OwnerRef.Team -> {
				val target = data.teams[recipient.teamId]
				if (target != null && visible(actor, target)) target.name else FormLabel.TEAM().string
			}

			is OwnerRef.System -> recipient.key.toString()
		}
		row.details.add(RecordLabel.RECIPIENT(display))
	}
	data.portRules[key]?.let { rules ->
		row.details.add(RecordLabel.PORT_COUNT(rules.size))
		for ([port, allow] in rules) {
			val parts = port.split('|')
			if (parts.size != 3) {
				row.details.add(TeamText.ITEM(port, TeamMessage.error(TeamErrorCode.INVALID_ARGUMENT)))
				continue
			}
			val [side, medium, flow] = parts
			val face = when (side) {
				"any" -> FormLabel.ANY()
				"unsided" -> FormLabel.UNSIDED()
				else -> Component.translatable("gtpm.multiblock.preview.direction.$side")
			}
			val resource = when (medium) {
				"item" -> FormLabel.ITEM()
				"fluid" -> FormLabel.FLUID()
				"energy" -> FormLabel.ENERGY()
				"laser" -> FormLabel.LASER()
				else -> Component.literal(medium)
			}
			row.details.add(RecordLabel.PORT(face, resource, if (flow == "in") FormLabel.IN() else FormLabel.OUT(), if (allow) TeamText.ALLOW() else TeamText.DENY()))
		}
	}
}
