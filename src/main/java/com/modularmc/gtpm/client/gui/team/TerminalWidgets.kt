package com.modularmc.gtpm.client.gui.team

import com.modularmc.gtpm.api.GTValues.HV
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement
import com.modularmc.gtpm.api.gui.style.MachineUIStyles
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture
import com.modularmc.gtpm.api.gui.texture.GuiTextureGroup
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture
import com.modularmc.gtpm.api.gui.texture.ResourceTexture
import com.modularmc.gtpm.common.data.GTItems
import com.modularmc.gtpm.common.data.GTMachines
import com.modularmc.gtpm.common.team.terminal.Row
import com.modularmc.gtpm.common.team.terminal.RowType
import com.modularmc.gtpm.common.team.terminal.TerminalTab
import com.modularmc.gtpm.common.team.terminal.TerminalText
import com.modularmc.gtpm.common.team.uuidOrNull

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Items

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import org.lwjgl.glfw.GLFW

import java.util.UUID
import kotlin.math.roundToInt

internal object Ink {
	val dark get() = MachineUIStyles.palette().dark()
	val text get() = MachineUIStyles.palette().textColor()
	val muted get() = if (dark) 0xFFC0C8D0.toInt() else 0xFF4F5256.toInt()
	val blue get() = if (dark) 0xFF82D3FB.toInt() else 0xFF0B568D.toInt()
	val green get() = if (dark) 0xFF94DC72.toInt() else 0xFF215E22.toInt()
	val gold get() = if (dark) 0xFFFFCA6A.toInt() else 0xFF784109.toInt()
	val red get() = if (dark) 0xFFFF9288.toInt() else 0xFF912A24.toInt()
	val panel get() = if (dark) 0xFF29313A.toInt() else 0xFFBDBDBD.toInt()
	val raised get() = if (dark) 0xFF404954.toInt() else 0xFFD3D3D3.toInt()
	val selected get() = if (dark) 0xFF24506A.toInt() else 0xFFACCCE0.toInt()
	val line get() = if (dark) 0xFF171E26.toInt() else 0xFF898989.toInt()
}

internal fun UIElement.box(x: Int, y: Int, w: Int, h: Int, texture: IGuiTexture? = null): UIElement {
	val child = UITemplate.setBounds(UIElement(), x, y, w, h)
	if (texture != null) UITemplate.setBackgroundTexture(child, texture)
	addChild(child)
	return child
}

internal fun UIElement.image(x: Int, y: Int, w: Int, h: Int, texture: IGuiTexture) = GTImageElement(x, y, w, h, texture).also(::addChild)

internal fun UIElement.fill(x: Int, y: Int, w: Int, h: Int, color: Int) = image(x, y, w, h, ColorRectTexture(color))

internal fun textWidth(caption: Component, size: Int = 8) = Math.ceilDiv(Minecraft.getInstance().font.width(caption) * size, 9)

internal fun UIElement.label(x: Int, y: Int, w: Int, h: Int, caption: Component, color: Int = Ink.text, size: Int = 8, align: Horizontal = Horizontal.LEFT): GTLabelElement {
	val font = Minecraft.getInstance().font
	val available = w * 9 / size
	val overflow = font.width(caption) > available
	val text = if (overflow) {
		Component.literal(font.plainSubstrByWidth(caption.string, (available - font.width("…")).coerceAtLeast(0)) + "…")
	} else {
		caption
	}
	return GTLabelElement(x, y, w, h, text).apply {
		setFontSize(size.toFloat())
		setTextAlignHorizontal(align).setTextAlignVertical(Vertical.CENTER).setTextWrap(TextWrap.HIDE)
		setTextColor(color).setTextShadow(false)
		if (overflow) style.tooltips(caption)
		this@label.addChild(this)
	}
}

internal fun UIElement.button(x: Int, y: Int, w: Int, h: Int, caption: Component, selected: Boolean = false, enabled: Boolean = true, click: () -> Unit): GTButtonElement {
	val control = GTButtonElement(x, y, w, h)
	val font = Minecraft.getInstance().font
	val textWidth = font.width(caption)
	val size = if (textWidth * 8 <= (w - 6) * 9) 8 else 7
	val usable = (w - 6) * 9 / size
	val displayed = if (textWidth > usable) {
		control.style.tooltips(caption)
		Component.literal(font.plainSubstrByWidth(caption.string, (usable - font.width("…")).coerceAtLeast(0)) + "…")
	} else {
		caption
	}
	control.setButtonIcon(IGuiTexture.EMPTY, selected)
	control.setText(displayed)
	control.textStyle {
		it.textColor(
			if (!enabled) {
				Ink.muted
			} else if (selected) {
				-1
			} else {
				Ink.text
			},
		).textShadow(false).fontSize(size.toFloat())
	}
	control.layout.paddingHorizontal(1f).paddingTop(if (selected) 4f else 0f).paddingBottom(if (selected) 0f else 2f)
	control.setActive(enabled)
	control.setOnClick { click() }
	addChild(control)
	return control
}

internal fun UIElement.field(x: Int, y: Int, w: Int, initial: String, placeholder: Component, changed: (String) -> Unit, submit: () -> Unit): GTTextFieldElement {
	val field = GTTextFieldElement(x, y, w, 16).useMachineInset().setAnyString()
	field.layout.paddingHorizontal(4f).paddingTop(3f)
	field.textFieldStyle { it.placeholder(placeholder.copy().withColor(Ink.muted)).fontSize(9f).textShadow(false) }
	field.setText(initial, false)
	field.setTextResponder(changed)
	field.addEventListener(UIEvents.KEY_DOWN, { event ->
		if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
			event.hasHandler = true
			event.stopImmediatePropagation()
			submit()
		}
	}, true)
	addChild(field)
	return field
}

internal fun UIElement.lineButton(x: Int, y: Int, w: Int, h: Int, selected: Boolean, click: () -> Unit): GTButtonElement {
	val button = GTButtonElement(x, y, w, h)
	button.noText()
	button.layout.paddingAll(0f)
	val base = ColorRectTexture(if (selected) Ink.selected else Ink.panel)
	button.setButtonTextures(base, ColorRectTexture(if (selected) Ink.selected else Ink.raised), ColorRectTexture(Ink.selected))
	button.setOnClick { click() }
	addChild(button)
	button.fill(0, h - 1, w, 1, if (selected) Ink.blue else Ink.line)
	if (selected) {
		button.fill(0, 0, 2, h - 1, Ink.blue)
		button.fill(2, 0, w - 2, 1, Ink.blue)
		button.fill(w - 1, 1, 1, h - 2, Ink.blue)
	}
	return button
}

internal fun scrollRange(first: Int, visible: Int, count: Int) = TerminalText.SCROLL(first + 1, minOf(count, first + visible), count)

/** Only the body scrolls. The surrounding dialog owns its header, search and actions. */
internal fun UIElement.scrollRows(id: String, x: Int, y: Int, width: Int, step: Int, visible: Int, count: Int, first: Int = 0, moved: (Int) -> Unit = {}): UIElement {
	val height = step * visible
	if (count <= visible) return box(x, y, width, height)
	val list = GTScrollerViewElement(x, y, width, height)
	list.setId(id)
	list.scrollerStyle {
		it.mode(ScrollerMode.VERTICAL).verticalScrollDisplay(ScrollDisplay.NEVER).horizontalScrollDisplay(ScrollDisplay.NEVER)
			.scrollerViewStyle(0f).minScrollPixel(step.toFloat()).maxScrollPixel(step.toFloat())
	}
	list.viewPort.layout.paddingAll(0f)
	list.viewPort.style.backgroundTexture(IGuiTexture.EMPTY)
	list.viewPort.addEventListener(UIEvents.MOUSE_WHEEL) { it.hasHandler = true }
	list.viewContainer.layout.height((count * step).toFloat()).flexShrink(0f)
	val limit = count - visible
	list.verticalScroller.setValue(first.coerceIn(0, limit).toFloat() / limit)
	list.verticalScroller.setOnValueChanged { moved((it * limit).roundToInt()) }
	addChild(list)
	return list.viewContainer
}

private fun portrait(id: UUID): IGuiTexture {
	val skin = Minecraft.getInstance().connection?.getPlayerInfo(id)?.skin ?: DefaultPlayerSkin.get(id)
	val texture = ResourceTexture(skin.texture())
	// Keep face and hat in the same LDLib render batch as the row background.
	return GuiTextureGroup(texture.getSubTexture(1 / 8f, 1 / 8f, 1 / 8f, 1 / 8f), texture.getSubTexture(5 / 8f, 1 / 8f, 1 / 8f, 1 / 8f))
}

internal fun UIElement.head(x: Int, y: Int, size: Int, id: UUID) = image(x, y, size, size, portrait(id))

internal fun pageIcon(tab: String): IGuiTexture = when (tab) {
	TerminalTab.TEAMS -> GuiTextures.GREGTECH_LOGO
	TerminalTab.PEOPLE -> portrait(Minecraft.getInstance().user.profileId)
	TerminalTab.TREE -> ResourceTexture("gtpm:textures/item/hv_conveyor_module.png")
	TerminalTab.ROLES -> GuiTextures.BUTTON_LOCK
	TerminalTab.ASSETS -> ItemStackTexture(GTMachines.ELECTRIC_FURNACE[HV].asStack())
	TerminalTab.APPROVAL -> GuiTextures.buttonState(GuiTextures.BUTTON_STRUCTURE_CHECK, false)
	TerminalTab.AUDIT -> ItemStackTexture(GTItems.PORTABLE_SCANNER.asStack())
	TerminalTab.EXTERNAL -> ItemStackTexture(GTItems.TOOL_DATA_STICK.asStack())
	TerminalTab.ARCHIVE -> ItemStackTexture(Items.CHEST)
	TerminalTab.RELATIONS -> ItemStackTexture(GTItems.FIELD_GENERATOR_EV.asStack())
	TerminalTab.RESEARCH -> ResourceTexture("gtpm:textures/item/quantum_processor.png")
	TerminalTab.OVERVIEW -> ItemStackTexture(GTItems.TERMINAL.asStack())
	else -> ResourceTexture("gtpm:textures/item/advanced_integrated_circuit.png")
}

internal fun UIElement.rowIcon(row: Row, tab: String, x: Int, y: Int, size: Int) {
	if (row.type == RowType.MEMBER || row.type == RowType.INVITATION) {
		row.icon.uuidOrNull()?.let {
			head(x, y, size, it)
			return
		}
	}
	val texture = when (row.type) {
		RowType.OFFER, RowType.MACHINE -> machineIcon(row.icon)

		RowType.LINK -> pageIcon(row.key)

		RowType.REQUEST -> when (row.icon) {
			"offer", "archive", "dispose" -> pageIcon(TerminalTab.ASSETS)
			"grant", "appoint", "role" -> pageIcon(TerminalTab.ROLES)
			"research" -> pageIcon(TerminalTab.RESEARCH)
			else -> pageIcon(tab)
		}

		else -> pageIcon(tab)
	}
	image(x, y, size, size, texture)
}

internal fun machineIcon(description: String): IGuiTexture {
	val path = description.removePrefix("block.").replaceFirst('.', ':')
	val item = ResourceLocation.tryParse(path)?.let { BuiltInRegistries.ITEM.get(it) }
	return if (item == null || item == Items.AIR) pageIcon(TerminalTab.ASSETS) else ItemStackTexture(item)
}
