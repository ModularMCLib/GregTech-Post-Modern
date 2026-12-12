package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.data.pattern.StructureDefinitionType;
import com.modularmc.gtpm.data.pattern.binary.PatternBinaryCodec;
import com.modularmc.gtpm.data.pattern.json.PatternJsonCodec;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Each export is a separate resource root. It can be copied into a mod without renaming files. */
@NullMarked
final class StructureExportFiles {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    private StructureExportFiles() {}

    static Path write(Path directory, StructureDefinitionType format,
                      ObjectList<PatternDefinition> definitions) throws IOException {
        if (definitions.isEmpty()) throw new IllegalArgumentException("No structures to export");
        Files.createDirectories(directory);
        String prefix = LocalDateTime.now().format(TIME) + "-" + format.getDirectoryName() + "-";
        Path bundle = Files.createTempDirectory(directory, prefix);
        // Only expose a loadable resource root once every requested structure has been written.
        Path root = bundle.resolve(".pending");
        for (var definition : definitions) {
            Path file = format.file(root, definition.getKey());
            switch (format) {
                case JSON -> PatternJsonCodec.write(file, definition);
                case BINARY_ZSTD -> PatternBinaryCodec.write(file, definition);
            }
        }
        Files.move(root, bundle.resolve("multiblock"));
        return bundle;
    }
}
