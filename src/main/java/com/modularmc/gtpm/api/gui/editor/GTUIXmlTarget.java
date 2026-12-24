package com.modularmc.gtpm.api.gui.editor;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.registry.GTRegistries;

import com.lowdragmc.lowdraglib2.utils.AssetFiles;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Optional;
import java.util.Set;

public record GTUIXmlTarget(Kind kind, ResourceLocation location) {

    public enum Kind {

        MACHINE("machine"),
        RECIPE_TYPE("recipe_type");

        private final String directory;

        Kind(String directory) {
            this.directory = directory;
        }

        public String directory() {
            return directory;
        }
    }

    public static GTUIXmlTarget machine(ResourceLocation location) {
        return new GTUIXmlTarget(Kind.MACHINE, location);
    }

    public static GTUIXmlTarget recipeType(ResourceLocation location) {
        return new GTUIXmlTarget(Kind.RECIPE_TYPE, location);
    }

    /** Local override for this target, including an external LDLib2 namespace mount when configured. */
    public Path resolve() {
        String namespace = location.getNamespace();
        if (namespace.equals(".") || namespace.equals("..")) {
            throw new IllegalArgumentException("Invalid UI asset namespace: " + namespace);
        }
        Path baseDirectory = AssetMounts.directoryOf(namespace).toPath().toAbsolutePath().normalize()
                .resolve("ui")
                .resolve(kind.directory())
                .normalize();
        Path target = baseDirectory.resolve(location.getPath() + ".xml").normalize();
        if (!target.startsWith(baseDirectory)) {
            GTPM.LOGGER.error("Refusing to resolve UI target outside its resource directory: {}", location);
            throw new IllegalArgumentException("UI target escapes its resource directory: " + location);
        }
        return target;
    }

    public ResourceLocation xmlLocation() {
        return location.withPath("ui/" + kind.directory() + "/" + location.getPath() + ".xml");
    }

    /** Read an editor override first, then the resource visible to the caller's logical side. */
    public @Nullable String readRuntimeXml(ResourceManager resources) {
        Path file = resolve();
        try {
            if (Files.isRegularFile(file)) return readXml(file.toFile());
            var resource = resources.getResource(xmlLocation());
            if (resource.isEmpty()) return null;
            try (var stream = resource.get().open()) {
                return decode(stream, xmlLocation().toString());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load UI XML " + xmlLocation() + " (override " + file + ")", e);
        }
    }

    /** Editor files may exist only in a pack or mod JAR. */
    public static String readXml(File file) throws IOException {
        try (var stream = AssetFiles.open(file)) {
            return decode(stream, file.toString());
        }
    }

    private static String decode(InputStream stream, String source) throws IOException {
        String xml = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(stream.readAllBytes())).toString();
        if (xml.startsWith("\uFEFF")) throw new IOException("UI XML must be UTF-8 without BOM: " + source);
        return xml;
    }

    public static Optional<GTUIXmlTarget> infer(Path file) {
        Path normalized = file.toAbsolutePath().normalize();
        String assetPath = AssetMounts.toAssetPath(normalized.toString());
        if (assetPath != null) normalized = Path.of(assetPath).normalize();
        int nameCount = normalized.getNameCount();
        for (int assetsIndex = nameCount - 5; assetsIndex >= 0; assetsIndex--) {
            if (!"assets".equals(normalized.getName(assetsIndex).toString()) ||
                    !"ui".equals(normalized.getName(assetsIndex + 2).toString())) {
                continue;
            }

            Kind kind = kindForDirectory(normalized.getName(assetsIndex + 3).toString());
            if (kind == null) {
                continue;
            }

            String fileName = normalized.getFileName().toString();
            if (!fileName.endsWith(".xml") || fileName.length() == ".xml".length()) {
                continue;
            }

            StringBuilder resourcePath = new StringBuilder();
            for (int pathIndex = assetsIndex + 4; pathIndex < nameCount; pathIndex++) {
                if (!resourcePath.isEmpty()) {
                    resourcePath.append('/');
                }
                String segment = normalized.getName(pathIndex).toString();
                if (pathIndex == nameCount - 1) {
                    segment = segment.substring(0, segment.length() - ".xml".length());
                }
                resourcePath.append(segment);
            }

            ResourceLocation location = ResourceLocation.tryBuild(
                    normalized.getName(assetsIndex + 1).toString(), resourcePath.toString());
            if (location != null) {
                return Optional.of(new GTUIXmlTarget(kind, location));
            }
        }
        return Optional.empty();
    }

    private static Kind kindForDirectory(String directory) {
        for (Kind kind : Kind.values()) {
            if (kind.directory().equals(directory)) {
                return kind;
            }
        }
        return null;
    }

    public void reloadRuntime() {
        switch (kind) {
            case MACHINE -> reloadMachineRuntime();
            case RECIPE_TYPE -> reloadRecipeTypeRuntime();
        }
    }

    private void reloadMachineRuntime() {
        Set<EditableMachineUI> reloaded = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var definition : GTRegistries.MACHINES) {
            var editableUI = definition.getEditableUI();
            if (editableUI != null && location.equals(editableUI.getUiPath()) && reloaded.add(editableUI)) {
                editableUI.reloadCustomUI();
            }
        }
        if (reloaded.isEmpty()) {
            GTPM.LOGGER.warn("Saved machine UI XML has no registered runtime target: {}", location);
        }
    }

    private void reloadRecipeTypeRuntime() {
        var recipeType = BuiltInRegistries.RECIPE_TYPE.get(location);
        if (recipeType instanceof GTRecipeType gtRecipeType) {
            gtRecipeType.getRecipeUI().reloadCustomUI();
        } else {
            GTPM.LOGGER.warn("Saved recipe type UI XML has no registered GT recipe type target: {}", location);
        }
    }
}
