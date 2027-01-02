package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import org.jspecify.annotations.Nullable;

import java.util.function.IntSupplier;

/**
 * Texture backed by a resource location and UV sub-area.
 */
public class ResourceTexture extends TransformTexture {

    public Identifier imageLocation = Identifier.parse("gtpm:textures/gui/icon/gregtech_logo.png");
    public float offsetX;
    public float offsetY;
    public float imageWidth = 1;
    public float imageHeight = 1;
    protected int color = -1;
    private final IntSupplier fixedColor = () -> color;
    protected IntSupplier dynamicColor = fixedColor;
    private @Nullable Sprite sprite;
    boolean recipeArtwork;

    public ResourceTexture(Sprite sprite) {
        this(sprite.defaultLocation());
        this.sprite = sprite;
    }

    public ResourceTexture(String imageLocation) {
        this(Identifier.parse(imageLocation));
    }

    public ResourceTexture(Identifier imageLocation) {
        this(imageLocation, 0, 0, 1, 1);
    }

    public ResourceTexture(Identifier imageLocation, float offsetX, float offsetY, float width, float height) {
        this.imageLocation = imageLocation;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.imageWidth = width;
        this.imageHeight = height;
        recipeArtwork = isRecipeArtwork(imageLocation);
    }

    /** Creates a recipe-layer texture from a GUI resource location. */
    public static ResourceTexture recipe(Identifier imageLocation) {
        var texture = new ResourceTexture(imageLocation);
        texture.recipeArtwork = true;
        return texture;
    }

    /** Returns the style role retained by copies and UV crops, or null for a resource image. */
    public @Nullable Sprite sprite() {
        return sprite;
    }

    public ResourceTexture getSubTexture(float offsetX, float offsetY, float width, float height) {
        var texture = new ResourceTexture(imageLocation, this.offsetX + imageWidth * offsetX,
                this.offsetY + imageHeight * offsetY, imageWidth * width, imageHeight * height);
        copyStyleTo(texture);
        return texture;
    }

    protected void copyStyleTo(ResourceTexture texture) {
        texture.sprite = sprite;
        texture.recipeArtwork = recipeArtwork;
        texture.color = color;
        // A fixed tint belongs to the copy. An explicit supplier remains shared.
        if (dynamicColor != fixedColor) texture.dynamicColor = dynamicColor;
        texture.copyTransform(this);
    }

    public ResourceTexture getSubTexture(double offsetX, double offsetY, double width, double height) {
        return getSubTexture((float) offsetX, (float) offsetY, (float) width, (float) height);
    }

    @Override
    public ResourceTexture copy() {
        return getSubTexture(0, 0, 1, 1);
    }

    @Override
    public ResourceTexture setColor(int color) {
        this.color = color;
        return this;
    }

    public ResourceTexture setDynamicColor(IntSupplier color) {
        this.dynamicColor = color;
        return this;
    }

    public static ResourceTexture fromSpirit(Identifier texture) {
        ResourceTexture result = new ResourceTexture(texture);
        GTPM.runOnClient(
                () -> () -> ClientTextureLoader.loadSpirit(result, texture));
        return result;
    }

    @Override
    protected void drawInternal(GUIContext context, float x, float y, float width, float height) {
        drawSubAreaInternal(context, x, y, width, height, 0, 0, 1, 1);
    }

    @Override
    protected void drawSubAreaInternal(GUIContext context, float x, float y, float width, float height, float drawnU,
                                       float drawnV, float drawnWidth, float drawnHeight) {
        var artwork = sprite != null ? MachineUIStyles.texture(sprite) :
                recipeArtwork ? MachineUIStyles.recipeTexture(imageLocation) : null;
        int drawColor = dynamicColor.getAsInt();
        if (artwork != null && artwork.tint() != -1) {
            drawColor = ARGB.multiply(drawColor, artwork.tint());
        }
        emitQuads(context, artwork == null ? imageLocation : artwork.location(), drawColor, x, y, width, height,
                drawnU, drawnV, drawnWidth, drawnHeight);
    }

    protected void emitQuads(GUIContext context, Identifier location, int drawColor, float x, float y,
                             float width, float height, float drawnU, float drawnV, float drawnWidth,
                             float drawnHeight) {
        float imageU = offsetX + imageWidth * drawnU;
        float imageV = offsetY + imageHeight * drawnV;
        float areaWidth = imageWidth * drawnWidth;
        float areaHeight = imageHeight * drawnHeight;
        context.blit(RenderPipelines.GUI_TEXTURED, location, x, y, width, height, imageU, imageV,
                imageU + areaWidth, imageV + areaHeight, drawColor);
    }

    private static final class ClientTextureLoader {

        private static void loadSpirit(ResourceTexture target, Identifier texture) {
            var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            var sprite = atlas.getSprite(texture);
            target.imageLocation = atlas.location();
            target.offsetX = sprite.getU0();
            target.offsetY = sprite.getV0();
            target.imageWidth = sprite.getU1() - sprite.getU0();
            target.imageHeight = sprite.getV1() - sprite.getV0();
        }
    }

    private static boolean isRecipeArtwork(Identifier source) {
        if (!source.getNamespace().equals(GTPM.MOD_ID)) return false;
        String path = source.getPath();
        return path.startsWith("textures/gui/progress_bar/") || path.startsWith("textures/gui/overlay/");
    }
}
