package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.api.gui.ColorPattern;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.misc.PacketProspecting;
import com.modularmc.gtpm.api.gui.misc.ProspectorMode;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelperClient;
import com.lowdragmc.lowdraglib2.utils.ColorUtils;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;

import lombok.Getter;

@SuppressWarnings({ "rawtypes", "unchecked" })
public class ProspectingTexture extends DynamicTexture {

    public static final String SELECTED_ALL = "[all]";
    private static final TransformTexture ARROW = GuiTextures.UP.copy().setColor(ColorPattern.RED.color);

    @Getter
    private String selected = SELECTED_ALL;
    private boolean darkMode;
    @Getter
    private final int imageWidth;
    @Getter
    private final int imageHeight;
    public final Object[][][] data;
    private final int playerXGui;
    private final int playerYGui;
    private final float direction;
    private final int playerChunkX;
    private final int playerChunkZ;
    private final ProspectorMode mode;
    private final int radius;

    public ProspectingTexture(int playerChunkX, int playerChunkZ, int posX, int posZ, float direction,
                              ProspectorMode mode, int radius, boolean darkMode) {
        super("GTPM prospecting map", (radius * 2 - 1) * 16, (radius * 2 - 1) * 16, false);
        this.darkMode = darkMode;
        this.radius = radius;
        this.mode = mode;
        int cells = (radius * 2 - 1) * mode.cellSize;
        this.data = new Object[cells][cells][0];
        this.imageWidth = (radius * 2 - 1) * 16;
        this.imageHeight = (radius * 2 - 1) * 16;
        this.playerChunkX = playerChunkX;
        this.playerChunkZ = playerChunkZ;
        this.direction = (direction + 180) % 360;
        this.playerXGui = posX - (playerChunkX - this.radius + 1) * 16 + (posX > 0 ? 1 : 0);
        playerYGui = posZ - (playerChunkZ - this.radius + 1) * 16 + (posX > 0 ? 1 : 0);
        load();
    }

    public void updateTexture(PacketProspecting packet) {
        int ox;
        if ((packet.chunkX > 0 && playerChunkX > 0) || (packet.chunkX < 0 && playerChunkX < 0)) {
            ox = Math.abs(Math.abs(packet.chunkX) - Math.abs(playerChunkX));
        } else {
            ox = Math.abs(playerChunkX) + Math.abs(packet.chunkX);
        }
        if (playerChunkX > packet.chunkX) {
            ox = -ox;
        }

        int oy;
        if ((packet.chunkZ > 0 && playerChunkZ > 0) || (packet.chunkZ < 0 && playerChunkZ < 0)) {
            oy = Math.abs(Math.abs(packet.chunkZ) - Math.abs(playerChunkZ));
        } else {
            oy = Math.abs(playerChunkZ) + Math.abs(packet.chunkZ);
        }
        if (playerChunkZ > packet.chunkZ) {
            oy = -oy;
        }

        int currentColumn = (this.radius - 1) + ox;
        int currentRow = (this.radius - 1) + oy;
        if (currentColumn < 0 || currentRow < 0 || currentColumn >= radius * 2 - 1 || currentRow >= radius * 2 - 1) {
            return;
        }

        for (int x = 0; x < mode.cellSize; x++) {
            System.arraycopy(packet.data[x], 0, data[x + currentColumn * mode.cellSize], currentRow * mode.cellSize,
                    mode.cellSize);
        }
        load();
    }

    private void load() {
        int wh = imageWidth;
        var image = getPixels();
        for (int i = 0; i < wh; i++) {
            for (int j = 0; j < wh; j++) {
                Object[] items = this.data[i * mode.cellSize / 16][j * mode.cellSize / 16];
                // draw bg
                image.setPixel(i, j, darkMode ? ColorPattern.GRAY.color : ColorPattern.WHITE.color);
                // draw items
                for (Object item : items) {
                    if (!selected.equals(SELECTED_ALL) && !selected.equals(mode.getUniqueID(item))) continue;
                    image.setPixel(i, j, 0xFF000000 | mode.getItemColor(item));
                    break;
                }
                // draw grid
                if ((i) % 16 == 0 || (j) % 16 == 0) {
                    image.setPixel(i, j, ColorUtils.averageColor(image.getPixel(i, j), 0xff000000));
                }
            }
        }
        upload();
    }

    public void draw(GUIContext context, int x, int y) {
        context.blit(RenderPipelines.GUI_TEXTURED, getTextureView(), getSampler(), x, y, x + imageWidth,
                y + imageHeight, 0, 1, 0, 1, -1);

        // draw special grid (e.g. fluid)
        for (int cx = 0; cx < radius * 2 - 1; cx++) {
            for (int cz = 0; cz < radius * 2 - 1; cz++) {
                if (this.data[cx][cz] != null && this.data[cx][cz].length > 0) {
                    var items = this.data[cx][cz];
                    mode.drawSpecialGrid(context, items, x + cx * 16 + 1, y + cz * 16 + 1, 16, 16);
                }
            }
        }
        TransformTexture arrow = ARROW.rotate(this.direction / 2);
        context.drawTexture(arrow, x + playerXGui - 20, y + playerYGui - 20, 40, 40);

        // draw red vertical line
        if (playerXGui % 16 > 7 || playerXGui % 16 == 0) {
            DrawerHelperClient.drawSolidRect(context, x + playerXGui - 1, y, 1, imageHeight, ColorPattern.RED.color);
        } else {
            DrawerHelperClient.drawSolidRect(context, x + playerXGui, y, 1, imageHeight, ColorPattern.RED.color);
        }
        // draw red horizontal line
        if (playerYGui % 16 > 7 || playerYGui % 16 == 0) {
            DrawerHelperClient.drawSolidRect(context, x, y + playerYGui - 1, imageWidth, 1, ColorPattern.RED.color);
        } else {
            DrawerHelperClient.drawSolidRect(context, x, y + playerYGui, imageWidth, 1, ColorPattern.RED.color);
        }
    }

    public void setDarkMode(boolean darkMode) {
        if (this.darkMode != darkMode) {
            this.darkMode = darkMode;
            load();
        }
    }

    public void setSelected(String uniqueID) {
        if (!this.selected.equals(uniqueID)) {
            this.selected = uniqueID;
            load();
        }
    }
}
