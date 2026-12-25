package com.modularmc.gtpm.client.gui.multiblock

import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement
import com.lowdragmc.lowdraglib2.math.Size
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import java.util.function.Consumer
import kotlin.math.min

/** Logical GUI pixels shared by the recipe viewer, building terminal and structure exporter.  */
@JvmRecord
data class MultiblockLayout(val width: Int, val height: Int, val expanded: Boolean, val sidebar: Int) {
    fun inset(): Int {
        return if (expanded && width >= 320 && height >= HEIGHT) 8 else GAP
    }

    fun top(): Int {
        return inset() + STEP
    }

    fun right(): Int {
        return width - inset()
    }

    fun sideX(): Int {
        return right() - sidebar
    }

    fun contentHeight(): Int {
        return height - top() - inset()
    }

    fun previewWidth(): Int {
        return sideX() - GAP - inset()
    }

    fun previewWidth(parameters: Boolean): Int {
        return if (parameters) previewWidth() else right() - inset()
    }

    fun placePreview(preview: ClientMultiblockPreviewElement, parameters: Boolean, footer: Int) {
        preview.setFullscreen(expanded)
        preview.getLayout().left(inset().toFloat()).top(top().toFloat())
        preview.resize(previewWidth(parameters), contentHeight() - footer)
    }

    fun placePage(main: UIElement, preview: ClientMultiblockPreviewElement, parameters: Boolean, footer: Int) {
        UITemplate.setBounds<UIElement>(main, 0, 0, width, height)
        main.getStyle().backgroundTexture(GuiTextures.BACKGROUND)
        placePreview(preview, parameters, footer)
    }

    fun placeHeader(
        title: GTLabelElement, edit: GTButtonElement, parameters: GTButtonElement,
        fullscreen: GTButtonElement, recipe: Boolean, opened: Boolean, hasChoices: Boolean
    ) {
        // Both recipe viewers can put a native button at the top-right of the recipe.
        val end = right() - (if (recipe && !expanded) STEP else 0)
        val settingsX: Int = end - 40 - GAP - 44
        val start = settingsX - (if (hasChoices) 60 + GAP else 0)
        title.getLayout().left((inset() + 2).toFloat()).top((inset() + 3).toFloat())
            .width((start - inset() - 2 - GAP).toFloat())
        title.textStyle(Consumer { style: TextElement.TextStyle ->
            style.textColor(MultiblockWidgets.ink()).textShadow(false)
        })
        UITemplate.setBounds<GTButtonElement>(edit, start, inset(), 60, ROW)
        UITemplate.setBounds<GTButtonElement>(parameters, settingsX, inset(), 44, ROW)
        MultiblockWidgets.parameterButton(parameters, opened)
        UITemplate.setBounds<GTButtonElement>(fullscreen, end - 40, inset(), 40, ROW)
    }

    companion object {
        const val WIDTH: Int = 300
        const val HEIGHT: Int = 200
        const val GAP: Int = 4
        const val ROW: Int = 16
        const val STEP: Int = ROW + GAP
        @JvmField
        val COMPACT: MultiblockLayout = fit(Size.of(WIDTH, HEIGHT), false)

        @JvmStatic
        fun fit(screen: Size, expanded: Boolean): MultiblockLayout {
            val width = if (expanded) screen.getWidth() else min(WIDTH, screen.getWidth())
            val height = if (expanded) screen.getHeight() else min(HEIGHT, screen.getHeight())
            return MultiblockLayout(
                width,
                height,
                expanded,
                if (expanded) Math.clamp((width / 3).toLong(), 104, 144) else 104
            )
        }
    }
}
