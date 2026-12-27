package com.modularmc.gtpm.common.team.terminal

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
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
import com.modularmc.gtpm.common.network.packets.PacketRPCMenu
import com.modularmc.gtpm.common.team.*

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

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
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.UUID

/** Each opening has its own filtered snapshot, delta cursor and RPC nonce. */
class TeamTerminal private constructor(private val window: Int, private val viewer: Player) :
	IContainerUIHolder,
	ISyncManaged {
	private val storage by lazy(LazyThreadSafetyMode.NONE) { SyncDataHolder(this) }
	private var selected: TeamId? = null
	private var tab = TerminalTab.TEAMS
	private var offset = 0
	private var options = emptyList<Row>()
	private var lastSequence = -1L
	private var teamRevision = -1L
	private var workRevision = -1L

	@SyncToClient private var nonce = UUID.randomUUID()

	@SyncToClient private var version = 0L

	@SyncToClient private var title: Component = Component.empty()

	@SyncToClient private var status: Component = Component.empty()

	@SyncToClient private var work: Component = Component.empty()

	@SyncToClient internal var suggestions = Suggestions()

	@SyncToClient private val lines = ObjectArrayList<Component>()

	@SyncToClient private val keys = ObjectArrayList<String>()

	@field:TransVariants(
		keyPrefix = TEAM_ACTION,
		value = [
			Variant("create", "Create", [Translation(ZH_CN, "创建团队")]),
			Variant("personal", "Personal", [Translation(ZH_CN, "切回个人")]),
			Variant("represent", "Work for team", [Translation(ZH_CN, "切换工作身份")]),
			Variant("accept", "Accept", [Translation(ZH_CN, "接受")]),
			Variant("decline", "Decline", [Translation(ZH_CN, "拒绝")]),
			Variant("withdraw", "Withdraw", [Translation(ZH_CN, "撤回邀请或申请")]),
		],
	)
	@SyncToClient
	private val choices = ObjectArrayList<String>()

	override fun getSyncDataHolder() = storage
	override fun getParentSyncObject(): ISyncManaged? = null
	override fun createRPCPacket(data: ManagedRPC) = PacketRPCMenu(window, data)
	override fun isStillValid(player: Player) = viewer === player && player.isAlive

	private fun refresh(force: Boolean) {
		val player = viewer as? ServerPlayer ?: return
		val directory = TeamDirectory.get(player.server)
		val data = directory.data
		if (!force && data.sequence == lastSequence && player.tickCount % 20 != 0) return
		lastSequence = data.sequence
		val actor = player.uuid
		val team = selected?.let { data.teams[it] }?.takeIf { directory.visible(actor, it) }
		if (selected != null && team == null) {
			selected = null
			tab = TerminalTab.TEAMS
			offset = 0
			status = Component.empty()
		}
		val page = directory.page(actor, team, tab, player.server)
		if (page == null) {
			tab = if (team == null) TerminalTab.TEAMS else TerminalTab.OVERVIEW
			offset = 0
			status = Component.empty()
			refresh(true)
			return
		}
		val context = directory.workContext(actor)
		val current = (context.owner as? OwnerRef.Team)?.let { data.teams[it.teamId]?.name } ?: TerminalText.PERSONAL()
		work = TerminalText.WORK(current)
		offset = offset.coerceIn(0, ((page.rows.size - 1).coerceAtLeast(0) / SIZE) * SIZE)
		val heading = TerminalText.HEADING(team?.name ?: TerminalText.TITLE(), TerminalTab.label(tab), offset / SIZE + 1, (page.rows.size + SIZE - 1).coerceAtLeast(SIZE) / SIZE)
		val next = page.rows.drop(offset).take(SIZE)
		val actions = page.actions
		val revision = team?.revision ?: -1L
		if (force || next != options || choices != actions || title != heading || teamRevision != revision || workRevision != context.revision) {
			teamRevision = revision
			workRevision = context.revision
			title = heading
			keys.clear()
			next.mapTo(keys) { it.key }
			options = next
			lines.clear()
			next.mapTo(lines) { it.label }
			choices.clear()
			choices.addAll(actions)
			suggestions = Suggestions()
			version++
		}
	}

	private fun ready(sender: RPCSender, opening: UUID, expected: Long): ServerPlayer? {
		val player = sender.asPlayer() ?: return null
		if (player !== viewer || opening != nonce || version == 0L || expected != version || player.containerMenu.containerId != window) return null
		if (lastSequence != TeamDirectory.get(player.server).data.sequence) {
			refresh(false)
			if (version != expected) {
				status = TerminalText.UPDATED()
				return null
			}
		}
		return player
	}

	@RPCMethod
	fun find(sender: RPCSender, opening: UUID, expected: Long, request: Long, kind: String, search: String, start: Int) {
		val player = ready(sender, opening, expected) ?: return
		if (search.length > 64 || search.any(Char::isISOControl)) return
		val source = kind.enumOrNull<Lookup>() ?: return
		val directory = TeamDirectory.get(player.server)
		val team = selected?.let(directory.data.teams::get)?.takeIf { directory.visible(player.uuid, it) }
		suggestions = directory.suggest(player, team, source, search, start, request)
	}

	@RPCMethod
	fun navigate(sender: RPCSender, opening: UUID, expected: Long, event: String, argument: String) {
		val player = sender.asPlayer() ?: return
		if (player !== viewer || opening != nonce || expected != version || argument.length > 1024) return
		val directory = TeamDirectory.get(player.server)
		if (lastSequence != directory.data.sequence) {
			status = TerminalText.UPDATED()
			refresh(true)
			return
		}
		when (event) {
			"tab" -> {
				if (argument !in TerminalTab.order) return
				tab = argument
				if (tab == TerminalTab.TEAMS) selected = null
				offset = 0
				status = Component.empty()
			}

			"next" -> offset += SIZE

			"previous" -> offset -= SIZE

			"row" -> {
				val row = options.getOrNull(argument.toIntOrNull() ?: return) ?: return
				selected = row.team ?: return
				tab = TerminalTab.OVERVIEW
				offset = 0
			}

			else -> {
				if (event !in choices) return
				val actor = player.uuid
				val result = when (event) {
					"create" -> directory.create(actor, argument.trim())

					"personal" -> directory.select(actor, OwnerRef.Player(actor), workRevision)

					"represent" -> directory.select(actor, OwnerRef.Team(selected ?: return), workRevision)

					"accept", "decline" -> argument.uuidOrNull()?.let { directory.answer(actor, it, event == "accept") }
						?: failure(TeamErrorCode.INVALID_ARGUMENT)

					"acceptasset" -> options.firstOrNull { it.key == argument }?.let { row ->
						directory.act(player.server, actor, row.offer ?: return, row.revision, event, argument)
					} ?: failure(TeamErrorCode.INVALID_ARGUMENT)

					else -> {
						val id = selected ?: return
						directory.act(player.server, actor, id, teamRevision, event, argument)
					}
				}
				status = when (result) {
					is TeamResult.Failure -> TeamMessage.error(result.code)
					is TeamResult.Success -> if (result.value is UUID) TeamMessage.REGISTERED(result.value.toString()) else TeamMessage.SUCCESS(result.revision)
				}
			}
		}
		refresh(true)
	}

	override fun createUI(player: Player): ModularUI {
		val root = UITemplate.setBounds(UIElement(), 0, 0, 318, 228)
		root.style { it.backgroundTexture(GuiTextures.BACKGROUND) }
		var input = ""
		var action = 0
		var displayed = -1L
		fun send(event: String, argument: String = "") {
			if (player.level().isClientSide && displayed > 0 && displayed == version) rpcToServer("navigate", nonce, displayed, event, argument)
		}
		fun button(x: Int, y: Int, width: Int, caption: Component, click: () -> Unit): GTButtonElement {
			val element = GTButtonElement(x, y, width, 15).setText(caption).setOnClick { click() }
			root.addChild(element)
			return element
		}
		fun label(x: Int, y: Int, width: Int) = GTLabelElement(x, y, width, 12).also { root.addChild(it) }
		val heading = label(8, 6, 199)
		val identity = label(209, 6, 100)
		TerminalTab.order.forEachIndexed { i, page -> button(7, 22 + 16 * i, 62, TerminalTab.label(page)) { send("tab", page) } }
		val field = GTTextFieldElement(72, 175, 238, 15)
		field.setAnyString()
		field.setTextResponder { input = it }
		root.addChild(field)
		val rows = List(SIZE) { i ->
			button(72, 22 + 16 * i, 238, Component.empty()) {
				input = keys.getOrNull(i) ?: return@button
				field.setText(input, false)
				send("row", i.toString())
			}
		}
		button(72, 152, 28, Component.literal("<")) { send("previous") }
		button(282, 152, 28, Component.literal(">")) { send("next") }
		val hint = label(103, 154, 177)
		button(72, 193, 20, Component.literal("<")) { action = (action - 1).mod(choices.size.coerceAtLeast(1)) }
		val operation = label(96, 195, 123)
		button(220, 193, 20, Component.literal(">")) { action = (action + 1).mod(choices.size.coerceAtLeast(1)) }
		button(243, 193, 67, TerminalText.CONFIRM()) { choices.getOrNull(action)?.let { send(it, input) } }
		val feedback = label(8, 210, 301)
		var lastAction = -1
		var previousChoices = emptyList<String>()
		root.addEventListener(UIEvents.TICK) {
			if (displayed != version || lastAction != action) {
				if (previousChoices != choices) {
					action = 0
					previousChoices = choices.toList()
				}
				if (displayed != version) {
					input = ""
					field.setText("", false)
				}
				lastAction = action
				displayed = version
				heading.setText(title)
				identity.setText(work)
				feedback.setText(status)
				rows.forEachIndexed { i, row ->
					val value = lines.getOrNull(i)
					row.setVisible(value != null)
					row.setText(value?.string?.take(36).orEmpty(), false)
					row.style { it.tooltips(TeamText.ITEM(value ?: Component.empty(), keys.getOrNull(i).orEmpty())) }
				}
				val choice = choices.getOrNull(action)
				operation.setText(choice?.let(::actionLabel) ?: TerminalText.READONLY())
				hint.setText(TerminalHint.forAction(choice))
			}
		}
		return UIRegistry.createUI(UI.of(root), player)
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
		private const val SIZE = 8
		private val ID = GTPM.id("team")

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
