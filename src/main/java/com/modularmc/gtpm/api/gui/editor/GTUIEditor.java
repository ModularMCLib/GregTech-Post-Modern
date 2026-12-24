package com.modularmc.gtpm.api.gui.editor;

import com.modularmc.gtpm.GTPM;

import com.lowdragmc.lowdraglib2.LDLib2;
import com.lowdragmc.lowdraglib2.editor.ui.Editor;
import com.lowdragmc.lowdraglib2.gui.editor.UIEditor;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Dialog;
import com.lowdragmc.lowdraglib2.utils.AssetFiles;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.annotation.Nonnull;

public class GTUIEditor extends UIEditor {

    public GTUIEditor() {}

    @Override
    protected @Nonnull Editor createNewEditorInstance() {
        return new GTUIEditor();
    }

    @Override
    protected void initMenus() {
        fileMenu.addProjectProvider(GTUIXmlProjectType.TYPE);
        menuContainer.addChildren(
                fileMenu.createMenuTab(),
                viewMenu.createMenuTab(),
                new TemplateTab(this).createMenuTab());
    }

    public static Path getWorkspacePath() {
        return LDLib2.getAssetsDir().toPath();
    }

    @Override
    protected boolean writeProject(File file) {
        if (!(getCurrentProject() instanceof GTUIXmlProject project) || !AssetFiles.isReadOnly(file)) {
            return super.writeProject(file);
        }
        // Let the GT project type create a local override for a packed machine or recipe template.
        try {
            GTUIXmlProjectType.TYPE.saveProjectToFile(project, file);
            return true;
        } catch (IOException | RuntimeException e) {
            GTPM.LOGGER.error("Failed to save GT UI override {}", file, e);
            Dialog.showNotification("ldlib.gui.editor.menu.save_failed", String.valueOf(e.getMessage()), null)
                    .show(getModularUI());
            return false;
        }
    }

    public static Path createWorkspaceDirectory(String relativePath) {
        return createWorkspaceDirectory(getWorkspacePath().resolve(relativePath));
    }

    public static Path createWorkspaceDirectory(Path requestedDirectory) {
        Path workspace = getWorkspacePath().toAbsolutePath().normalize();
        Path directory = requestedDirectory.toAbsolutePath().normalize();
        if (!directory.startsWith(workspace) && AssetMounts.containing(directory.toFile()) == null) {
            GTPM.LOGGER.error("Refusing to create GT UI editor directory outside active assets root: {}", directory);
            throw new IllegalArgumentException("GT UI editor directory escapes workspace: " + directory);
        }
        try {
            return Files.createDirectories(directory);
        } catch (IOException e) {
            GTPM.LOGGER.error("Failed to create GT UI editor workspace directory {}", directory, e);
            throw new IllegalStateException("Failed to create GT UI editor workspace directory " + directory, e);
        }
    }
}
