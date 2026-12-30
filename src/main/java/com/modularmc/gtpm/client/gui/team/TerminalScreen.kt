package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.style.MachineUIStyles
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture
import com.modularmc.gtpm.common.team.terminal.*
import com.modularmc.gtpm.common.team.terminal.TerminalText.*

import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player

import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import com.lowdragmc.lowdraglib2.math.Size
import org.lwjgl.glfw.GLFW

/** Local selection and forms belong to one open menu. Only versioned intents cross to the server. */
internal class TerminalScreen(val menu: TeamTerminal, private val player: Player) {
	private lateinit var root: UIElement
	private var width = 411
	private var height = 257
	private var shown = -1L
	private var dirty = true
	private var lastTab = ""
	private var selectedRow: Row? = null
	private var sentAt = -1
	private var loadingSentAt = -1
	private var scrollTarget: Int? = null
	private var requestId = 0L
	private var modalBack: () -> Unit = ::dismiss
	private var popup: (TerminalScreen.() -> Unit)? = null
	private var loading: SearchEntries? = null
	private var results: SearchEntries? = null
	private var pickerSearch = ""
	private var page: SearchEntries? = null
	private var pageSearch = ""
	private var appliedSearch = ""
	internal val total get() = page?.takeIf { it.request == menu.searchId }?.size ?: menu.total
	private var palette = MachineUIStyles.palette()
	internal val selectedIndex get() = menu.rows.indexOfFirst { it === selectedRow }.coerceAtLeast(0)
	internal val selected get() = menu.rows.getOrNull(selectedIndex)

	fun create(element: UIElement): UI {
		root = element
		root.setId("team_terminal")
		root.addEventListener(UIEvents.TICK) { tick() }
		root.addEventListener(UIEvents.KEY_DOWN, { event ->
			if (event.keyCode == GLFW.GLFW_KEY_ESCAPE && popup != null) {
				event.hasHandler = true
				event.stopImmediatePropagation()
				modalBack()
			}
		}, true)
		return UI.of(
			root,
		) { available ->
			width = (available.width - 6).coerceIn(310, 411)
			height = (available.height - 6).coerceIn(228, 257)
			dirty = true
			Size.of(width, height)
		}
	}

	private fun tick() {
		if (shown != menu.version) {
			val previous = selectedRow
			selectedRow = if (lastTab == menu.tab && previous != null) {
				menu.rows.firstOrNull { (val key, val label, val type) -> type == previous.type && key == previous.key && label == previous.label }
			} else {
				null
			}
			sentAt = -1
			if (lastTab != menu.tab || menu.failed || menu.status.string.isNotEmpty()) {
				scrollTarget = null
			}
			if (lastTab != menu.tab) {
				appliedSearch = ""
				pageSearch = ""
			}
			lastTab = menu.tab
			shown = menu.version
			selectedRow = selected
			dismiss()
			if (page?.request != menu.searchId) {
				page = null
				if (appliedSearch.isNotEmpty()) searchPage()
			}
		}
		if (sentAt >= 0 && player.tickCount - sentAt > 100) {
			sentAt = -1
			scrollTarget = null
			if (loading?.source == Lookup.PAGE) {
				loading = null
				loadingSentAt = -1
			}
			if (page?.request != menu.searchId) page = null
			dirty = true
		}
		if (loading != null && loadingSentAt >= 0 && player.tickCount - loadingSentAt > 100) {
			val timedOut = loading!!
			loading = null
			loadingSentAt = -1
			if (timedOut.source == Lookup.PAGE) {
				sentAt = -1
				if (page?.request != menu.searchId) page = null
			} else {
				timedOut.filter(pickerSearch)
				results = timedOut
			}
			dirty = true
		}
		// Coalesce wheel input while the server is still returning the previous row window.
		if (sentAt < 0) {
			scrollTarget?.let { target ->
				val first = target.coerceAtMost(menu.lastOffset(total))
				if (first == menu.offset) {
					scrollTarget = null
				} else {
					val filtered = page?.takeIf { it.request == menu.searchId }
					if (filtered == null) menu.rpcToServer("navigate", menu.nonce, shown, "scroll", first.toString()) else filtered.display(menu, first)
					sentAt = player.tickCount
				}
			}
		}
		loading?.let { batch ->
			if (batch.receive(menu) {
					loadingSentAt = player.tickCount
					if (batch.source == Lookup.PAGE) sentAt = player.tickCount
				}
			) {
				loading = null
				loadingSentAt = -1
				if (batch.source == Lookup.PAGE) {
					page = batch
					searchPage()
				} else {
					batch.filter(pickerSearch)
					results = batch
					dirty = true
				}
			}
		}
		if (palette != MachineUIStyles.palette()) {
			palette = MachineUIStyles.palette()
			dirty = true
		}
		if (!dirty) return
		dirty = false
		draw()
	}

	fun scroll(direction: Int) {
		if (popup != null || shown != menu.version || (sentAt >= 0 && scrollTarget == null)) return
		val target = (scrollTarget ?: menu.offset) + direction * menu.columns
		scrollTarget = target.coerceIn(0, menu.lastOffset(total))
	}

	fun navigate(event: String, argument: String = "") {
		if (sentAt >= 0 || shown <= 0 || shown != menu.version) return
		scrollTarget = null
		if (event == "tab" || event == "browse" || event == "row") {
			pageSearch = ""
			appliedSearch = ""
		}
		menu.rpcToServer("navigate", menu.nonce, shown, event, argument)
		sentAt = player.tickCount
		dirty = true
	}

	fun submit(action: String, row: Row?, input: String = "") {
		if (sentAt >= 0 || shown <= 0 || shown != menu.version) return
		if (row == null) {
			navigate(action, input)
		} else {
			val index = menu.rows.indexOfFirst { it === row }
			if (index < 0) return
			scrollTarget = null
			menu.rpcToServer("applyRow", menu.nonce, shown, index, action, input)
			sentAt = player.tickCount
		}
		dismiss()
	}

	fun select(row: Row) {
		selectedRow = row
		dirty = true
	}

	private fun draw() {
		root.modularUI?.let { ui ->
			ui.clearFocus()
			ui.shouldCloseOnEsc(popup == null)
		}
		root.clearAllChildren()
		val waiting = sentAt >= 0 && scrollTarget == null
		val content = root.box(0, 0, width, height)
		val frameWidth = width - TerminalRail.OVERHANG
		val frame = content.box(TerminalRail.OVERHANG, 0, frameWidth, height, GuiTextures.BACKGROUND)
		val inner = frameWidth - 16
		if (shown <= 0) {
			frame.label(8, 8, inner, 16, LOADING())
			return
		}
		TerminalRail.attach(content, this)
		with(frame) {
			image(8, 8, 15, 15, GuiTextures.GREGTECH_LOGO)
			val title = TITLE()
			val view = VIEW()
			val identity = IDENTITY()
			val left = if (inner >= 340) 34 + textWidth(title, 9).coerceIn(48, 76) else 26
			if (left > 26) {
				label(26, 7, left - 34, 17, title, size = 9)
				fill(left - 5, 10, 1, 11, Ink.line)
			}
			val viewWidth = (textWidth(view) + 4).coerceIn(23, 48)
			val workWidth = (textWidth(identity) + 4).coerceIn(39, 70)
			val space = inner - left - viewWidth - workWidth - 16
			val browseWidth = space * 45 / 100
			val workX = left + viewWidth + browseWidth + 4
			val name = if (menu.organization.isEmpty()) TerminalTab.label(TerminalTab.TEAMS) else Component.literal(menu.organization)
			label(left, 7, viewWidth, 17, view, Ink.muted)
			button(left + viewWidth, 7, browseWidth, 17, name.copy().append(" ▾")) { browse() }.apply {
				setId("team_view")
				style.tooltips(name, Component.literal(menu.organizationCode))
			}
			label(workX, 7, workWidth, 17, identity, Ink.muted)
			button(workX + workWidth, 7, space - browseWidth, 17, menu.work.copy().append(" ▾")) {
				pick(Lookup.WORK, identity) { choice ->
					if (choice.key == "personal") navigate("personal") else navigate("work", choice.key)
				}
			}.apply {
				setId("team_work")
				style.tooltips(PLACEMENT(menu.work))
			}
			val close = GTButtonElement(inner - 8, 7, 16, 17)
			close.noText()
			close.setIcon(GuiTextures.CLOSE_ICON.copy().setColor(Ink.text))
			close.style.tooltips(CLOSE())
			close.setOnClick { player.closeContainer() }
			addChild(close)
			fill(8, 27, inner, 1, Ink.line)
			fill(8, height - 23, inner, 1, Ink.line)
			fill(
				9,
				height - 15,
				4,
				4,
				when {
					waiting -> Ink.gold
					menu.failed -> Ink.red
					else -> Ink.green
				},
			)
			if (!waiting) label(17, height - 20, inner - 25, 13, if (menu.status.string.isEmpty()) SYNCED() else menu.status)
			box(8, 31, inner, height - 58).drawPage(this@TerminalScreen, inner, height - 58)
		}
		if (popup != null || waiting) content.setActive(false)
		popup?.invoke(this)
	}

	private fun searchPage() {
		scrollTarget = null
		val entries = page
		if (entries == null) {
			loading = SearchEntries(Lookup.PAGE, ++requestId).also { it.fetch(menu) }
			loadingSentAt = player.tickCount
		} else {
			entries.filter(appliedSearch)
			entries.display(menu, 0)
		}
		sentAt = player.tickCount
		dirty = true
	}

	fun search(parent: UIElement, x: Int, y: Int, w: Int) {
		fun apply() {
			if (shown != menu.version || sentAt >= 0) return
			appliedSearch = pageSearch.trim().take(64)
			if (appliedSearch.isEmpty()) navigate("scroll", "0") else searchPage()
		}
		val caption = SEARCH()
		val size = (textWidth(caption, 7) + 7).coerceIn(30, minOf(52, w - 32))
		parent.field(x, y, w - size - 2, pageSearch, caption, { pageSearch = it }, ::apply).style.tooltips(SEARCH_HELP())
		parent.button(x + w - size, y, size, 16, caption, click = ::apply)
	}

	fun redraw() {
		dirty = true
	}

	fun returnToCurrent(): () -> Unit {
		val previous = popup
		return { if (previous == null) dismiss() else open(previous) }
	}

	fun dismiss() {
		popup = null
		modalBack = ::dismiss
		loading = null
		results = null
		dirty = true
	}

	fun open(draw: TerminalScreen.() -> Unit) {
		if (sentAt >= 0) return
		scrollTarget = null
		popup = draw
		loading = null
		results = null
		dirty = true
	}

	fun modal(title: Component, w: Int, h: Int, back: () -> Unit = ::dismiss): UIElement {
		modalBack = back
		val shade = root.box(0, 0, width, height, ColorRectTexture(0x88071017.toInt()))
		shade.stopInteractionEventsPropagation()
		shade.addEventListener(UIEvents.MOUSE_DOWN) { if (it.target === shade) back() }
		val panel = shade.box((width - w) / 2, (height - h) / 2, w, h, GuiTextures.BACKGROUND)
		panel.setFocusable(true)
		panel.focus()
		panel.label(9, 7, w - 36, 16, title, size = 9)
		panel.button(w - 24, 7, 16, 16, Component.literal("×"), click = back).setId("team_close_dialog")
		panel.fill(8, 26, w - 16, 1, Ink.line)
		return panel
	}

	fun allPages() = open {
		val panel = modal(MENU(), 268, 149)
		TerminalTab.order.forEachIndexed { i, tab ->
			val x = 8 + i % 3 * 85
			val y = 31 + i / 3 * 27
			panel.button(x, y, 82, 24, TerminalTab.label(tab), menu.tab == tab) {
				navigate("tab", tab)
				dismiss()
			}
		}
	}

	private fun browse() = pick(Lookup.VIEW, BROWSE()) { navigate("browse", it.key) }

	fun pick(source: Lookup, title: Component, select: (Option) -> Unit) {
		if (sentAt >= 0 || shown != menu.version) return
		val back = returnToCurrent()
		var term = ""
		var first = 0
		pickerSearch = ""
		fun search() {
			pickerSearch = term.trim().take(64)
			first = 0
			results?.filter(pickerSearch)
			redraw()
		}
		open {
			val panel = modal(title, 246, 200, back)
			panel.field(9, 31, 184, term, SEARCH(), { term = it }, ::search).apply {
				setId("team_lookup_search")
				style.tooltips(SEARCH_HELP())
			}
			panel.button(195, 31, 42, 16, SEARCH(), click = ::search).setId("team_lookup_submit")
			val entries = results
			when {
				entries == null -> panel.label(10, 52, 226, 16, LOADING())

				entries.size == 0 -> panel.label(10, 52, 226, 16, EMPTY())

				else -> {
					val total = entries.size
					val visible = Suggestions.SIZE
					val range = if (total > visible) panel.label(104, 172, 133, 17, scrollRange(first, visible, total), Ink.muted, 7, Horizontal.RIGHT) else null
					val start = (first - visible).coerceAtLeast(0)
					val end = minOf(first + visible * 2, total)
					val list = panel.scrollRows("team_candidates", 9, 51, 228, 19, visible, total, first) { row ->
						first = row
						range?.setText(scrollRange(first, visible, total))
						if (first < start || first + visible > end) redraw()
					}
					for (i in start until end) {
						val option = entries[i]
						(val label, val enabled) = option
						val row = list.lineButton(0, i * 19, 228, 19, false) {
							if (enabled) {
								back()
								select(option)
							}
						}
						row.setId("team_result_$i")
						row.setActive(enabled)
						row.label(5, 1, 216, 16, label, if (enabled) Ink.text else Ink.muted)
					}
				}
			}
			if (source == Lookup.VIEW) {
				panel.button(9, 172, 94, 17, TerminalTab.label(TerminalTab.TEAMS)) {
					dismiss()
					navigate("tab", TerminalTab.TEAMS)
				}
			}
		}
		loading = SearchEntries(source, ++requestId).also { it.fetch(menu) }
		loadingSentAt = player.tickCount
	}
}
