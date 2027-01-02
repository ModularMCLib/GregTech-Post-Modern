package com.modularmc.gtpm.api.gui.fancy

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.style.MachineUIStyles

import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import org.lwjgl.glfw.GLFW

import kotlin.math.roundToInt

/** 槽位窗口只拦截自身范围内的输入，普通编辑器仍遮住原页并保留物品栏交互。 */
internal class LocalEditorOverlay(private val shell: FancyMachineUIWidget, title: Component, width: Int, height: Int, val content: UIElement, val source: UIElement?) : UIElement() {
	private val area = shell.getPageBounds()
	private val frameWidth = width + 2 * INSET
	private val frameHeight = HEADER_HEIGHT + height + INSET
	private var left = ((area.width() - frameWidth) / 2).toFloat()

	// 较高的编辑器初次显示时向上浮出，给物品栏留出空间。
	private var top = minOf((area.height() - frameHeight) / 2, area.height() - frameHeight).toFloat()
	private val background = GuiTextures.BACKGROUND.copy().setColor(MachineUIStyles.windowTint())
	private val face = background.getSubTexture(2f / 16, 2f / 16, 12f / 16, 11f / 16)
	private val frame = object : UIElement() {
		override fun drawBackgroundTexture(context: IGUIContext) {
			// 与机器窗口重合时保留标题栏和侧签的连接处，拖开后再画弹窗自己的外框。
			if (left.roundToInt() == 0 && top.roundToInt() == 0 && frameWidth == area.width() && frameHeight == area.height()) {
				context.drawTexture(face, getPositionX() + 2, getPositionY() + 2, frameWidth - 4f, frameHeight - 4f)
			} else {
				context.drawTexture(background, getPositionX(), getPositionY(), frameWidth.toFloat(), frameHeight.toFloat())
			}
		}
	}

	init {
		UITemplate.setBounds(this, 0, 0, area.width(), area.height())
		setOverflowVisible(true)
		getStyle().zIndex(EDITOR_LAYER)
		stopInteractionEventsPropagation()

		UITemplate.setBounds(frame, left.roundToInt(), top.roundToInt(), frameWidth, frameHeight)
		val header = UITemplate.setBounds(UIElement(), 0, 0, frameWidth, HEADER_HEIGHT)
		val closeX = frameWidth - CLOSE_SIZE - INSET
		val heading = GTLabelElement(INSET, 0, closeX - 2 * INSET, HEADER_HEIGHT, title)
			.usePaletteTextColor().setTextAlignVertical(Vertical.CENTER)
		heading.setAllowHitTest(false)
		val close = GTButtonElement(closeX, INSET, CLOSE_SIZE, CLOSE_SIZE, GuiTextures.BUTTON) { shell.closeLocalEditor(content) }.noText().apply {
			setIcon(GuiTextures.CLOSE_ICON.getSubTexture(0.25f, 0.25f, 0.5f, 0.5f))
			getStyle().tooltips(Component.translatable("gui.done"))
		}
		header.addEventListener(UIEvents.MOUSE_DOWN) { event ->
			if (event.target === header && event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
				header.startDrag(this, null)
				event.hasHandler = true
			}
		}
		header.addEventListener(UIEvents.DRAG_SOURCE_UPDATE) { event ->
			if (event.dragHandler.getDraggingObject<Any>() === this) {
				val delta = shell.getLocalMouseNormal(event.deltaX, event.deltaY)
				moveFrame(left + delta.x, top + delta.y)
				event.hasHandler = true
			}
		}
		header.addChildren(heading, close)
		frame.addChildren(header, UITemplate.setBounds(content, INSET, HEADER_HEIGHT, width, height))
		addChild(frame)
		if (source == null) {
			moveFrame(left, top)
		} else {
			setAllowHitTest(false)
			addEventListener(UIEvents.MOUSE_DOWN, { bringToFront() }, true)
			val opened = shell.getChildren().count { it is LocalEditorOverlay }
			val x = if (opened % 2 == 0) area.width() + INSET else -frameWidth - INSET
			moveFrame(x.toFloat(), top + opened / 2 * HEADER_HEIGHT)
		}
	}

	/** 同层的绘制、点击和配方转移都按子节点顺序选择窗口，不拆下正在编辑的控件。 */
	fun bringToFront() {
		val children = shell.getChildren()
		if (children.last() === this) return
		val order = ObjectArrayList(children)
		order.remove(this)
		order.add(this)
		shell.reorderChildren(order)
	}

	private fun moveFrame(x: Float, y: Float) {
		val ui = shell.getModularUI() ?: return
		val leftEdge = -shell.getPositionX()
		val topEdge = -shell.getPositionY()
		val rightLimit = leftEdge + ui.getScreenWidth() - frameWidth
		val bottomLimit = topEdge + ui.getScreenHeight() - frameHeight
		// 窗口比屏幕大时优先保留顶部和关闭键。
		val nextLeft = x.coerceIn(minOf(leftEdge, rightLimit), rightLimit)
		val nextTop = y.coerceIn(topEdge, maxOf(topEdge, bottomLimit))
		if (nextLeft.roundToInt() != left.roundToInt()) frame.getLayout().left(nextLeft.roundToInt().toFloat())
		if (nextTop.roundToInt() != top.roundToInt()) frame.getLayout().top(nextTop.roundToInt().toFloat())
		left = nextLeft
		top = nextTop
	}

	override fun screenTick() {
		moveFrame(left, top)
		super.screenTick()
	}

	override fun onRemoved() {
		getModularUI()?.getDragHandler()?.takeIf { it.getDraggingObject<Any>() === this }?.stopDrag()
		super.onRemoved()
	}

	private companion object {
		const val CLOSE_SIZE = 12
		const val INSET = 4
		const val HEADER_HEIGHT = CLOSE_SIZE + 2 * INSET
		const val EDITOR_LAYER = 40
	}
}
