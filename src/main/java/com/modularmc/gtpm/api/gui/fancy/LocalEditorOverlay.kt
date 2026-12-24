package com.modularmc.gtpm.api.gui.fancy

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical

/** 遮住原页的交互区域，继续让玩家物品栏参与当前菜单的交互。 */
internal class LocalEditorOverlay(
	private val shell: FancyMachineUIWidget,
	title: Component,
	width: Int,
	height: Int,
	val content: UIElement,
) : UIElement() {
	private val area = shell.getPageBounds()
	private val frameWidth = width + 2 * INSET
	private val frameHeight = HEADER_HEIGHT + height + INSET
	private val preferredTop = minOf((area.height() - frameHeight) / 2, area.height() - frameHeight)
	private var placedTop = visibleTop()
	private val frame = UITemplate.setBounds(UIElement(), (area.width() - frameWidth) / 2, placedTop, frameWidth, frameHeight)

	init {
		UITemplate.setBounds(this, 0, 0, area.width(), area.height())
		UITemplate.setBackgroundTexture(this, GuiTextures.colorRect(0x48000000))
		setOverflowVisible(true)
		getStyle().zIndex(EDITOR_LAYER)
		stopInteractionEventsPropagation()

		UITemplate.setBackgroundTexture(frame, GuiTextures.BACKGROUND)
		val header = UITemplate.setBounds(UIElement(), 0, 0, frameWidth, HEADER_HEIGHT)
		UITemplate.setBackgroundTexture(header, GuiTextures.TITLE_BAR_BACKGROUND)
		val closeX = frameWidth - CLOSE_SIZE - INSET
		val heading = GTLabelElement(5, 0, closeX - 7, HEADER_HEIGHT, title)
			.usePaletteTextColor().setTextAlignVertical(Vertical.CENTER)
		val close = GTButtonElement(closeX, 1, CLOSE_SIZE, CLOSE_SIZE, GuiTextures.BUTTON) { shell.closeLocalEditor(content) }
			.setButtonIcon(GuiTextures.CLOSE_ICON, false)
		close.getStyle().tooltips(Component.translatable("gui.done"))
		header.addChildren(heading, close)
		frame.addChildren(header, UITemplate.setBounds(content, INSET, HEADER_HEIGHT, width, height))
		addChild(frame)
	}

	// 较高的编辑器可以向上浮出，尽量给物品栏留出空间。
	private fun visibleTop(): Int = maxOf(preferredTop, -shell.getPositionY().toInt())

	override fun screenTick() {
		val top = visibleTop()
		if (top != placedTop) {
			frame.getLayout().top(top.toFloat())
			placedTop = top
		}
		super.screenTick()
	}

	private companion object {
		const val HEADER_HEIGHT = 13
		const val CLOSE_SIZE = 11
		const val INSET = 2
		const val EDITOR_LAYER = 400
	}
}
