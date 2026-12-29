package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.gui.element.Ink
import com.modularmc.gtpm.api.gui.element.button
import com.modularmc.gtpm.api.gui.element.field
import com.modularmc.gtpm.api.gui.element.label
import com.modularmc.gtpm.api.team.JoinPolicy
import com.modularmc.gtpm.api.team.MembershipKind
import com.modularmc.gtpm.api.team.ResearchSharing
import com.modularmc.gtpm.api.team.TeamExtensions
import com.modularmc.gtpm.api.team.TeamVisibility
import com.modularmc.gtpm.common.team.ArchiveBinding
import com.modularmc.gtpm.common.team.Rule
import com.modularmc.gtpm.common.team.TeamText
import com.modularmc.gtpm.common.team.actionLabel
import com.modularmc.gtpm.common.team.terminal.*
import com.modularmc.gtpm.common.team.terminal.FormLabel.*
import com.modularmc.gtpm.common.team.uuidOrNull
import com.modularmc.gtpm.common.team.valueLabel

import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

import java.time.Duration

private class Input(val label: FormLabel, var value: String = "", val source: Lookup? = null, val options: List<Option> = emptyList(), val optional: Boolean = false, val hint: Component = if (optional) OPTIONAL() else label()) {
	var picked: Option? = null
	val display get() = picked?.label ?: options.firstOrNull { it.key == value }?.label ?: Component.literal(value)
	val manual get() = label == UNTIL || (options.isEmpty() && (source == null || label in listOf(PLAYER, PERMISSION, PERMISSIONS, SCOPE, TARGET, TEAM)))
	val canPick get() = source != null || options.isNotEmpty()

	fun select(option: Option) {
		when (label) {
			PERMISSIONS -> value = (value.split(',') + option.key).filter(String::isNotBlank).distinct().joinToString(",")

			UNTIL -> {
				val hours = option.key.toLong()
				value = if (hours == 0L) "0" else (System.currentTimeMillis() + Duration.ofHours(hours).toMillis()).toString()
				picked = option
			}

			else -> {
				value = option.key
				picked = option
			}
		}
	}

	fun valid(): Boolean {
		value = value.trim()
		if (value.isEmpty()) return optional
		if (value.any(Char::isISOControl) || value.length > 1024) return false
		return when (label) {
			NAME -> value.length <= 32 && '|' !in value
			TAG -> value.length <= 12 && '|' !in value
			DESCRIPTION -> value.length <= 512
			ARGUMENTS -> true
			PLAYER, TEAM -> value.uuidOrNull() != null
			TARGET -> value.substringBefore(':') in listOf("team", "player") && value.substringAfter(':').uuidOrNull() != null
			PERMISSIONS -> value.split(',').all { ResourceLocation.tryParse(it) != null }
			PERMISSION, ALLIANCE -> ResourceLocation.tryParse(value) != null
			ROLE -> ResourceLocation.isValidPath(value)
			QUORUM -> value.toIntOrNull() in 1..16
			UNTIL -> value.toLongOrNull()?.let { it == 0L || it > System.currentTimeMillis() } == true
			CATEGORY -> value.length <= 32 && !value.any(Char::isWhitespace)
			else -> !value.any(Char::isWhitespace)
		}
	}
}

private fun options(vararg keys: String) = keys.map { Option(it, valueLabel(it)) }

private fun Enum<*>.option(label: Component = valueLabel(this)) = Option(name, label)

private fun switch(key: FormLabel, enabled: Boolean) = Input(key, enabled.toString(), options = listOf(Option("true", TeamText.ALLOW()), Option("false", TeamText.DENY())))

private fun TeamTerminal.fields(action: String, row: Row?) = buildList {
	fun choice(label: FormLabel, options: List<Option>, initial: String = "") = add(Input(label, initial, options = options))
	fun member() {
		if (row == null) add(Input(PLAYER, source = Lookup.MEMBER))
	}
	fun scope() = add(Input(SCOPE, "*", Lookup.ASSET, hint = SCOPE_HINT()))
	fun permission(label: FormLabel = PERMISSION) = add(Input(label, source = Lookup.PERMISSION, hint = CHOOSE_PERMISSION()))
	when (action) {
		"create", "project" -> add(Input(NAME))

		"profile" -> {
			(val shortName, val description) = defaults
			add(Input(NAME, organization))
			add(Input(TAG, shortName, optional = true))
			add(Input(DESCRIPTION, description, optional = true))
		}

		"admission" -> {
			choice(ADMISSION, JoinPolicy.entries.map { it.option() }, defaults.admission.name)
			choice(VISIBILITY, TeamVisibility.entries.map { it.option() }, defaults.visibility.name)
		}

		"invite" -> {
			add(Input(PLAYER, source = Lookup.PLAYER, hint = CHOOSE_PLAYER()))
			choice(MEMBERSHIP, MembershipKind.entries.map { it.option() })
		}

		"unban" -> add(Input(PLAYER, source = Lookup.BANNED))

		"reviewer" -> {
			member()
			choice(DECISION, listOf(Option("add", ADD()), Option("remove", REMOVE())))
		}

		"quorum" -> add(Input(QUORUM, defaults.quorum.toString()))

		"department", "position", "move" -> {
			add(Input(if (action == "position") DEPARTMENT else PARENT, source = Lookup.DEPARTMENT, optional = true, hint = RecordLabel.UNASSIGNED()))
			if (action != "move") add(Input(NAME))
		}

		"assign", "participate" -> {
			member()
			add(if (action == "assign") Input(POSITION, source = Lookup.POSITION) else Input(PROJECT, source = Lookup.PROJECT))
		}

		"retire" -> if (row?.category == "project") choice(DECISION, listOf(Option("participant", REMOVE_PLAYER()), Option("project", REVOKE_PROJECT())))

		"grant", "appoint" -> {
			member()
			if (action == "grant") permission() else add(Input(ROLE, source = Lookup.ROLE))
			scope()
			add(Input(UNTIL, "0", options = listOf(Option("0", TeamText.PERMANENT()), Option("1", TIME_1H()), Option("2", TIME_2H()), Option("24", TIME_1D()), Option("168", TIME_7D())), hint = TIME_HINT()))
		}

		"role" -> {
			add(Input(ROLE))
			permission(PERMISSIONS)
		}

		"policy" -> {
			add(switch(USE, defaults.partTimeUse))
			add(switch(BREAK, defaults.partTimeBreak))
		}

		"benefit" -> {
			permission()
			add(switch(DECISION, false))
		}

		"classify" -> add(Input(CATEGORY, row?.subtitle?.string.orEmpty()))

		"port" -> {
			choice(SIDE, listOf(Option("any", ANY()), Option("unsided", UNSIDED())) + Direction.entries.map { Option(it.serializedName, Component.translatable("gtpm.multiblock.preview.direction.${it.serializedName}")) })
			choice(MEDIUM, listOf(Option("item", ITEM()), Option("fluid", FLUID()), Option("energy", ENERGY()), Option("laser", LASER())))
			choice(FLOW, listOf(Option("in", IN()), Option("out", OUT())))
			choice(RULE, listOf(Option("inherit", INHERIT()), Option("allow", TeamText.ALLOW()), Option("deny", TeamText.DENY())))
		}

		"offer" -> add(Input(TARGET, source = Lookup.RECIPIENT, hint = RECIPIENT_HINT()))

		"dispose" -> choice(DECISION, listOf(Option("restore", RESTORE())) + options("public", "freeze"))

		"plan" -> choice(DECISION, options("FREEZE", "PUBLIC", "BEFORE", "TRANSFER") + Option("CLEAR", TerminalText.CLEAR()))

		"parent" -> add(Input(TEAM, source = Lookup.TEAM))

		"rule" -> {
			permission()
			choice(RULE, listOf(Rule.INHERIT, Rule.ALLOW, Rule.DENY, Rule.REVIEW).map { it.option(it.label()) })
		}

		"alliance", "sign" -> add(Input(ALLIANCE))

		"share" -> {
			choice(PERMISSION, listOf("machine/view", "machine/insert", "machine/extract", "asset/view", "research/read").map { Option("gtpm:$it", Component.literal("gtpm:$it")) })
			scope()
			choice(DECISION, listOf(Option("allow", TeamText.ALLOW()), Option("deny", TeamText.DENY())))
		}

		"bind" -> {
			add(Input(PROVIDER, source = Lookup.PROVIDER))
			add(Input(EXTERNAL))
		}

		"binding" -> choice(DECISION, listOf(ArchiveBinding.PAUSE.option(), ArchiveBinding.TRACK.option(TRACK()), ArchiveBinding.UNBIND.option(actionLabel("unbind"))))

		"candidate" -> choice(DECISION, listOf(Option("accept", actionLabel("accept")), Option("decline", actionLabel("decline"))))

		"research" -> choice(RULE, ResearchSharing.entries.map { it.option() })

		"business" -> {
			add(Input(OPERATION, source = Lookup.OPERATION))
			add(Input(ARGUMENTS, optional = true))
		}
	}
}

internal fun TerminalScreen.runAction(action: String, row: Row? = null) {
	val fields = menu.fields(action, row).toMutableList()
	val title = actionLabel(action)
	val subject = when {
		row != null -> TeamText.ITEM(row.label, row.code.ifEmpty { row.key })
		action == "create" -> TerminalText.TITLE()
		else -> RecordLabel.ORGANIZATION(menu.organization)
	}
	var invalid: Input? = null
	fun updateScope(field: Input) {
		if (action != "grant" || field.label != PERMISSION) return
		val index = fields.indexOfFirst { it.label == SCOPE }
		val scope = fields[index]
		val source = if (field.value.trim() == TeamExtensions.questContribution.toString()) null else Lookup.ASSET
		if (scope.source == source) return
		// A device ID cannot identify a quest. Never widen an existing restriction to a wildcard.
		val value = scope.value.takeIf { it == "*" }.orEmpty()
		fields[index] = Input(SCOPE, value, source, hint = if (source == null) QUEST_SCOPE_HINT() else SCOPE_HINT())
		redraw()
	}
	fun reviewInput() {
		invalid = fields.firstOrNull { !it.valid() }
		val arguments = if (action == "retire") fields.drop(1) else fields
		val input = arguments.joinToString(if (action == "profile") "|" else " ") {
			if (it.value.isEmpty() && it.label in listOf(PARENT, DEPARTMENT)) "-" else it.value
		}.trimEnd()
		if (invalid != null || input.length > 1024) {
			if (invalid == null) invalid = fields.last()
			redraw()
			return
		}
		val lines = buildList {
			add(subject)
			if (row != null && row.type in listOf(RowType.REQUEST, RowType.OFFER, RowType.INVITATION)) {
				(val subtitle, val state, val review, val details) = row
				add(TeamText.ITEM(subtitle, state))
				if (review == null) {
					addAll(details)
				} else {
					(val target = subject, val location, val impact, val votes, val required) = review
					add(RecordLabel.TARGET(target))
					location?.let(::add)
					add(impact)
					add(RecordLabel.VOTES(votes, required))
				}
			}
			for (field in fields) {
				val text = when {
					field.label == UNTIL && field.value == "0" -> TeamText.PERMANENT()
					field.label == UNTIL -> Component.literal(timeLabel(field.value.toLong()))
					field.value.isEmpty() -> RecordLabel.UNASSIGNED()
					else -> field.display
				}
				add(TeamText.ITEM(field.label(), text))
			}
			when (action) {
				"archive" -> add(ARCHIVE_WARNING())
				"offer" -> add(OFFER_WARNING())
				"dispose", "plan" -> if (input.equals("public", true)) add(PUBLIC_WARNING())
				"retire" -> if (fields.isNotEmpty() && input.isEmpty()) add(PROJECT_WARNING())
				"primary", "recover", "create" -> add(PRIMARY_WARNING())
				"unbind" -> add(UNBIND_WARNING())
			}
			when (action) {
				"approve" -> add(REVIEW_VOTE())

				in menu.reviewed if (action != "dispose" || input == "public") -> {
					add(REVIEW())
					if (menu.missingReviewers) add(RecordLabel.REVIEW_NEEDED())
				}

				in listOf("invite", "parent", "sign") -> add(WAITING())

				!in listOf("primary", "join", "offer", "accept", "decline", "withdraw", "reject", "cancel") -> add(DIRECT())
			}
		}
		review(title, lines, { TerminalText.CONFIRM() }, if (fields.isEmpty()) ::dismiss else returnToCurrent()) { submit(action, row, input) }
	}
	if (fields.isEmpty()) {
		reviewInput()
		return
	}
	open {
		val h = 81 + fields.size * 26
		val panel = modal(title, 286, h)
		panel.label(9, 29, 268, 13, if (invalid == null) subject else REQUIRED(), if (invalid == null) Ink.muted else Ink.red)
		fields.forEachIndexed { index, field ->
			val y = 45 + index * 26
			val title = field.label()
			fun select(choice: Option) {
				field.select(choice)
				updateScope(field)
				if (index == 0 && (action == "research" || action == "retire")) {
					if (fields.size == 2) fields.removeAt(1)
					when (choice.key) {
						"POSITION" -> fields.add(Input(POSITION, source = Lookup.POSITION))
						"PROJECT" -> fields.add(Input(PROJECT, source = Lookup.PROJECT))
						"participant" -> fields.add(Input(PLAYER, source = Lookup.MEMBER))
					}
				}
				invalid = null
			}
			fun pick() {
				when {
					field.source != null -> pick(field.source, title, ::select)
					field.label == UNTIL -> choose(PERIOD(), field.options, field.picked?.key ?: field.value, ::select)
					else -> choose(title, field.options, field.value, ::select)
				}
			}
			panel.label(9, y, 70, 16, title, if (invalid === field) Ink.red else Ink.text).apply {
				if (field.label == SCOPE && !field.canPick) style.tooltips(field.hint)
			}
			val clear = field.value.isNotEmpty() && (field.optional || (field.manual && field.picked != null))
			val width = if (clear) 177 else 195
			if (field.manual && field.picked == null) {
				val w = if (field.canPick) width - 39 else width
				panel.field(82, y, w, field.value, field.hint, {
					field.value = it
					updateScope(field)
				}, ::reviewInput).apply {
					setId("team_input_$index")
					if (field.canPick) style.tooltips(field.hint)
				}
				if (field.canPick) panel.button(84 + w, y, 37, 16, if (field.label == UNTIL) PERIOD() else TerminalText.PICK(), click = ::pick).setId("team_pick_$index")
			} else {
				val caption = if (field.value.isEmpty()) field.hint else field.display
				panel.button(82, y, width, 16, caption.copy().append(" ▾"), click = ::pick).setId("team_pick_$index")
			}
			if (clear) {
				panel.button(261, y, 16, 16, Component.literal("×")) {
					field.value = ""
					field.picked = null
					updateScope(field)
					redraw()
				}
			}
		}
		panel.button(9, h - 26, 130, 18, TerminalText.BACK(), click = ::dismiss)
		panel.button(143, h - 26, 134, 18, NEXT(), true, click = ::reviewInput).setId("team_review")
	}
}
