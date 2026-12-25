package com.modularmc.gtpm.api.gui.editor;

import com.modularmc.gtpm.GTPM;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import com.lowdragmc.lowdraglib2.editor.project.IProject;
import com.lowdragmc.lowdraglib2.editor.project.ProjectType;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.utils.AssetFiles;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

@Trans(key = "gtpm.gui.editor.project.xml",
       source = "GTPM XML UI Project",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "GTPM XML 界面项目"))
public final class GTUIXmlProjectType extends ProjectType {

    public static final GTUIXmlProjectType TYPE = new GTUIXmlProjectType();

    private GTUIXmlProjectType() {
        super(Icons.XML, "gtpm.gui.editor.project.xml", ".xml", GTUIXmlProject::new);
    }

    @Override
    public File getRootSavePath(IProject project, File projectRoot) {
        Path directory = requireXmlProject(project).getTarget()
                .map(target -> target.resolve().getParent()).orElseGet(GTUIEditor::getWorkspacePath);
        return GTUIEditor.createWorkspaceDirectory(directory).toFile();
    }

    @Override
    public File getDefaultSaveFile(IProject project, File projectRoot) {
        Path defaultFile = requireXmlProject(project).getTarget().map(GTUIXmlTarget::resolve)
                .orElseGet(() -> resolveUntargetedSaveFile(GTUIEditor.getWorkspacePath()));
        GTUIEditor.createWorkspaceDirectory(defaultFile.getParent());
        return defaultFile.toFile();
    }

    private static Path resolveUntargetedSaveFile(Path workspace) {
        Path defaultFile = workspace.toAbsolutePath().normalize().resolve("new.xml");
        int index = 1;
        while (AssetFiles.exists(defaultFile.toFile())) {
            defaultFile = workspace.toAbsolutePath().normalize().resolve("new_" + index++ + ".xml");
        }
        return defaultFile;
    }

    @Override
    public void saveProjectToFile(IProject project, File file) throws IOException {
        GTUIXmlProject xmlProject = requireXmlProject(project);
        Path path = file.toPath().toAbsolutePath().normalize();
        String xml = requireBomFree(xmlProject.getXml(), path);
        try {
            if (AssetFiles.isReadOnly(file)) {
                // A packed file is named by its prospective local override. Never write back into a pack.
                if (GTUIXmlTarget.infer(path).filter(target -> target.resolve().equals(path)).isEmpty()) {
                    throw new IOException("Cannot override an unrecognized read-only UI asset: " + path);
                }
                GTUIEditor.createWorkspaceDirectory(path.getParent());
                Files.writeString(path, xml, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            } else {
                Files.createDirectories(path.getParent());
                Files.writeString(path, xml, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            GTPM.LOGGER.error("Failed to save GT UI XML project to {}", path, e);
            throw e;
        }

        xmlProject.updateTarget(path);
        xmlProject.getTarget().filter(target -> target.resolve().equals(path)).ifPresentOrElse(
                GTUIXmlTarget::reloadRuntime,
                () -> GTPM.LOGGER.warn("Saved GT UI XML outside an active machine or recipe target: {}", path));
    }

    @Override
    public boolean isProjectDirty(IProject project, File file) throws IOException {
        GTUIXmlProject xmlProject = requireXmlProject(project);
        Path path = file.toPath();
        try {
            return !AssetFiles.exists(file) || !GTUIXmlTarget.readXml(file).equals(xmlProject.getXml());
        } catch (IOException e) {
            GTPM.LOGGER.error("Failed to compare GT UI XML project with {}", path, e);
            throw e;
        }
    }

    @Override
    public GTUIXmlProject loadProjectFromFile(File file) throws IOException {
        Path path = file.toPath().toAbsolutePath().normalize();
        try {
            String xml = GTUIXmlTarget.readXml(file);
            GTUIXmlProject project = new GTUIXmlProject()
                    .setXml(xml, false);
            project.updateTarget(path);
            return project;
        } catch (IOException e) {
            GTPM.LOGGER.error("Failed to load GT UI XML project from {}", path, e);
            throw e;
        }
    }

    private static GTUIXmlProject requireXmlProject(IProject project) {
        if (project instanceof GTUIXmlProject xmlProject) {
            return xmlProject;
        }
        throw new IllegalArgumentException("GT XML project type cannot handle " + project.getClass().getName());
    }

    private static String requireBomFree(String xml, Path path) {
        if (!xml.isEmpty() && xml.charAt(0) == '\uFEFF') {
            GTPM.LOGGER.error("GT UI XML must be UTF-8 without BOM: {}", path);
            throw new IllegalArgumentException("GT UI XML must be UTF-8 without BOM: " + path);
        }
        return xml;
    }
}
