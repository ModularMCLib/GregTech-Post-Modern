package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.factory.UIRegistry
import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.SyncDataHolder
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.api.sync_system.managed.SyncMenu
import com.modularmc.gtpm.api.sync_system.rpc.ManagedRPC
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.client.gui.team.TerminalScreen
import com.modularmc.gtpm.common.network.packets.PacketRPCMenu
import com.modularmc.gtpm.common.team.*

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player

import com.lowdragmc.lowdraglib2.gui.factory.IContainerUIHolder
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI
import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.UUID

/** Each opening has its own filtered page, delta cursor and RPC nonce. */
@TransPrefix(valuePrefix = TEAM_ACTION)
class TeamTerminal private constructor(private val window: Int, private val viewer: Player) :
	IContainerUIHolder,
	ISyncManaged {
	private val storage by lazy(LazyThreadSafetyMode.NONE) { SyncDataHolder(this) }
	private var selected: TeamId? = null
	private var lastFindTick = -1
	private var candidatesTick = -1
	private var lastSequence = -1L
	private var teamRevision = -1L
	private var workRevision = -1L
	private var candidates: List<Option> = emptyList()
	private var indices = IntArray(0)

	@SyncToClient internal var nonce = UUID.randomUUID()

	@SyncToClient internal var version = 0L

	@SyncToClient internal var tab = TerminalTab.TEAMS

	@SyncToClient internal var offset = 0

	@SyncToClient internal var total = 0

	@SyncToClient internal var searchId = 0L

	@SyncToClient internal var filter = ""

	@SyncToClient internal var organization = ""

	@SyncToClient internal var organizationCode = ""

	@SyncToClient internal var pending = 0

	@SyncToClient internal var status: Component = Component.empty()

	@SyncToClient internal var work: Component = Component.empty()

	@SyncToClient internal var suggestions = Suggestions()

	@SyncToClient internal var defaults = EditorDefaults()

	@SyncToClient internal var failed = false

	@SyncToClient internal var missingReviewers = false

	@SyncToClient internal val reviewed = ObjectArrayList<String>()

	@SyncToClient internal val rows = ObjectArrayList<Row>()

	@field:VariantEnUS("create", "Create")
	@field:VariantZhCN("create", "创建团队")
	@field:VariantEnUS("personal", "Personal")
	@field:VariantZhCN("personal", "切回个人")
	@field:VariantEnUS("represent", "Work for team")
	@field:VariantZhCN("represent", "切换工作身份")
	@field:VariantEnUS("accept", "Accept")
	@field:VariantZhCN("accept", "接受")
	@field:VariantEnUS("decline", "Decline")
	@field:VariantZhCN("decline", "拒绝")
	@field:VariantEnUS("withdraw", "Withdraw")
	@field:VariantZhCN("withdraw", "撤回邀请或申请")
	@SyncToClient
	internal val choices = ObjectArrayList<String>()

	override fun getSyncDataHolder() = storage
	override fun getParentSyncObject(): ISyncManaged? = null
	override fun createRPCPacket(data: ManagedRPC) = PacketRPCMenu(window, data)
	override fun isStillValid(player: Player) = viewer === player && player.isAlive

	internal val pageSize: Int
		get() = when (tab) {
			TerminalTab.ASSETS -> 9
			TerminalTab.APPROVAL -> 4
			else -> 6
		}

	internal val columns get() = if (tab == TerminalTab.ASSETS) 3 else 1

	internal fun lastOffset(count: Int) = Math.ceilDiv((count - pageSize).coerceAtLeast(0), columns) * columns

	private fun show(target: String) {
		tab = target
		offset = 0
		filter = ""
		searchId = 0L
		clearStatus()
	}

	private fun clearStatus() {
		status = Component.empty()
		failed = false
	}

	private fun refresh(force: Boolean) {
		val player = viewer as? ServerPlayer ?: return
		val directory = TeamDirectory.get(player.level().server)
		val data = directory.data
		if (candidates.isNotEmpty() && player.tickCount - candidatesTick > 200) candidates = emptyList()
		if (!force && data.sequence == lastSequence && player.tickCount % 20 != 0) return
		val actor = player.uuid
		if (lastSequence < 0) {
			selected = directory.roster.primary(actor) ?: directory.memberships(actor).firstOrNull()?.teamId
			if (selected != null) show(TerminalTab.OVERVIEW)
		}
		val changed = lastSequence != data.sequence
		lastSequence = data.sequence
		val team = selected?.let(data.teams::get)?.takeIf { directory.visible(actor, it) }
		if (selected != null && team == null) {
			selected = null
			show(TerminalTab.TEAMS)
		}
		val page = directory.page(actor, team, tab, player.level().server)
		if (page == null) {
			show(if (team == null) TerminalTab.TEAMS else TerminalTab.OVERVIEW)
			failed = true
			status = TeamMessage.error(TeamErrorCode.ACCESS_DENIED)
			refresh(true)
			return
		}
		val context = directory.workContext(actor)
		val owner = (context.owner as? OwnerRef.Team)?.teamId
		val active = owner?.let { directory.roster.active(actor, it) }
		val current = if (active == null) TerminalText.PERSONAL() else TeamText.ITEM(data.teams.getValue(active.teamId).name, valueLabel(active.kind))
		val count = if (team == null) {
			0
		} else {
			val review = directory.canReview(actor, team)
			data.approvals.values.count { (val teamId, val status, val requesterId) ->
				teamId == team.id && status == ApprovalStatus.PENDING && (review || requesterId == actor)
			}
		}
		(val records = rows, val actions) = page
		val visible = if (filter.isEmpty()) records else records.filter { it.included(filter) }
		val scopeChanged = (team == null && changed) || teamRevision != (team?.revision ?: -1L) || visible.size != total
		val invalidate = scopeChanged && (searchId != 0L || candidates.isNotEmpty())
		if (invalidate) {
			if (searchId != 0L) offset = 0
			searchId = 0L
		}
		val start = offset.coerceAtMost(lastOffset(visible.size))
		// Keep the server's own row references for actions. A search can only select positions in this authorized list.
		val next = if (searchId == 0L) {
			visible.subList(start, minOf(start + pageSize, visible.size)).toList()
		} else {
			indices.map(visible::get)
		}
		for (row in next) {
			if (team != null && row.type == RowType.MEMBER) directory.memberDetails(actor, team, row)
			if (row.type == RowType.MACHINE) directory.machineDetails(actor, team, player.level().server, row)
			if (team != null && row.type == RowType.REQUEST) directory.requestDetails(actor, team, row, player.level().server)
		}
		val toReview = ObjectArrayList<String>()
		val allowed = if (team == null) {
			actions
		} else {
			val leader = team.leader.orElse(null) == actor
			val solo = directory.soloLeader(actor, team)
			fun available(action: String): Boolean {
				if (action !in requests) return true
				val rule = directory.rule(team.id, GTPM.id(action))
				if (rule == Rule.DENY) return false
				if (!rule.direct(leader, solo) && action !in toReview) toReview.add(action)
				return true
			}
			for (row in next) row.actions.removeIf { !available(it) }
			actions.filter(::available)
		}
		val insufficient = team != null && toReview.isNotEmpty() && team.leader.orElse(null) == actor && team.status == TeamStatus.ACTIVE &&
			directory.roster.rows(team.id).count { (val playerId) -> playerId != actor && directory.canReview(playerId, team) } < (data.quorum[team.id] ?: 1)
		val revision = team?.revision ?: -1L
		if (force || invalidate || next != rows || choices != allowed || reviewed != toReview || total != visible.size || offset != start || pending != count ||
			missingReviewers != insufficient || teamRevision != revision || workRevision != context.revision || work != current
		) {
			offset = start
			total = visible.size
			pending = count
			missingReviewers = insufficient
			defaults = if (team != null && team.leader.orElse(null) == actor) {
				EditorDefaults(team.shortName, team.description, team.joinPolicy, team.visibility, team.partTimeCanUseMachines, team.partTimeCanBreakMachines, data.quorum[team.id] ?: 1)
			} else {
				EditorDefaults()
			}
			organization = team?.name.orEmpty()
			organizationCode = team?.let { data.number("ORG", it.id.asString()) }.orEmpty()
			teamRevision = revision
			workRevision = context.revision
			work = current
			candidates = emptyList()
			suggestions = Suggestions()
			rows.clear()
			rows.addAll(next)
			choices.clear()
			choices.addAll(allowed)
			reviewed.clear()
			reviewed.addAll(toReview)
			version++
		}
	}

	private fun ready(sender: RPCSender, opening: UUID, expected: Long): ServerPlayer? {
		val player = sender.asPlayer() ?: return null
		if (player !== viewer || opening != nonce || version == 0L || expected != version || player.containerMenu.containerId != window) return null
		if (lastSequence != TeamDirectory.get(player.level().server).data.sequence) {
			refresh(false)
			if (version != expected) {
				if (!failed) {
					failed = false
					status = TerminalText.UPDATED()
				}
				return null
			}
		}
		return player
	}

	@RPCMethod
	fun find(sender: RPCSender, opening: UUID, expected: Long, request: Long, kind: String, start: Int) {
		val player = ready(sender, opening, expected) ?: return
		if (request <= 0 || start < 0) return
		val source = kind.enumOrNull<Lookup>() ?: return
		if (start == 0) {
			if (player.tickCount == lastFindTick) return
			lastFindTick = player.tickCount
			val directory = TeamDirectory.get(player.level().server)
			val team = selected?.let(directory.data.teams::get)?.takeIf { directory.visible(player.uuid, it) }
			candidates = directory.suggest(player, team, source, tab, filter)
		} else if (suggestions.request != request || suggestions.source != source.name || start != suggestions.offset + suggestions.values.size || start >= candidates.size) {
			return
		}
		candidatesTick = player.tickCount
		val end = minOf(start + Suggestions.BATCH, candidates.size)
		suggestions = Suggestions(request, source.name, start, candidates.size, ObjectArrayList(candidates.subList(start, end)))
		if (end == candidates.size) candidates = emptyList()
	}

	/** The search text stays on the client. Only the current window of matching indices comes back. */
	@RPCMethod
	fun display(sender: RPCSender, opening: UUID, expected: Long, request: Long, first: Int, positions: IntArray) {
		if (ready(sender, opening, expected) == null || request <= 0) return
		if (request != searchId && (request != suggestions.request || suggestions.source != Lookup.PAGE.name || candidates.isNotEmpty())) return
		if (positions.size > pageSize || first !in 0..lastOffset(total) || first % columns != 0) return
		var previous = first - 1
		for (index in positions) {
			if (index <= previous || index >= total) return
			previous = index
		}
		if (request == searchId) clearStatus()
		searchId = request
		indices = positions
		offset = first
		refresh(true)
	}

	@RPCMethod
	fun navigate(sender: RPCSender, opening: UUID, expected: Long, event: String, argument: String) {
		val player = ready(sender, opening, expected) ?: return
		if (argument.length > 1024 || argument.any(Char::isISOControl)) return
		val directory = TeamDirectory.get(player.level().server)
		val actor = player.uuid
		when (event) {
			"tab" -> {
				if (argument !in TerminalTab.order) return
				show(if (selected == null) TerminalTab.TEAMS else argument)
			}

			"filter" -> {
				if (argument.length > 64) return
				clearStatus()
				filter = argument
				searchId = 0L
				offset = 0
			}

			"scroll" -> {
				val first = argument.toIntOrNull() ?: return
				if (first !in 0..lastOffset(total) || first % columns != 0) return
				clearStatus()
				searchId = 0L
				offset = first
			}

			"row", "browse" -> {
				val team = if (event == "row") {
					rows.getOrNull(argument.toIntOrNull() ?: return)?.team
				} else {
					argument.uuidOrNull()?.let(TeamId::nativeTeam)
				} ?: return
				if (directory.data.teams[team]?.let { directory.visible(actor, it) } == true) {
					selected = team
					show(TerminalTab.OVERVIEW)
				} else {
					finish(failure(TeamErrorCode.TEAM_NOT_FOUND))
				}
			}

			"personal" -> finish(directory.select(actor, OwnerRef.Player(actor), workRevision))

			"work" -> {
				val id = TeamId.nativeTeam(argument.uuidOrNull() ?: return)
				if (directory.roster.active(actor, id) == null) {
					finish(failure(TeamErrorCode.INVALID_WORK_CONTEXT))
				} else {
					finish(directory.select(actor, OwnerRef.Team(id), workRevision))
				}
			}

			else -> {
				if (event !in choices) return
				when (event) {
					"create" -> {
						val result = directory.create(actor, argument.trim())
						if (result is TeamResult.Success) {
							selected = result.value.id
							show(TerminalTab.OVERVIEW)
						}
						finish(result)
					}

					else -> finish(directory.act(player.level().server, actor, selected ?: return, teamRevision, event, argument))
				}
			}
		}
		refresh(true)
	}

	/** Only the displayed page can supply a target. The client sends a row index and any additional fields. */
	@RPCMethod
	fun applyRow(sender: RPCSender, opening: UUID, expected: Long, index: Int, action: String, input: String) {
		val player = ready(sender, opening, expected) ?: return
		val row = rows.getOrNull(index) ?: return
		if (action !in row.actions || input.length > 1024 || input.any(Char::isISOControl)) return
		val directory = TeamDirectory.get(player.level().server)
		val actor = player.uuid
		val result = when (action) {
			"accept", "decline", "withdraw" -> directory.answer(actor, row.key.uuidOrNull() ?: return, action == "accept")

			"acceptasset" -> directory.act(player.level().server, actor, row.offer ?: return, row.revision, action, row.key)

			"admit" -> directory.act(player.level().server, actor, selected ?: return, teamRevision, action, "${row.key} ${row.team?.value ?: return}")

			else -> {
				val argument = if (input.isEmpty()) row.key else "${row.key} $input"
				if (argument.length > 1024) {
					finish(failure(TeamErrorCode.INVALID_ARGUMENT))
					refresh(true)
					return
				}
				directory.act(player.level().server, actor, selected ?: return, teamRevision, action, argument)
			}
		}
		finish(result)
		refresh(true)
	}

	private fun finish(result: TeamResult<*>) {
		failed = result is TeamResult.Failure
		status = when (result) {
			is TeamResult.Failure -> TeamMessage.error(result.code)

			is TeamResult.Success -> when (val value = result.value) {
				is UUID -> {
					val data = TeamDirectory.get((viewer as ServerPlayer).level().server).data
					val code = listOf("REQ", "GR", "DEP", "POS", "MEM").firstNotNullOfOrNull { data.codes["$it|$value"] }
					if (code != null) TeamMessage.REGISTERED(code) else TeamMessage.SUCCESS(result.revision)
				}

				is Enum<*> -> valueLabel(value)

				else -> TeamMessage.SUCCESS(result.revision)
			}
		}
	}

	override fun createUI(player: Player): ModularUI {
		val root = UITemplate.setBounds(UIElement(), 0, 0, 411, 257)
		val ui = if (player.level().isClientSide) Client.create(this, player, root) else UI.of(root)
		return UIRegistry.createUI(ui, player)
	}

	private object Client {
		fun create(menu: TeamTerminal, player: Player, root: UIElement): UI = TerminalScreen(menu, player).create(root)
	}

	private class Menu(id: Int, inventory: Inventory, val terminal: TeamTerminal) :
		ModularUIContainerMenu(UIRegistry.MENU.get(), id, inventory, terminal),
		SyncMenu {
		override fun getSyncManaged() = terminal
		override fun broadcastChanges() {
			super.broadcastChanges()
			val player = inventory.player as? ServerPlayer ?: return
			if (player.containerMenu !== this) return
			terminal.refresh(false)
			syncToPlayer(player, containerId)
		}
	}

	companion object {
		private val ID = GTPM.id("team")
		private val requests = setOf("offer", "dispose", "archive", "grant", "role", "appoint", "policy", "benefit", "rule", "share", "research", "business")

		@JvmStatic
		fun register() {
			FieldCodecs.register(Review::class.java, FieldCodecs.createCodec(::Review))
			FieldCodecs.register(EditorDefaults::class.java, FieldCodecs.createCodec(::EditorDefaults))
			FieldCodecs.register(Row::class.java, FieldCodecs.createCodec(::Row))
			FieldCodecs.register(Option::class.java, FieldCodecs.createCodec(::Option))
			FieldCodecs.register(Suggestions::class.java, FieldCodecs.createCodec(::Suggestions))
			UIRegistry.register(ID) { window, inventory, _ -> Menu(window, inventory, TeamTerminal(window, inventory.player)) }
		}

		fun open(player: ServerPlayer) = UIRegistry.open(
			player,
			ID,
			object : MenuProvider {
				override fun getDisplayName() = TerminalText.TITLE()
				override fun createMenu(id: Int, inventory: Inventory, player: Player) = Menu(id, inventory, TeamTerminal(id, player))
			},
		)
	}
}
