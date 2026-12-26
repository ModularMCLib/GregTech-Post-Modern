package com.modularmc.gtpm.client.gui.multiblock.export

import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.ink
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.primary
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.selected
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.success
import com.modularmc.gtpm.data.pattern.StructureDefinitionType
import com.modularmc.gtpm.data.pattern.StructurePatternKey

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

import com.lowdragmc.lowdraglib2.gui.ui.UIElement

import java.nio.file.Path

/** Keep the chosen encoding, file destination and write action in view while the scene is expanded. */
internal class ExportBar(write: Runnable) : UIElement() {
	private val json = action(
		0,
		0,
		40,
		Component.literal("JSON"),
		Runnable { choose(StructureDefinitionType.JSON) },
	)

	@field:Trans(key = "gtpm.multiblock.export.binary", source = "Binary", translations = [Translation(MinecraftLocale.ZH_CN, "二进制")])
	private val binary = action(
		0,
		0,
		48,
		StructureExportPage.tr("binary"),
		Runnable { choose(StructureDefinitionType.BINARY_ZSTD) },
	)

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.export",
		value = [
			Variant("saving", "Saving…", [Translation(MinecraftLocale.ZH_CN, "正在写入…")]),
			Variant("saved", "Saved %s file(s)", [Translation(MinecraftLocale.ZH_CN, "已保存 %s 个文件")]),
			Variant("path", "Path inside the export folder", [Translation(MinecraftLocale.ZH_CN, "导出目录下的相对路径")]),
		],
	)
	private val status: GTLabelElement = label(0, 0, 180, Component.empty()).setFontSize(8f)

	@field:Trans(key = "gtpm.multiblock.export.folder", source = "Folder", translations = [Translation(MinecraftLocale.ZH_CN, "打开目录")])
	private val folder = action(0, 0, 56, StructureExportPage.tr("folder"), Runnable { this.openFolder() })

	@field:Trans(key = "gtpm.multiblock.export.write", source = "Export", translations = [Translation(MinecraftLocale.ZH_CN, "导出")])
	private val export: GTButtonElement

	@field:Trans(key = "gtpm.multiblock.export.format", source = "File format", translations = [Translation(MinecraftLocale.ZH_CN, "导出格式")])
	private var format = StructureDefinitionType.BINARY_ZSTD
	private var saved: Path? = null
	private var key: StructurePatternKey? = null
	private var snapshot = false
	private var statusWidth = 0
	private var fullWidth = 0
	private var left = 0

	init {
		export = action(0, 0, 56, StructureExportPage.tr("write"), write)
		folder.setActive(false)
		json.style.tooltips(StructureExportPage.tr("format"), Component.literal("JSON  ·  .json"))
		binary.style.tooltips(
			StructureExportPage.tr("format"),
			StructureExportPage.tr("binary").copy().append("  ·  .bin.zst"),
		)
		addChildren(json, binary, status, folder, export)
		disable()
	}

	fun place(layout: MultiblockLayout) {
		UITemplate.setBounds<ExportBar>(this, 0, layout.height, layout.width, MultiblockLayout.ROW)
		val actionWidth = (layout.width / 6).coerceIn(58, 78)
		fullWidth = layout.width
		left = MultiblockLayout.GAP
		UITemplate.setBounds<GTButtonElement>(json, left, 0, 40, MultiblockLayout.ROW)
		UITemplate.setBounds<GTButtonElement>(binary, left + 40 + MultiblockLayout.GAP, 0, 48, MultiblockLayout.ROW)
		left += 40 + 48 + 2 * MultiblockLayout.GAP + 2
		val right = layout.right() - 2 * actionWidth - MultiblockLayout.GAP
		UITemplate.setBounds<GTButtonElement>(folder, right, 0, actionWidth, MultiblockLayout.ROW)
		UITemplate.setBounds<GTButtonElement>(
			export,
			right + actionWidth + MultiblockLayout.GAP,
			0,
			actionWidth,
			MultiblockLayout.ROW,
		)
		statusWidth = right - left - MultiblockLayout.GAP
		arrangeActions()
	}

	private fun arrangeActions() {
		val ready = key != null
		json.setDisplay(ready)
		binary.setDisplay(ready)
		export.setDisplay(ready)
		folder.setDisplay(ready || saved != null)
		val width =
			if (saved == null) fullWidth - 2 * MultiblockLayout.GAP else left + statusWidth - MultiblockLayout.GAP
		UITemplate.setBounds<GTLabelElement>(
			status,
			if (ready) left else MultiblockLayout.GAP,
			3,
			if (ready) statusWidth else width,
			10,
		)
	}

	fun format(): StructureDefinitionType = format

	fun disable() {
		key = null
		setAvailable(false)
	}

	private fun setAvailable(available: Boolean) {
		if (fullWidth > 0) arrangeActions()
		val asJson = format == StructureDefinitionType.JSON
		selected(json, asJson)
		selected(binary, !asJson)
		json.setActive(available && !asJson)
		binary.setActive(available && asJson)
		primary(export, false, available)
		export.setText(StructureExportPage.tr("write").copy().append(" ").append(if (asJson) Component.literal("JSON") else StructureExportPage.tr("binary")))
	}

	fun destination(key: StructurePatternKey, snapshot: Boolean, saving: Boolean) {
		this.key = key
		this.snapshot = snapshot
		setAvailable(!saving)
		if (saving) {
			feedback(StructureExportPage.tr("saving"), ink())
		} else {
			val file = format.file(Path.of("multiblock"), key)
			val path = Component.literal(file.toString().replace('\\', '/'))
			val shortName = Component.literal(file.getFileName().toString())
			feedback(if (Minecraft.getInstance().font.width(path) * 8 / 9 <= statusWidth) path else shortName, ink())
			status.style.tooltips(
				StructureExportPage.tr("path"),
				path,
				StructureExportPage.tr(if (snapshot) "snapshot" else "rules"),
			)
		}
	}

	private fun choose(value: StructureDefinitionType) {
		val target = key ?: return
		format = value
		destination(target, snapshot, false)
	}

	fun saving() {
		setAvailable(false)
		feedback(StructureExportPage.tr("saving"), ink())
	}

	fun saved(path: Path, count: Int) {
		saved = path
		folder.setActive(true)
		arrangeActions()
		folder.style.tooltips(Component.literal(path.toString()))
		feedback(StructureExportPage.tr("saved", count), success())
	}

	private fun openFolder() {
		saved?.let { Util.getPlatform().openPath(it) }
	}

	fun feedback(message: Component, color: Int) {
		status.setValue(message).setTextColor(color)
		status.style.tooltips(message)
	}
}
