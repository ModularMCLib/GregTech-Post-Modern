package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.managed.ISyncAnnotated
import com.modularmc.gtpm.api.team.JoinPolicy
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.api.team.TeamId
import com.modularmc.gtpm.api.team.TeamVisibility
import com.modularmc.gtpm.common.team.Execution

import net.minecraft.network.chat.Component

import it.unimi.dsi.fastutil.objects.ObjectArrayList

internal enum class RowType { RECORD, LINK, TEAM, OFFER, MEMBER, INVITATION, MACHINE, REQUEST }

/**
 * FieldCodecs encodes only the presentation fields. The routing references and the
 * revision of a transfer offer stay on the server, including when a row is filtered.
 */
internal data class Row(
	@SaveField var key: String = "",
	@SaveField var label: Component = Component.empty(),
	val team: TeamId? = null,
	val offer: TeamId? = null,
	val revision: Long = 0,
	@SaveField var type: RowType = RowType.RECORD,
	@SaveField var code: String = "",
	@SaveField var subtitle: Component = Component.empty(),
	@SaveField var state: Component = Component.empty(),
	@SaveField var icon: String = "",
	@SaveField var category: String = "",
	@SaveField var online: Boolean = false,
	@SaveField var review: Review? = null,
	@SaveField var showPermissions: Boolean = false,
	@SaveField val details: ObjectArrayList<Component> = ObjectArrayList(),
	@SaveField val actions: ObjectArrayList<String> = ObjectArrayList(),
	@SaveField val permissions: ObjectArrayList<MachineAction> = ObjectArrayList(),
) : ISyncAnnotated {
	fun included(filter: String) = when (filter) {
		"" -> true
		"online" -> type == RowType.MEMBER && online
		"invites" -> type == RowType.INVITATION
		"loaded" -> type == RowType.MACHINE && online
		"unloaded" -> type == RowType.MACHINE && !online
		"offers" -> type == RowType.OFFER
		else -> category == filter
	}

	/** Keep components translatable until the client searches them in the player's language. */
	fun searchEntry(): Option {
		val context = Component.empty().append(subtitle).append(" ").append(state)
		for (line in details) context.append(" ").append(line)
		return Option(key, label, code = code, context = context)
	}
}

internal data class Review(
	@SaveField var requester: String = "",
	@SaveField var submitted: Long = 0,
	@SaveField var votes: Int = 0,
	@SaveField var required: Int = 1,
	@SaveField var execution: Execution = Execution.WAITING,
	@SaveField var subject: Component = Component.empty(),
	@SaveField var impact: Component = Component.empty(),
	@SaveField var device: String = "",
	@SaveField var location: Component? = null,
) : ISyncAnnotated

internal data class Page(val rows: List<Row>, val actions: List<String>)

/** Only the team leader receives editable defaults, including the existing profile description. */
internal data class EditorDefaults(
	@SaveField var shortName: String = "",
	@SaveField var description: String = "",
	@SaveField var admission: JoinPolicy = JoinPolicy.APPROVAL,
	@SaveField var visibility: TeamVisibility = TeamVisibility.PRIVATE,
	@SaveField var partTimeUse: Boolean = false,
	@SaveField var partTimeBreak: Boolean = false,
	@SaveField var quorum: Int = 1,
) : ISyncAnnotated

internal data class Option(@SaveField var key: String = "", @SaveField var label: Component = Component.empty(), @SaveField var enabled: Boolean = true, @SaveField var code: String = "", @SaveField var context: Component = Component.empty()) : ISyncAnnotated

internal data class Suggestions(@SaveField var request: Long = 0, @SaveField var source: String = "", @SaveField var offset: Int = 0, @SaveField var total: Int = 0, @SaveField val values: ObjectArrayList<Option> = ObjectArrayList()) : ISyncAnnotated {
	companion object {
		const val SIZE = 6
		const val BATCH = 64
	}
}
