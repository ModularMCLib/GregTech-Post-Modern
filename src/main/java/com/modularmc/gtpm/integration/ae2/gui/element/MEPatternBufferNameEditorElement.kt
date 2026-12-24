package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import org.lwjgl.glfw.GLFW

@TransVariants(
	keyPrefix = "gui.gtpm.rename",
	value = [
		Variant(
			id = "desc",
			source = "Rename Pattern Buffer",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重命名样板总成")],
		), Variant(
			id = "confirm",
			source = "Save name",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "保存名称")],
		), Variant(
			id = "keys",
			source = "Enter to save, Esc to cancel",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "回车保存，Esc 取消")],
		),
	],
)
class MEPatternBufferNameEditorElement(x: Int, y: Int, private val machine: MEPatternBufferPartMachine) : UIElement() {
	var isEditing = false
		private set
	private var closeMenuOnEscape = false
	val textField: GTTextFieldElement = GTTextFieldElement(0, 0, BUTTON_X - 2, BUTTON_SIZE).setAnyString().useMachineInset()
	val toggleButton = GTButtonElement(BUTTON_X, 0, BUTTON_SIZE, BUTTON_SIZE, GuiTextures.BUTTON, ::toggleEditing)

	init {
		UITemplate.setBounds(this, x, y, WIDTH, BUTTON_SIZE)
		setAllowHitTest(false)
		with(textField) {
			getLayout().paddingHorizontal(2f).paddingVertical(0f)
			textFieldStyle { it.fontSize(9f).placeholder(Component.empty()) }
			getStyle().tooltips(Component.translatable("gui.gtpm.rename.keys"))
			setVisible(false)
			setActive(false)
			addEventListener(UIEvents.FOCUS) {
				val ui = checkNotNull(getModularUI())
				closeMenuOnEscape = ui.shouldCloseOnEsc()
				ui.shouldCloseOnEsc(false)
			}
			addEventListener(UIEvents.BLUR) { getModularUI()?.shouldCloseOnEsc(closeMenuOnEscape) }
			addEventListener(UIEvents.KEY_DOWN, ::onEditorKey, true)
		}
		refreshButton()
		addChildren(textField, toggleButton)
	}

	private fun toggleEditing(event: UIEvent) {
		if (isEditing) {
			finishEditing(true)
		} else {
			isEditing = true
			textField.setText(machine.getCustomName(), false)
			textField.setVisible(true)
			textField.setActive(true)
			textField.focus()
			refreshButton()
		}
		event.hasHandler = true
	}

	private fun onEditorKey(event: UIEvent) {
		when (event.keyCode) {
			GLFW.GLFW_KEY_ESCAPE -> finishEditing(false)
			GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> finishEditing(true)
			else -> return
		}
		event.consume()
	}

	private fun finishEditing(confirm: Boolean) {
		if (confirm) machine.rpcToServer("setMEPatternBufferName", textField.getText())
		isEditing = false
		textField.blur()
		textField.setVisible(false)
		textField.setActive(false)
		refreshButton()
	}

	private fun refreshButton() {
		toggleButton.setText(Component.literal(if (isEditing) "✔" else "✎"))
		toggleButton.getStyle().tooltips(Component.translatable(if (isEditing) "gui.gtpm.rename.confirm" else "gui.gtpm.rename.desc"))
	}

	companion object {
		const val WIDTH = 70
		const val BUTTON_SIZE = 10
		private const val BUTTON_X = WIDTH - BUTTON_SIZE
	}
}
