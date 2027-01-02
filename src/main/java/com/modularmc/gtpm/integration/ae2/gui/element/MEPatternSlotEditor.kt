package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.style.MachineUIStyles
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEPatternPartMachine
import com.modularmc.gtpm.integration.xei.RecipeIdTransferTarget

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.neoforged.neoforge.transfer.item.ItemUtil

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import org.lwjgl.glfw.GLFW

@TransPrefix(valuePrefix = "gtpm.gui.me_pattern")
@VariantEnUS("slot", "Pattern %s")
@VariantZhCN("slot", "样板 %s")
@VariantEnUS("enable", "Enable")
@VariantZhCN("enable", "启用样板")
@VariantEnUS("disable", "Disable")
@VariantZhCN("disable", "停用样板")
@VariantEnUS("items", "Items")
@VariantZhCN("items", "物品催化剂")
@VariantEnUS("fluids", "Fluids")
@VariantZhCN("fluids", "流体催化剂")
@VariantEnUS("circuit", "Circuit")
@VariantZhCN("circuit", "编程电路")
@VariantEnUS("edit", "Middle click to configure")
@VariantZhCN("edit", "中键配置此样板")
@VariantEnUS("id", "Recipe ID")
@VariantZhCN("id", "配方 ID")
@VariantEnUS("lock", "Lock")
@VariantZhCN("lock", "锁定")
@VariantEnUS("unlock", "Unlock")
@VariantZhCN("unlock", "解锁")
@VariantEnUS("requires_pattern", "Insert an encoded pattern to use this control")
@VariantZhCN("requires_pattern", "放入已编码样板后可用")
@VariantEnUS("id_hint", "Enter or transfer a recipe ID from JEI/EMI. Right-click to clear.")
@VariantZhCN("id_hint", "输入配方 ID，或从 JEI／EMI 转移。右键清空。")
@VariantEnUS("lock_hint", "Lock the recipe ID. You can also press Enter in the field.")
@VariantZhCN("lock_hint", "锁定配方 ID，也可以在输入框内按回车。")
@VariantEnUS("unlock_hint", "Unlock the recipe ID for editing")
@VariantZhCN("unlock_hint", "解锁后可以修改配方 ID")
@VariantEnUS("item_hint", "Item catalyst: click with an item to insert, or with an empty cursor to take it out.")
@VariantZhCN("item_hint", "物品催化剂：手持物品点击放入，空手点击取出。")
@VariantEnUS("circuit_hint", "Left-click or scroll to change the circuit, right-click to clear it.")
@VariantZhCN("circuit_hint", "左键或滚轮调整电路，右键清除。")
class MEPatternSlotEditor internal constructor(private val machine: MEPatternBufferPartMachine, private val entry: MEPatternPartMachine, private val index: Int, private val shell: FancyMachineUIWidget) :
	UIElement(),
	RecipeIdTransferTarget {
	private val revision = machine.getPatternRevision(index)
	private val hasPattern = machine.hasEncodedPattern(index)
	private var lastId: String? = null
	private var locked = false
	private var paused = false

	private val enabled = GTButtonElement(63, 29, 52, 16, GuiTextures.BUTTON) {
		machine.rpcToServer("setPatternPaused", index, revision, !paused)
	}
	private val field = GTTextFieldElement(28, 4, 104, 18).setAnyString().useMachineInset()
	private val lock = GTButtonElement(134, 4, 36, 18, GuiTextures.BUTTON) {
		configure(if (locked) lastId.orEmpty() else field.getText().trim(), !locked)
	}

	init {
		enabled.setDisplay(hasPattern)
		lock.setActive(hasPattern)
		addChildren(enabled, field, lock)
		place(GTItemSlotElement(), 8, 4, 18, 18) {
			setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT)
			setItem(ItemUtil.getStack(machine.patternInventory, index), false)
			if (!hasPattern) getStyle().tooltips(label("requires_pattern"))
		}
		with(field) {
			getLayout().paddingHorizontal(3f).paddingTop(4f).paddingBottom(0f)
			textFieldStyle { it.fontSize(8f).placeholder(label("id").copy().withColor(MachineUIStyles.palette().textColor)) }
			addEventListener(UIEvents.MOUSE_DOWN, { event ->
				if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !locked) {
					setText("", false)
					configure("", false)
					event.consume()
				}
			}, true)
			addEventListener(UIEvents.KEY_DOWN, { event ->
				if ((event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) && !locked) {
					configure(getText().trim(), true)
					event.consume()
				}
			}, true)
		}

		addChildren(
			GTLabelElement(8, 33, 54, 10, label("items")),
			GTLabelElement(116, 33, 54, 10, label("fluids")),
			GTLabelElement(68, 52, 46, 10, label("circuit")),
		)
		catalystSlots(machine.slotItems[index], machine.slotFluids[index].getStorages(), 8, 116, 45) { slot, fluid, shift ->
			if (fluid) {
				machine.rpcToServer("clickPatternFluid", index, revision, slot, shift)
			} else {
				machine.rpcToServer("clickPatternItem", index, revision, slot)
			}
		}
		place(GTItemSlotElement(), 80, 63, 18, 18) {
			setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT)
			getStyle().tooltips(label("circuit_hint"))
			addEventListener(UIEvents.TICK) { setItem(ItemUtil.getStack(machine.slotCircuits[index], 0), false) }
			addEventListener(UIEvents.MOUSE_DOWN, { event ->
				when (event.button) {
					GLFW.GLFW_MOUSE_BUTTON_RIGHT -> setCircuit(-1)
					GLFW.GLFW_MOUSE_BUTTON_LEFT -> setCircuit((circuit() + 1) % 33)
				}
				event.consume()
			}, true)
			addEventListener(UIEvents.MOUSE_WHEEL) { event ->
				setCircuit(Math.floorMod(circuit() + if (event.deltaY > 0) 1 else -1, 33))
				event.consume()
			}
		}
		refresh()
	}

	private fun circuit(): Int = IntCircuitBehaviour.getCircuitConfiguration(ItemUtil.getStack(machine.slotCircuits[index], 0))

	private fun setCircuit(value: Int) {
		machine.rpcToServer("configurePatternCircuit", index, revision, value)
	}

	override fun acceptsTransfer(): Boolean = hasPattern && !locked && current() && isActiveInHierarchy

	private fun current(): Boolean = !machine.isRemoved && machine.getPatternRevision(index) == revision && machine.hasEncodedPattern(index) == hasPattern

	override fun transfer(id: Identifier): Boolean {
		if (!acceptsTransfer()) return false
		val text = id.toString()
		field.setText(text, false)
		configure(text, true)
		return true
	}

	private fun configure(id: String, lockRecipe: Boolean) {
		if (!hasPattern || !current() || id.length > 256 || (id.isNotEmpty() && Identifier.tryParse(id) == null)) return
		machine.rpcToServer("configurePatternRecipe", index, revision, id, lockRecipe)
	}

	private fun refresh() {
		val id = machine.recipeId(index)
		val isLocked = machine.lockedRecipe(index, entry) != null
		val isPaused = machine.isSlotPaused(index)
		if (id == lastId && locked == isLocked && paused == isPaused) return
		if (id != lastId || locked != isLocked) field.setText(id, false)
		lastId = id
		locked = isLocked
		paused = isPaused
		field.setActive(hasPattern && !locked)
		val fieldHint = label(
			if (!hasPattern) {
				"requires_pattern"
			} else if (locked) {
				"unlock_hint"
			} else {
				"id_hint"
			},
		)
		if (id.isEmpty()) {
			field.getStyle().tooltips(fieldHint)
		} else {
			field.getStyle().tooltips(Component.literal(id), fieldHint)
		}
		lock.setText(label(if (locked) "unlock" else "lock"))
		lock.getStyle().tooltips(
			label(
				if (!hasPattern) {
					"requires_pattern"
				} else if (locked) {
					"unlock_hint"
				} else {
					"lock_hint"
				},
			),
		)
		lock.setButtonIcon(IGuiTexture.EMPTY, locked)
		val toggle = label(if (paused) "enable" else "disable")
		enabled.setText(toggle)
		enabled.getStyle().tooltips(if (hasPattern) toggle else label("requires_pattern"))
	}

	override fun screenTick() {
		if (!current()) {
			shell.closeLocalEditor(this)
			return
		}
		refresh()
		super.screenTick()
	}

	companion object {
		const val HEIGHT = 104

		internal fun label(key: String): Component = Component.translatable("gtpm.gui.me_pattern.$key")
	}
}
