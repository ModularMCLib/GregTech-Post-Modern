package com.modularmc.gtpm.client.gui.multiblock

import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.style.MachineUIStyles
import com.modularmc.gtpm.api.gui.style.UIPalette
import com.modularmc.gtpm.api.gui.style.UIStyle
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

import com.lowdragmc.lowdraglib2.gui.ui.Style
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin
import com.lowdragmc.lowdraglib2.gui.ui.styletemplate.OreSprites
import dev.vfyjxf.taffy.style.TaffyPosition

import java.util.function.BiConsumer
import java.util.function.Consumer

/** Shared typography and hit targets for multiblock screens.  */
@TransPrefix(valuePrefix = "gtpm.multiblock.configuration")
object MultiblockWidgets {
	@JvmStatic
	fun ink(): Int = MachineUIStyles.palette().textColor

	@JvmStatic
	fun success(): Int = if (MachineUIStyles.palette().dark) -0x6c147b else -0xdba2eb

	@JvmStatic
	fun danger(): Int = if (MachineUIStyles.palette().dark) -0x6c78 else -0x67dae0

	@JvmStatic
	fun button(x: Int, y: Int, width: Int, text: Component): GTButtonElement {
		val button = object : GTButtonElement(x, y, width, MultiblockLayout.ROW) {
			override fun drawChildren(context: GUIContext) {
				// Move the label and any item icon with the bevel. Keep the hit target fixed.
				context.pose.pushPose()
				context.pose.translate(0f, faceOffset().toFloat(), 0f)
				super.drawChildren(context)
				context.pose.popPose()
			}
		}
		button.setText(text)
		button.getLayout().paddingAll(0f)
		button.text.getLayout().widthPercent(100f).heightPercent(100f).marginAll(0f).minWidth(0f)
		button.textStyle(
			Consumer { style: TextElement.TextStyle ->
				style.adaptiveWidth(false).adaptiveHeight(false).fontSize(8f)
					.textAlignHorizontal(Horizontal.CENTER).textAlignVertical(Vertical.CENTER)
					.textColor(ink()).textShadow(false).textWrap(TextWrap.HIDE)
			},
		)
		button.getStyle().tooltips(text)
		return button
	}

	@JvmStatic
	fun action(x: Int, y: Int, width: Int, text: Component, action: Runnable): GTButtonElement = button(x, y, width, text).setOnClick(
		UIEventListener { event: UIEvent ->
			event.stopPropagation()
			action.run()
		},
	)

	@JvmStatic
	fun selected(button: GTButtonElement, selected: Boolean) {
		button.setButtonIcon(IGuiTexture.EMPTY, selected)
		button.textStyle { it.textColor(if (selected) -1 else ink()).textShadow(selected) }
	}

	@JvmStatic
	fun parameterButton(button: GTButtonElement, open: Boolean) {
		val caption = text(if (open) "collapse" else "parameters")
		button.setText(caption)
		button.getStyle().tooltips(caption, Component.translatable("gtpm.multiblock.menu.help"))
		selected(button, open)
	}

	@JvmStatic
	fun primary(button: GTButtonElement, destructive: Boolean, enabled: Boolean = true) {
		button.setActive(enabled)
		val up = when {
			!enabled -> OreSprites.BTN_DISABLED
			destructive -> OreSprites.BTN_DEFAULT_RED
			else -> OreSprites.BTN_DEFAULT_GREEN
		}
		val down = if (destructive) OreSprites.BTN_PRESSED_RED else OreSprites.BTN_PRESSED_GREEN
		Style.pipeline<Button.ButtonStyle>(
			StyleOrigin.USER,
			button.getButtonStyle(),
			Consumer { style: Button.ButtonStyle ->
				style
					.baseTexture(up).hoverTexture(up).pressedTexture(down)
			},
		)
		button.textStyle(Consumer { style: TextElement.TextStyle -> style.textColor(-1).textShadow(true) })
	}

	@JvmStatic
	fun icon(button: GTButtonElement, icon: IGuiTexture): GTButtonElement = button.noText().setButtonIcon(icon, false)

	/** Display a local stack with native tooltips, leaving selection to the enclosing row. */
	internal fun itemIcon(stack: ItemStack, x: Int = 0, y: Int = 0, inset: Int = 0): GTItemSlotElement {
		val slot = object : GTItemSlotElement() {
			override fun onMouseDown(event: UIEvent) {
				if (event.button != 0 || parent !is GTButtonElement) super.onMouseDown(event)
			}
		}
		UITemplate.setBounds(slot, x, y, MultiblockLayout.ROW, MultiblockLayout.ROW)
		slot.layout.paddingAll(inset.toFloat())
		slot.setBackgroundTexture(IGuiTexture.EMPTY)
		slot.slotStyle { it.hoverOverlay(IGuiTexture.EMPTY).showItemTooltips(true) }
		slot.setItem(stack, false)
		return slot
	}

	@field:Trans(source = "%s: %s", translations = [Translation(MinecraftLocale.ZH_CN, "%s：%s")])
	private const val TOGGLE = "toggle"

	@field:Trans(source = "ON", translations = [Translation(MinecraftLocale.ZH_CN, "开")])
	private const val ON = "on"

	@field:Trans(source = "OFF", translations = [Translation(MinecraftLocale.ZH_CN, "关")])
	private const val OFF = "off"

	@JvmStatic
	fun lever(x: Int, y: Int, width: Int, name: Component, enabled: Boolean, click: Runnable): GTButtonElement {
		val control = action(x, y, width, name, click)
		control.setButtonTexture(IGuiTexture.EMPTY)
		control.textStyle(Consumer { style: TextElement.TextStyle -> style.textAlignHorizontal(Horizontal.LEFT) })
		val trackWidth = 24
		val trackHeight = 14
		val transparentTop = 4
		val height = trackHeight - transparentTop
		control.getLayout().paddingRight((trackWidth + MultiblockLayout.GAP).toFloat())
		control.getStyle().tooltips(text(TOGGLE, name, text(if (enabled) ON else OFF)))
		val track = UIElement()
		// Center the visible track in the row. The atlas includes transparent rows above it.
		track.getLayout().positionType(TaffyPosition.ABSOLUTE).right(0f)
			.top(((MultiblockLayout.ROW - height) / 2 - transparentTop).toFloat())
			.width(trackWidth.toFloat()).height(trackHeight.toFloat())
		track.style.backgroundTexture(if (enabled) OreSprites.SWITCH_ON else OreSprites.SWITCH_OFF)
		track.setAllowHitTest(false)
		val thumb = UIElement()
		UITemplate.setBounds(thumb, if (enabled) trackWidth - height else 0, transparentTop, height, height)
		thumb.style.backgroundTexture(if (enabled) OreSprites.BTN_PRESSED_SMALL else OreSprites.BTN_DEFAULT_SMALL)
		thumb.setAllowHitTest(false)
		track.addChild(thumb)
		control.addChild(track)
		return control
	}

	@JvmStatic
	fun label(x: Int, y: Int, width: Int, text: Component): GTLabelElement {
		val label = GTLabelElement(x, y, width, 10, text)
		label.textStyle(
			Consumer { style: TextElement.TextStyle ->
				style.adaptiveWidth(false).adaptiveHeight(false).fontSize(9f)
					.textAlignHorizontal(Horizontal.LEFT).textAlignVertical(Vertical.CENTER)
					.textColor(ink()).textShadow(false).textWrap(TextWrap.HIDE)
			},
		)
		label.getStyle().tooltips(text)
		return label
	}

	@JvmStatic
	fun styleInput(input: GTTextFieldElement) {
		input.getLayout().paddingHorizontal(5f).paddingVertical(2f)
		MachineUIStyles.withStyle(
			BiConsumer { style: UIStyle, palette: UIPalette ->
				input.textFieldStyle(
					Consumer { field: TextField.TextFieldStyle ->
						field.fontSize(8f).textColor(-1).cursorColor(-1).textShadow(true)
							.focusOverlay(IGuiTexture.EMPTY)
					},
				)
				input.getStyle().backgroundTexture(style.fieldBackground(palette))
			},
		)
	}

	@JvmStatic
	fun text(key: String, vararg arguments: Any): Component = Component.translatable("gtpm.multiblock.configuration." + key, *arguments)

	@field:Trans(source = "Main structure", translations = [Translation(MinecraftLocale.ZH_CN, "主体结构")])
	private const val MAIN = "main"

	@JvmStatic
	fun displayName(name: String): Component = if (name == MultiblockControllerMachine.DEFAULT_STRUCTURE) text(MAIN) else Component.translatable(name)
}
