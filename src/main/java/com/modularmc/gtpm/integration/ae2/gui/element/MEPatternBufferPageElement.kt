package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEWildcardPatternBufferPartMachine

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectLists
import org.lwjgl.glfw.GLFW

@TransVariants(
	keyPrefix = "gtpm.gui.me_pattern",
	value = [
		Variant(
			id = "scroll",
			source = "Scroll to view more rows",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "滚动查看其他行")],
		), Variant(
			id = "material_hint",
			source = "Right-click to include or exclude this material",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "右键允许或排除此材料")],
		),
	],
)
class MEPatternBufferPageElement(machine: MEPatternBufferPartMachine, entry: MEPatternPartMachine, shell: FancyMachineUIWidget) : UIElement() {
	val patternSlots: ObjectList<AEPatternViewSlotElement>
	val nameEditor = MEPatternBufferNameEditorElement(EDITOR_X, 2, machine)
	val networkStatusLabel: GTLabelElement

	init {
		val level = shell.getOpeningPlayer().level()
		UITemplate.setBounds(this, 0, 0, WIDTH, machine.getPageHeight())
		val inventory = machine.patternInventory
		val rows = Math.ceilDiv(inventory.slots, COLUMNS)
		val grid = UIElement()
		val fullRows = inventory.slots % COLUMNS == 0
		val slots = ObjectArrayList<AEPatternViewSlotElement>(inventory.slots)
		val configureHint = MEPatternSlotEditor.label("edit")
		repeat(inventory.slots) { index ->
			val slot = AEPatternViewSlotElement(inventory, index, level, { machine.onPatternChange(index) })
			grid.place(slot, index % COLUMNS * SLOT_SIZE, index / COLUMNS * SLOT_SIZE, SLOT_SIZE, SLOT_SIZE) {
				if (fullRows) setBackgroundTexture(IGuiTexture.EMPTY)
				getStyle().tooltips(configureHint)
				setOnAddedTooltips { _, lines ->
					val id = machine.recipeId(index)
					if (id.isNotEmpty()) lines.add(Component.literal(id))
				}
				addEventListener(UIEvents.MOUSE_DOWN, { event ->
					if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !level.isClientSide) return@addEventListener
					shell.openLocalEditor(
						Component.translatable("gtpm.gui.me_pattern.slot", index + 1),
						WIDTH,
						MEPatternSlotEditor.HEIGHT,
						MEPatternSlotEditor(machine, entry, index, shell),
					)
					event.consume()
				}, true)
			}
			slots.add(slot)
		}
		patternSlots = ObjectLists.unmodifiable(slots)
		if (rows <= VISIBLE_ROWS) {
			if (fullRows) UITemplate.setBackgroundTexture(grid, GuiTextures.SLOT_GRID)
			place(grid, INSET, GRID_TOP, GRID_WIDTH, rows * SLOT_SIZE)
		} else {
			grid.getLayout().width(GRID_WIDTH.toFloat()).height((rows * SLOT_SIZE).toFloat()).flexShrink(0f)
			val scroller = scrollingGrid(grid)
			if (fullRows) UITemplate.setBackgroundTexture(scroller.viewPort, GuiTextures.SLOT_GRID)
			addChild(scroller)
		}
		if (machine is MEWildcardPatternBufferPartMachine) addMaterials(machine)
		networkStatusLabel = object : GTLabelElement(INSET, 2, statusWidth(), 10, networkStatus(machine)) {
			private var online = machine.isOnline()
			private var editing = false

			override fun screenTick() {
				if (editing != nameEditor.isEditing) {
					editing = nameEditor.isEditing
					getLayout().width(statusWidth().toFloat())
				}
				if (online != machine.isOnline()) {
					online = machine.isOnline()
					val status = networkStatus(machine)
					setValue(status)
					getStyle().tooltips(status)
				}
				super.screenTick()
			}
		}.apply {
			setId("me_network_status")
			setTextAlignHorizontal(Horizontal.LEFT).setTextWrap(TextWrap.HIDE).setTextAlignVertical(Vertical.CENTER)
			getStyle().overflowVisible(false).tooltips(networkStatus(machine))
		}
		addChildren(networkStatusLabel, nameEditor)
	}

	private fun addMaterials(wildcard: MEWildcardPatternBufferPartMachine) {
		var scroll = 0
		val scrollHint = MEPatternSlotEditor.label("scroll")
		val materialHint = MEPatternSlotEditor.label("material_hint")
		addChild(
			GTLabelElement(30, 18, 120, 10).apply {
				addEventListener(UIEvents.TICK) { setValue(Component.literal(wildcard.materials.size.toString())) }
			},
		)
		repeat(18) { position ->
			place(GTItemSlotElement(), INSET + position % 9 * 18, 34 + position / 9 * 18, 18, 18) {
				setCanPutItems(false).setCanTakeItems(false)
				setOnAddedTooltips { _, lines ->
					lines.add(materialHint)
					if (wildcard.materials.size > 18) lines.add(scrollHint)
				}
				fun refreshMaterial() {
					val stack = wildcard.materials.getOrNull(scroll + position) ?: ItemStack.EMPTY
					setItem(stack, false)
					setBackgroundTexture(if (!stack.isEmpty && wildcard.isExcluded(stack)) GuiTextures.SLOT_DARK else GuiTextures.SLOT)
				}
				refreshMaterial()
				addEventListener(UIEvents.TICK) { refreshMaterial() }
				addEventListener(UIEvents.MOUSE_WHEEL, { event ->
					val rows = Math.ceilDiv(wildcard.materials.size, 9)
					scroll = (scroll + if (event.deltaY > 0) -9 else 9).coerceIn(0, (rows - 2).coerceAtLeast(0) * 9)
					event.consume()
				}, true)
				addEventListener(UIEvents.MOUSE_DOWN, { event ->
					val index = scroll + position
					if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
						wildcard.materials.getOrNull(index)?.let { wildcard.rpcToServer("toggleMaterial", index, it) }
					}
					event.consume()
				}, true)
			}
		}
	}

	private fun statusWidth(): Int {
		val reserved = if (nameEditor.isEditing) MEPatternBufferNameEditorElement.WIDTH else MEPatternBufferNameEditorElement.BUTTON_SIZE
		return WIDTH - 2 * INSET - reserved - 2
	}

	companion object {
		const val WIDTH = 178
		private const val INSET = 8
		private const val GRID_TOP = 14
		private const val COLUMNS = 9
		private const val VISIBLE_ROWS = 6
		private const val SLOT_SIZE = 18
		private const val GRID_WIDTH = COLUMNS * SLOT_SIZE
		private const val EDITOR_X = WIDTH - INSET - MEPatternBufferNameEditorElement.WIDTH

		@JvmStatic
		fun height(count: Int): Int = GRID_TOP + SLOT_SIZE * minOf(VISIBLE_ROWS, Math.ceilDiv(count, COLUMNS)) + 2

		private fun scrollingGrid(grid: UIElement): GTScrollerViewElement = GTScrollerViewElement(INSET, GRID_TOP, GRID_WIDTH, VISIBLE_ROWS * SLOT_SIZE).apply {
			GTScrollerViewElement.scrollByRow(this, SLOT_SIZE)
			verticalContainer { it.getLayout().minHeight(0f) }
			addScrollViewChild(grid)
			// 滚动只改变容器的位置，子槽位自身的布局不会触发原版 Slot 坐标更新。
			val refreshSlots = UIEventListener {
				grid.selfAndAllChildren().forEach { if (it is ItemSlot) it.updateSlotPosition() }
			}
			viewContainer.addEventListener(UIEvents.LAYOUT_CHANGED, refreshSlots)
			viewPort.addEventListener(UIEvents.LAYOUT_CHANGED, refreshSlots)
			addEventListener(UIEvents.LAYOUT_CHANGED, refreshSlots)
		}

		private fun networkStatus(machine: MEPatternBufferPartMachine): Component = Component.translatable(if (machine.isOnline()) "gtpm.gui.me_network.online" else "gtpm.gui.me_network.offline")
	}
}
