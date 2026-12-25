package com.modularmc.gtpm.client.gui.multiblock.selection

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTImageElement
import com.modularmc.gtpm.api.gui.texture.ItemStackTexture
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import org.lwjgl.glfw.GLFW
import java.util.function.Consumer
import kotlin.math.max
import kotlin.math.min

/** A floating menu owned by the UI root, so the 3D viewport and scrolling panels cannot clip it.  */
@TransVariants(
	keyPrefix = "gtpm.multiblock.menu",
	value = [Variant(
		id = "actions",
		source = "Actions",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "操作")]
	), Variant(
		id = "select",
		source = "Selection",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选区操作")]
	), Variant(
		id = "inspect",
		source = "Inspect alternatives",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "查看候选方块")]
	), Variant(
		id = "edit",
		source = "Edit selected blocks",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "编辑所选方块")]
	), Variant(
		id = "same",
		source = "Select same block",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选择同种方块")]
	), Variant(
		id = "all",
		source = "Select all visible",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "全选当前视图")]
	), Variant(
		id = "invert",
		source = "Invert selection",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "反选")]
	), Variant(
		id = "clear",
		source = "Clear selection",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "清空选区")]
	), Variant(
		id = "only_layer",
		source = "Show this layer",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "只看所在层")]
	), Variant(
		id = "focus",
		source = "Focus this structure",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "聚焦所属结构")]
	), Variant(
		id = "help",
		source = "Drag to select. Right-click for actions.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "左键框选，右键打开操作菜单。")]
	)]
)
class PreviewMenu : UIElement() {
    @JvmRecord
    private data class Page(val title: Component, val fill: Consumer<PreviewMenu>, val parentPage: Int)

    private class Favorite(val marked: Boolean, val hint: Component, val toggle: Runnable)

    private class Command(
        val text: Component, val block: ResourceLocation?, val current: Boolean, val submenu: Boolean,
        val run: Runnable, val favorite: Favorite? = null
    )

    private val history = ObjectArrayList<Page>()
    private val commands = ObjectArrayList<Command>()
    private val panel = UIElement()
    private var anchorX = 0
    private var anchorY = 0
    private var width = 0
    private var height = 0
    private var closeScreenOnEscape = false
    private var currentPage = 0
    private var lastPage = 0

    init {
        setDisplay(false)
        getStyle().zIndex(500)
        panel.getStyle().backgroundTexture(GuiTextures.BACKGROUND)
        addChild(panel)
        setEnforceFocus(Consumer { event: UIEvent -> close() })
        addEventListener(UIEvents.MOUSE_DOWN, UIEventListener { event: UIEvent ->
            if (event.target === this) {
                close()
                event.stopPropagation()
                event.hasHandler = true
            }
        })
        addEventListener(UIEvents.MOUSE_WHEEL, UIEventListener { event: UIEvent ->
            if (event.target !== this) {
                if (event.deltaY < 0 && currentPage < lastPage) drawPage(currentPage + 1)
                else if (event.deltaY > 0 && currentPage > 0) drawPage(currentPage - 1)
            }
            event.stopPropagation()
            event.hasHandler = true
        }, true)
        addEventListener(UIEvents.KEY_DOWN, UIEventListener { event: UIEvent ->
            if (event.keyCode == GLFW.GLFW_KEY_ESCAPE) {
                back()
                event.stopPropagation()
                event.hasHandler = true
            }
        }, true)
    }

    fun open(source: UIElement, x: Float, y: Float, title: Component, fill: Consumer<PreviewMenu>) {
        val ui = source.getModularUI()
        if (ui == null) return
        close()
        val root = ui.ui.rootElement
        val cursor = root
            .worldToLocalLayoutOffset(source.getWorldMouse(source.getContentX() + x, source.getContentY() + y))
        // The root is centered in item screens. Recipe viewers provide their own local UI dimensions.
        val left = -Math.round(root.getPositionX())
        val top = -Math.round(root.getPositionY())
        width = ui.getScreenWidth()
        height = ui.getScreenHeight()
        anchorX = Math.round(cursor.x) - left
        anchorY = Math.round(cursor.y) - top
        UITemplate.setBounds<PreviewMenu>(this, left, top, width, height)
        root.addChild(this)
        // Vanilla handles Esc before dispatching a key press to the focused widget.
        closeScreenOnEscape = ui.shouldCloseOnEsc()
        ui.shouldCloseOnEsc(false)
        setDisplay(true)
        enter(title, fill)
        focus()
    }

    fun close() {
        val root = getParent()
        if (root == null) return
        val ui = getModularUI()
        if (ui != null) ui.shouldCloseOnEsc(closeScreenOnEscape)
        setDisplay(false)
        root.removeChild(this)
        history.clear()
        commands.clear()
        panel.clearAllChildren()
    }

    fun item(label: Component, run: Runnable) {
        item(label, null, false, run)
    }

    fun item(label: Component, block: ResourceLocation?, current: Boolean, run: Runnable) {
        commands.add(Command(label, block, current, false, Runnable {
            close()
            run.run()
        }))
    }

    /** The star changes the next default without selecting the block or closing this page. */
    internal fun choice(
        label: Component, block: ResourceLocation, current: Boolean, marked: Boolean,
        hint: Component, toggle: Runnable, select: Runnable
    ) {
        commands.add(Command(label, block, current, false, Runnable {
            close()
            select.run()
        }, Favorite(marked, hint, toggle)))
    }

    fun toggle(label: Component, enabled: Boolean, run: Runnable) {
        item(
            MultiblockWidgets.text("toggle", label, MultiblockWidgets.text(if (enabled) "on" else "off")),
            null,
            enabled,
            run
        )
    }

    fun more(label: Component, fill: Consumer<PreviewMenu>) {
        commands.add(Command(label, null, false, true, Runnable { enter(label, fill) }))
    }

    private fun enter(title: Component, fill: Consumer<PreviewMenu>) {
        history.push(Page(title, fill, currentPage))
        populate(0)
    }

    private fun back() {
        if (history.size < 2) close()
        else populate(history.pop().parentPage)
    }

    private fun populate(page: Int) {
        commands.clear()
        history.top().fill.accept(this)
        drawPage(page)
    }

    private fun drawPage(page: Int) {
        panel.clearAllChildren()
        val font = Minecraft.getInstance().font
        var span = max(
            104,
            font.width(history.top().title) + MultiblockLayout.STEP + 3 * MultiblockLayout.GAP
        )
        for (entry in commands) {
            val iconWidth = if (entry.block != null || entry.submenu) 2 * MultiblockLayout.STEP else 0
            val extra = if (entry.favorite != null) MultiblockLayout.STEP else 0
            span = max(span, font.width(entry.text) + 4 * MultiblockLayout.GAP + iconWidth + extra)
        }
        span = min(span, width - 2 * MultiblockLayout.GAP)
        var capacity = max(2, (height - 3 * MultiblockLayout.GAP) / MultiblockLayout.STEP - 1)
        val paged = commands.size > capacity
        // Keep the panel and its navigation buttons still when the final page is shorter.
        if (paged) {
            val pages = Math.ceilDiv(commands.size, capacity - 1)
            capacity = Math.ceilDiv(commands.size, pages)
        }
        lastPage = if (paged) (commands.size - 1) / capacity else 0
        currentPage = Math.clamp(page.toLong(), 0, lastPage)
        val start = currentPage * capacity
        val end = min(start + capacity, commands.size)
        val size: Int =
            (if (paged) capacity + 2 else end + 1) * MultiblockLayout.STEP + MultiblockLayout.GAP
        UITemplate.setBounds<UIElement>(panel, place(anchorX, span, width), place(anchorY, size, height), span, size)
        val inner: Int = span - 2 * MultiblockLayout.GAP
        val title = MultiblockWidgets.label(
            MultiblockLayout.GAP + 2,
            MultiblockLayout.GAP + 3,
            inner - MultiblockLayout.STEP - 2,
            history.top().title
        )
        title.setAllowHitTest(false)
        panel.addChild(title)
        val back = MultiblockWidgets.action(
            span - MultiblockLayout.STEP,
            MultiblockLayout.GAP,
            MultiblockLayout.ROW,
            Component.empty(),
            Runnable { this.back() })
        back.getStyle().tooltips(*arrayOfNulls<String>(0))
        panel.addChild(
            MultiblockWidgets.icon(
                back,
                if (history.size > 1) GuiTextures.BUTTON_LEFT else GuiTextures.CLOSE_ICON
            )
        )
        var y: Int = MultiblockLayout.GAP + MultiblockLayout.STEP
        var i = start
        while (i < end) {
            val entry = commands.get(i)
            val favorite = entry.favorite
            val rowWidth = if (favorite == null) inner else inner - MultiblockLayout.STEP
            if (favorite != null) {
                val star = row(span - MultiblockLayout.STEP, y, MultiblockLayout.ROW,
                    Component.literal(if (favorite.marked) "★" else "☆")) {
                    favorite.toggle.run()
                    populate(currentPage)
                }
                MultiblockWidgets.selected(star, favorite.marked)
                star.style.tooltips(favorite.hint, entry.text)
            }
            val button = row(MultiblockLayout.GAP, y, rowWidth, entry.text, entry.run)
            if (entry.current) MultiblockWidgets.selected(button, true)
            if (entry.submenu) {
                button.getLayout().paddingHorizontal(MultiblockLayout.ROW.toFloat())
                val arrow = GTImageElement(
                    inner - MultiblockLayout.ROW,
                    2,
                    MultiblockLayout.ROW - 4,
                    MultiblockLayout.ROW - 4,
                    GuiTextures.BUTTON_RIGHT
                )
                arrow.setAllowHitTest(false)
                button.addChild(arrow)
            } else if (entry.block != null) {
                val block = BuiltInRegistries.BLOCK.get(entry.block)
                button.getLayout().paddingLeft(MultiblockLayout.STEP.toFloat())
                    .paddingRight(MultiblockLayout.STEP.toFloat())
                button.textStyle(Consumer { style: TextElement.TextStyle -> style.textAlignHorizontal(Horizontal.LEFT) })
                button.getStyle().tooltips(block.getName(), Component.literal(entry.block.toString()))
                val item = GTImageElement(
                    1, 1, MultiblockLayout.ROW - 2, MultiblockLayout.ROW - 2,
                    ItemStackTexture(block.asItem().getDefaultInstance())
                )
                item.setAllowHitTest(false)
                button.addChild(item)
                if (entry.current) {
                    val check = GTImageElement(
                        rowWidth - MultiblockLayout.ROW,
                        1,
                        MultiblockLayout.ROW - 2,
                        MultiblockLayout.ROW - 2,
                        GuiTextures.BUTTON_CHECK
                    )
                    check.setAllowHitTest(false)
                    button.addChild(check)
                }
            }
            i++
            y += MultiblockLayout.STEP
        }
        if (paged) {
            val bottom: Int = size - MultiblockLayout.STEP
            val previous = row(
                MultiblockLayout.GAP,
                bottom,
                MultiblockLayout.ROW,
                Component.empty(),
                Runnable { drawPage(currentPage - 1) })
            val next = row(
                span - MultiblockLayout.STEP,
                bottom,
                MultiblockLayout.ROW,
                Component.empty(),
                Runnable { drawPage(currentPage + 1) })
            MultiblockWidgets.icon(previous, GuiTextures.BUTTON_LEFT).setActive(currentPage > 0)
            MultiblockWidgets.icon(next, GuiTextures.BUTTON_RIGHT).setActive(currentPage < lastPage)
            val counter = MultiblockWidgets.label(
                MultiblockLayout.GAP + MultiblockLayout.STEP,
                bottom + 3,
                inner - MultiblockLayout.STEP * 2,
                Component.literal((currentPage + 1).toString() + " / " + (lastPage + 1))
            )
            counter.textStyle(Consumer { style: TextElement.TextStyle -> style.textAlignHorizontal(Horizontal.CENTER) })
            counter.setAllowHitTest(false)
            panel.addChild(counter)
        }
    }

    private fun row(x: Int, y: Int, span: Int, label: Component, command: Runnable): GTButtonElement {
        val button = MultiblockWidgets.action(x, y, span, label, command)
        if (Minecraft.getInstance().font.width(label) + 10 <= span) button.getStyle().tooltips(*arrayOfNulls<String>(0))
        panel.addChild(button)
        return button
    }

    companion object {
        @JvmStatic
        fun text(key: String): Component {
            return Component.translatable("gtpm.multiblock.menu." + key)
        }

        private fun place(cursor: Int, size: Int, extent: Int): Int {
            val start: Int =
                if (cursor + size + 2 * MultiblockLayout.GAP <= extent) cursor + MultiblockLayout.GAP else cursor - size - MultiblockLayout.GAP
            return Math.clamp(
                start.toLong(),
                MultiblockLayout.GAP,
                max(MultiblockLayout.GAP, extent - size - MultiblockLayout.GAP)
            )
        }
    }
}
