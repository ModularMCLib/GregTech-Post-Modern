package com.modularmc.gtpm.client.gui.multiblock.selection

import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.multiblock.MultiblockBlockInfo
import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import net.minecraft.network.chat.Component
import net.minecraft.world.level.block.Blocks

/** Isolate a scan's voids for picking. The glass markers only exist in the client preview level.  */
@TransVariants(
	keyPrefix = "gtpm.multiblock.spaces",
	value = [Variant(
		id = "show",
		source = "Voids",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "空位")]
	), Variant(
		id = "hide",
		source = "Solid",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "实体")]
	), Variant(
		id = "hint",
		source = "Isolate empty cells for selection. White accepts anything. Blue requires air.",
		translations = [Translation(
			locale = MinecraftLocale.ZH_CN,
			text = "单独显示空位，可分层框选。白色为任意，蓝色为必须空气。"
		)]
	), Variant(
		id = "legend",
		source = "White · Any %s     Blue · Air %s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "白 · 任意 %s    蓝 · 必须空气 %s")]
	), Variant(
		id = "open",
		source = "Show empty cells",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "显示空位")]
	), Variant(
		id = "close",
		source = "Show blocks",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "返回实体视图")]
	), Variant(
		id = "same",
		source = "Select same void rule",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选择相同空位规则")]
	)]
)
class SpaceView(private val preview: ClientMultiblockPreviewElement, private var source: StructurePreview) {
    private val toggle = MultiblockWidgets.action(82, 4, 28, textFor("show"), Runnable { this.toggle() })
    private val legend: GTLabelElement =
        MultiblockWidgets.label(0, 0, 1, Component.empty()).setFontSize(8f).setTextColor(-0x1)
            .setTextShadow(true)
    private var spaces: StructurePreview? = null
    private var shortcut: GTButtonElement? = null
    private var active = false
    private val caption get() = textFor(if (active) "close" else "open")
    private var links: TemplateLinks = TemplateLinks.EMPTY

    init {
        toggle.setDisplay(false)
        legend.setDisplay(false)
        preview.addChildren(toggle, legend)
    }

    fun resize(width: Int, height: Int) {
        UITemplate.setBounds(legend, 7, height - 17, width - 14, 10)
        // A scan contains one structure, so its hidden focus control leaves room next to the layer controls.
        UITemplate.setBounds(toggle, 80, 4, (width - 150).coerceIn(22, 28), 16)
    }

    fun show(resolved: StructurePreview, scanning: Boolean, links: TemplateLinks) {
        if (source === resolved && this.links == links) return
        this.links = links
        source = resolved
        spaces = null
        if (scanning) {
            var any = 0
            val cells = ObjectArrayList<StructurePreview.Cell>()
            for (cell in resolved.cells) {
                if (!cell.renderState().isAir()) continue
                cells.add(cell)
                if (unrestricted(cell)) any++
            }
            if (!cells.isEmpty()) {
                spaces = StructurePreview(
                    resolved.definitionId, resolved.fingerprint, false,
                    resolved.structures,
                    cells, ObjectList.of<StructurePreview.Material>()
                )
                val counts: Component = textFor("legend", any, cells.size - any)
                legend.setValue(counts)
                legend.getStyle().tooltips(counts, textFor("hint"))
                toggle.getStyle().tooltips(textFor("hint"), counts)
            }
        }
        toggle.setDisplay(spaces != null)
        display(if (active) spaces else null)
    }

    fun addShortcut(options: MultiblockOptions) {
        shortcut = if (spaces == null) null else options.row(caption, ::toggle).also {
            it.style.tooltips(textFor("hint"))
        }
    }

    fun actions(menu: PreviewMenu) {
        if (spaces != null && toggle.isActive) menu.item(caption, ::toggle)
    }

    private fun toggle() {
        display(if (active) null else spaces)
    }

    private fun display(markers: StructurePreview?) {
        active = markers != null
        toggle.setText(textFor(if (active) "hide" else "show"))
        shortcut?.setText(caption)
        MultiblockWidgets.selected(toggle, active)
        legend.setDisplay(active)
        preview.setPreview(if (markers != null) markers else source, active, links)
    }

    companion object {
        private val ANY = MultiblockBlockInfo(Blocks.WHITE_STAINED_GLASS)
        private val AIR = MultiblockBlockInfo(Blocks.LIGHT_BLUE_STAINED_GLASS)

        @JvmStatic
        fun unrestricted(cell: StructurePreview.Cell): Boolean {
            return cell.representative().action == CellAction.IGNORE_ANY
        }

        @JvmStatic
        fun marker(cell: StructurePreview.Cell): MultiblockBlockInfo {
            return if (unrestricted(cell)) ANY else AIR
        }

        @JvmStatic
        fun labelFor(cell: StructurePreview.Cell): Component {
            return Component.translatable(if (unrestricted(cell)) "gtpm.multiblock.editor.any" else "gtpm.multiblock.editor.air")
        }

        @JvmStatic
        fun textFor(key: String, vararg args: Any): Component {
            return Component.translatable("gtpm.multiblock.spaces." + key, *args)
        }
    }
}
