package com.modularmc.gtpm.client.gui.multiblock.export

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.data.pattern.StructureDefinitionType
import com.modularmc.gtpm.data.pattern.binary.PatternBinaryCodec
import com.modularmc.gtpm.data.pattern.json.PatternJsonCodec
import it.unimi.dsi.fastutil.objects.ObjectList
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Each export is a separate resource root. It can be copied into a mod without renaming files. */
internal object StructureExportFiles {
	private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT)

	@Throws(IOException::class)
	fun write(
		directory: Path, format: StructureDefinitionType,
		definitions: ObjectList<PatternDefinition>
	): Path {
		require(definitions.isNotEmpty()) { "No structures to export" }
		Files.createDirectories(directory)
		val prefix = LocalDateTime.now().format(TIME) + "-" + format.directoryName + "-"
		val bundle = Files.createTempDirectory(directory, prefix)
		// Only expose a loadable resource root once every requested structure has been written.
		val root = bundle.resolve(".pending")
		for (definition in definitions) {
			val file = format.file(root, definition.key)
			when (format) {
				StructureDefinitionType.JSON -> PatternJsonCodec.write(file, definition)
				StructureDefinitionType.BINARY_ZSTD -> PatternBinaryCodec.write(file, definition)
			}
		}
		Files.move(root, bundle.resolve("multiblock"))
		return bundle
	}
}
