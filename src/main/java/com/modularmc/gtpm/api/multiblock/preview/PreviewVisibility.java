package com.modularmc.gtpm.api.multiblock.preview;

import it.unimi.dsi.fastutil.ints.IntAVLTreeSet;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

/**
 * Window-local navigation state for a multiblock preview.
 *
 * <p>
 * Focus and layer filters are intentionally kept outside {@link StructurePreview}; changing either must
 * never alter persisted terminal configuration or the material summary.
 * </p>
 */
public final class PreviewVisibility {

    @Getter
    private StructurePreview preview;
    private final IntArrayList layers = new IntArrayList();
    @Getter
    private long viewRevision;
    @Getter
    @Nullable
    private String focusedStructure;
    @Getter
    private int visibleLayer;
    @Getter
    private boolean allLayers = true;
    @Setter
    @Getter
    private boolean highlightHatches;

    public PreviewVisibility(StructurePreview preview) {
        this.preview = preview;
        updateLayers();
    }

    /**
     * Replaces server-authoritative content while retaining navigation only when it is still valid.
     */
    public void setPreview(StructurePreview preview) {
        this.preview = preview;
        if (focusedStructure != null && preview.structures().stream()
                .noneMatch(structure -> structure.name().equals(focusedStructure))) {
            focusedStructure = null;
        }
        updateLayers();
        viewRevision++;
    }

    private void updateLayers() {
        IntAVLTreeSet available = new IntAVLTreeSet();
        for (var cell : preview.cells()) {
            available.add(cell.relativePos().getY());
        }
        layers.clear();
        layers.addAll(available);
        if (!allLayers && !layers.contains(visibleLayer)) allLayers = true;
    }

    /**
     * Focuses one selected structure; passing {@code null} displays all structures at equal emphasis.
     */
    public void setFocusedStructure(@Nullable String structureName) {
        if (structureName != null && preview.structures().stream()
                .noneMatch(structure -> structure.name().equals(structureName))) {
            throw new IllegalArgumentException("Unknown preview structure: " + structureName);
        }
        focusedStructure = structureName;
        viewRevision++;
    }

    /**
     * Cycles through all structures in definition order and then returns to the merged view.
     */
    public void focusNext() {
        boolean next = focusedStructure == null;
        for (var structure : preview.structures()) {
            if (next) {
                setFocusedStructure(structure.name());
                return;
            }
            if (structure.name().equals(focusedStructure)) next = true;
        }
        setFocusedStructure(null);
    }

    /**
     * Cycles through controller-relative Y layers and then returns to the all-layer view.
     */
    public void layerNext() {
        stepLayer(1);
    }

    /** Move through ordered, possibly sparse Y coordinates. The all-layer view sits between both ends. */
    public void stepLayer(int delta) {
        int current = allLayers ? 0 : layers.indexOf(visibleLayer) + 1;
        int next = Math.floorMod((long) current + delta, layers.size() + 1);
        allLayers = next == 0;
        if (!allLayers) visibleLayer = layers.getInt(next - 1);
        viewRevision++;
    }

    /** Isolate a layer chosen directly from a currently visible block. */
    public void showLayer(int y) {
        if (!layers.contains(y)) throw new IllegalArgumentException("Unknown preview layer " + y);
        visibleLayer = y;
        allLayers = false;
        viewRevision++;
    }

    /** Return to the overview without discarding the selected structure or hatch highlighting. */
    public void showAllLayers() {
        allLayers = true;
        viewRevision++;
    }

    /** Carry view filters between the compact and full-screen views without changing the build request. */
    public void copyNavigationFrom(PreviewVisibility other) {
        focusedStructure = other.focusedStructure;
        highlightHatches = other.highlightHatches;
        visibleLayer = other.visibleLayer;
        allLayers = other.allLayers;
        setPreview(preview);
    }

    /**
     * Returns cells in the active layer; focus only changes emphasis.
     */
    public ObjectList<StructurePreview.Cell> visibleCells() {
        if (allLayers) {
            return preview.cells();
        }
        return preview.cells().stream()
                .filter(cell -> cell.relativePos().getY() == visibleLayer)
                .collect(ObjectImmutableList.toList());
    }

    /**
     * Whether a cell belongs to the focused structure and should be rendered at full emphasis.
     */
    public boolean isFocused(StructurePreview.Cell cell) {
        return focusedStructure == null || cell.contributorNames().contains(focusedStructure);
    }
}
