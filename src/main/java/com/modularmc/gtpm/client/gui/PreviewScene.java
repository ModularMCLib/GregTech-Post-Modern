package com.modularmc.gtpm.client.gui;

import com.modularmc.gtpm.api.gui.element.GTSceneElement;
import com.modularmc.gtpm.api.multiblock.MultiblockPreviewLevel;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewSelection;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewSelection.Mode;
import com.modularmc.gtpm.client.gui.multiblock.selection.SelectionVolume;
import com.modularmc.gtpm.client.gui.multiblock.selection.VolumeDrag;
import com.modularmc.gtpm.client.renderer.preview.PreviewRenderer;

import com.lowdragmc.lowdraglib2.client.scene.ISceneBlockRenderHook;
import com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import it.unimi.dsi.fastutil.longs.LongList;
import org.joml.Vector2f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Preview-only scene: LDLib camera controls with packed positions and cached geometry. */
@OnlyIn(Dist.CLIENT)
@NullMarked
public final class PreviewScene extends GTSceneElement {

    private static final float DRAG_THRESHOLD = 3;

    private final PreviewSelection selection;
    private final Runnable selectionChanged;
    private final Consumer<Vector2f> contextMenu;
    private LongList positions = LongList.of();
    private final Vector2f start = new Vector2f();
    private final Vector2f end = new Vector2f();
    private Mode mode = Mode.REPLACE;
    private int pressed = -1;
    private boolean moved;
    private boolean selectionLocked;
    private SelectionVolume bounds = new SelectionVolume(BlockPos.ZERO, BlockPos.ZERO);
    private @Nullable VolumeDrag volumeDrag;
    private @Nullable SelectionVolume activeVolume;

    public PreviewScene(int x, int y, int width, int height, PreviewSelection selection, Runnable selectionChanged,
                        Consumer<Vector2f> contextMenu) {
        super(x, y, width, height);
        this.selection = selection;
        this.selectionChanged = selectionChanged;
        this.contextMenu = contextMenu;
        setTickWorld(false);
        addEventListener(UIEvents.MOUSE_LEAVE, event -> lastHoverPosFace = null);
        addEventListener(UIEvents.DRAG_END, event -> {
            dragging = false;
            // LDLib sends mouse-up to the element under the pointer, even when the drag began in this scene.
            if (event.relatedTarget != this) {
                if (pressed == GLFW.GLFW_MOUSE_BUTTON_LEFT && moved) selectBox();
                cancelGesture();
            }
        });
    }

    public void setLevel(MultiblockPreviewLevel world) {
        releaseRendererResource();
        level = dummyWorld = world;
        renderer = new PreviewRenderer(world, this::renderBlockOverLay);
        renderer.useOrtho(useOrtho);
        renderer.setClipBlock(clipBlock);
        renderer.setClipFluid(clipFluid);
        lastClickPosFace = lastHoverPosFace = lastSelectedPosFace = null;
        lastHoverItem = null;
    }

    /** The supplied positions remain unchanged while the renderer compiles them across frames. */
    public void setBlocks(LongList positions, @Nullable ISceneBlockRenderHook hook, boolean resetCamera) {
        ((MultiblockPreviewLevel) level).setRenderBlocks(positions);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < positions.size(); i++) {
            long pos = positions.getLong(i);
            minX = Math.min(minX, BlockPos.getX(pos));
            minY = Math.min(minY, BlockPos.getY(pos));
            minZ = Math.min(minZ, BlockPos.getZ(pos));
            maxX = Math.max(maxX, BlockPos.getX(pos));
            maxY = Math.max(maxY, BlockPos.getY(pos));
            maxZ = Math.max(maxZ, BlockPos.getZ(pos));
        }
        var bounds = positions.isEmpty() ? new AABB(0, 0, 0, 0, 0, 0) :
                new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
        ((PreviewRenderer) renderer).setBlocks(positions, bounds, hook);
        this.positions = positions;
        if (!positions.isEmpty()) this.bounds = new SelectionVolume(new BlockPos(minX, minY, minZ),
                new BlockPos(maxX, maxY, maxZ));
        cancelGesture();
        lastHoverPosFace = null;
        if (resetCamera) {
            center = bounds.getCenter().toVector3f();
            zoom = (float) (3.5 * Math.sqrt(Math.max(1, Math.max(bounds.getXsize(),
                    Math.max(bounds.getYsize(), bounds.getZsize())))));
            renderer.setCameraOrtho(range * zoom, range * zoom, range * zoom);
            renderer.setCameraLookAt(center, camZoom(), Math.toRadians(rotationYaw), Math.toRadians(rotationPitch));
        }
    }

    @Override
    public void renderBlockOverLay(WorldSceneRenderer renderer) {
        if (afterWorldRender != null) afterWorldRender.accept(this);
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        super.drawBackgroundAdditional(context);
        // LDLib finishes the trace after drawing the world and its overlays.
        lastHoverPosFace = isHover() && !dragging && renderer != null ? faceOf(renderer.getLastTraceResult()) : null;
    }

    @Override
    protected void onMouseDown(UIEvent event) {
        if (event.target != this || !intractable || selectionLocked && event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return;
        if (event.button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            super.onMouseDown(event);
        } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT || event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            pressed = event.button;
            moved = false;
            mode = Screen.hasControlDown() ? Mode.TOGGLE : Screen.hasShiftDown() ? Mode.ADD : Mode.REPLACE;
            lastClickPosFace = pickFace(event);
            track(event);
            start.set(end);
            if (pressed == GLFW.GLFW_MOUSE_BUTTON_LEFT && !positions.isEmpty() &&
                    renderer instanceof PreviewRenderer preview) {
                volumeDrag = new VolumeDrag(bounds, preview.inverseViewProjection(),
                        start.x / getContentWidth(), start.y / getPaddingHeight(), lastClickPosFace);
            }
            dragging = true;
            startDrag(this, null);
        }
        event.hasHandler = true;
    }

    void setSelectionLocked(boolean locked) {
        selectionLocked = locked;
        if (locked) cancelGesture();
    }

    boolean isSelectionLocked() {
        return selectionLocked;
    }

    private void track(UIEvent event) {
        var mouse = getLocalMouse(event.x, event.y);
        end.set(Math.clamp(mouse.x - getContentX(), 0, getContentWidth()),
                Math.clamp(mouse.y - getContentY(), 0, getPaddingHeight()));
    }

    @Override
    protected void onDragSourceUpdate(UIEvent event) {
        if (pressed < 0) {
            super.onDragSourceUpdate(event);
        } else {
            track(event);
            if (start.distanceSquared(end) >= DRAG_THRESHOLD * DRAG_THRESHOLD) moved = true;
            if (moved && volumeDrag != null && renderer instanceof PreviewRenderer preview) {
                volumeDrag.move(preview.inverseViewProjection(), end.x / getContentWidth(), end.y / getPaddingHeight(),
                        pickFace(event));
                activeVolume = SelectionVolume.between(volumeDrag.getOrigin(), volumeDrag.getTarget());
            } else if (moved && pressed == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                var delta = getLocalMouseNormal(event.deltaX, event.deltaY);
                setCameraYawAndPitch((rotationYaw + delta.x + 360) % 360,
                        Math.clamp(rotationPitch + delta.y, -89.9f, 89.9f));
            }
        }
        event.hasHandler = true;
    }

    @Override
    protected void onMouseWheel(UIEvent event) {
        if (volumeDrag == null) {
            super.onMouseWheel(event);
            return;
        }
        if (event.deltaY == 0) return;
        moved = true;
        volumeDrag.step(event.deltaY > 0 ? 1 : -1);
        activeVolume = SelectionVolume.between(volumeDrag.getOrigin(), volumeDrag.getTarget());
        event.stopPropagation();
        event.hasHandler = true;
    }

    public @Nullable SelectionVolume activeVolume() {
        return activeVolume;
    }

    public Mode selectionMode() {
        return mode;
    }

    private void selectBox() {
        if (activeVolume == null || volumeDrag == null) return;
        selection.box(activeVolume, volumeDrag.getTarget().asLong(), positions, mode);
        activeVolume = null;
        selectionChanged.run();
    }

    private void cancelGesture() {
        dragging = false;
        pressed = -1;
        activeVolume = null;
        volumeDrag = null;
        lastClickPosFace = null;
        moved = false;
    }

    @Override
    protected void onMouseUp(UIEvent event) {
        try {
            if (event.target != this || pressed != event.button || !intractable) return;
            event.hasHandler = true;
            track(event);
            if (moved) {
                if (pressed == GLFW.GLFW_MOUSE_BUTTON_LEFT) selectBox();
                return;
            }
            var face = pickFace(event);
            if (face == null ? lastClickPosFace != null : !face.equals(lastClickPosFace)) return;
            if (pressed == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                if (face != null && !selectionLocked &&
                        (selection.positions().isEmpty() || selection.primary() != face.pos().asLong())) {
                    selection.focus(face.pos().asLong());
                    selectionChanged.run();
                }
                contextMenu.accept(new Vector2f(end));
            } else {
                selection.select(face == null ? LongList.of() : LongList.of(face.pos().asLong()), mode);
                selectionChanged.run();
            }
        } finally {
            cancelGesture();
        }
    }

    private @Nullable BlockPosFace pickFace(UIEvent event) {
        if (!(renderer instanceof PreviewRenderer preview) || getContentWidth() <= 0 || getPaddingHeight() <= 0) {
            return null;
        }
        var mouse = getLocalMouse(event.x, event.y);
        return faceOf(preview.pick((mouse.x - getContentX()) / getContentWidth(),
                (mouse.y - getContentY()) / getPaddingHeight()));
    }

    private static @Nullable BlockPosFace faceOf(@Nullable BlockHitResult hit) {
        return hit != null && hit.getType() == HitResult.Type.BLOCK ?
                new BlockPosFace(hit.getBlockPos(), hit.getDirection()) : null;
    }
}
