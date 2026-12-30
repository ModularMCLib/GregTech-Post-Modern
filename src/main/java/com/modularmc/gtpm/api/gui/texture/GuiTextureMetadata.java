package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;

import java.util.Locale;

/**
 * Encodes and decodes the texture metadata on GTM XML controls. Theme references are resolved
 * at draw time, so the same template and UVs work with every installed appearance.
 */
@NullMarked
public final class GuiTextureMetadata {

    private static final String STYLE_TEXTURE_PREFIX = "style_texture:";
    private static final String RECIPE_TEXTURE_PREFIX = "recipe_texture:";
    private static final String GUI_TEXTURE_PATH = "textures/gui/";

    private GuiTextureMetadata() {}

    /** Returns metadata for a style sprite, using the sprite's default slicing rules. */
    public static String styleTexture(Sprite sprite) {
        return STYLE_TEXTURE_PREFIX + sprite.name().toLowerCase(Locale.ROOT);
    }

    /** Returns metadata for a recipe texture relative to the GUI texture root. */
    public static String recipeTexture(String name) {
        return RECIPE_TEXTURE_PREFIX + recipeName(recipeLocation(name));
    }

    /** Returns metadata for a recipe texture resource. */
    public static String recipeTexture(ResourceLocation source) {
        return RECIPE_TEXTURE_PREFIX + recipeName(source);
    }

    /** Resolves a recipe texture name relative to the GUI texture root. */
    public static ResourceLocation recipeLocation(String name) {
        try {
            var normalized = name.trim().replace('\\', '/');
            int separator = normalized.indexOf(':');
            String namespace = separator < 0 ? GTPM.MOD_ID : normalized.substring(0, separator);
            String relativeName = separator < 0 ? normalized : normalized.substring(separator + 1);
            if (namespace.isEmpty()) throw new IllegalArgumentException("Recipe texture namespace is empty");
            return ResourceLocation.fromNamespaceAndPath(
                    namespace, GUI_TEXTURE_PATH + normalizeRecipeName(relativeName) + ".png");
        } catch (RuntimeException e) {
            throw invalid("Invalid GTM recipe texture name", name);
        }
    }

    /** Encodes a GTM texture as metadata. Ordinary recipe layers opt into the style's recipe artwork. */
    public static String encodeImageTexture(IGuiTexture texture) {
        if (texture == IGuiTexture.EMPTY) return "empty";
        if (texture instanceof ResourceTexture resource) {
            var sprite = resource.sprite();
            String metadata;
            if (sprite != null) {
                metadata = styleTexture(sprite);
            } else if (resource.recipeArtwork || isRecipeArtwork(resource.imageLocation)) {
                metadata = recipeTexture(resource.imageLocation);
            } else {
                throw invalid("Texture has no style or recipe name", resource.imageLocation.toString());
            }
            if (resource.offsetX != 0 || resource.offsetY != 0 || resource.imageWidth != 1 ||
                    resource.imageHeight != 1) {
                metadata += "@" + resource.offsetX + "," + resource.offsetY + "," + resource.imageWidth + "," +
                        resource.imageHeight;
            }
            return metadata;
        }
        throw invalid("Unsupported GTM image texture type", texture.getClass().getName());
    }

    /** Parses style and recipe texture names. */
    public static IGuiTexture parseImageTexture(String metadata) {
        var value = metadata.trim();
        if (value.isEmpty() || value.equals("empty")) return IGuiTexture.EMPTY;

        int areaStart = value.indexOf('@');
        String reference = areaStart < 0 ? value : value.substring(0, areaStart);
        ResourceTexture texture;
        if (reference.startsWith(STYLE_TEXTURE_PREFIX)) {
            String role = reference.substring(STYLE_TEXTURE_PREFIX.length());
            Sprite sprite;
            try {
                sprite = Sprite.valueOf(role.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw invalid("Unknown machine UI sprite", metadata);
            }
            texture = createSprite(sprite);
        } else if (reference.startsWith(RECIPE_TEXTURE_PREFIX)) {
            var source = parseRecipeLocation(reference.substring(RECIPE_TEXTURE_PREFIX.length()), metadata);
            texture = recipeArtwork(source);
        } else {
            throw invalid("Unsupported GTM image texture metadata", metadata);
        }
        if (areaStart < 0) return texture;
        var area = parseArea(value.substring(areaStart + 1), metadata);
        return texture.getSubTexture(area[0], area[1], area[2], area[3]);
    }

    private static ResourceTexture createSprite(Sprite sprite) {
        return switch (sprite) {
            case BACKGROUND, SCREEN_FRAME -> new ResourceBorderTexture(sprite, 16, 4);
            case INSET -> new ResourceBorderTexture(sprite, 16, 1);
            case TITLE -> new ResourceBorderTexture(sprite, 16, 3);
            case SLOT, FLUID_SLOT, SLOT_DARK -> new ResourceBorderTexture(sprite, 18, 1);
            case NUMBER_BACKGROUND -> GuiTextures.NUMBER_BACKGROUND.copy();
            case BUTTON, BUTTON_HOVER, BUTTON_DOWN, SELECTED, SELECTED_HOVER, SELECTED_DOWN -> new ResourceBorderTexture(
                    sprite, 16, 5);
            case SIDE_TAB, SIDE_TAB_HOVER, SIDE_TAB_SELECTED -> new ResourceBorderTexture(sprite, 24, 1);
            default -> new ResourceTexture(sprite);
        };
    }

    private static ResourceTexture recipeArtwork(ResourceLocation source) {
        // The generator stretches the steel frame to 18 x 60. Keep its one-pixel edges intact.
        var texture = source.equals(GuiTextures.ENERGY_BAR_BACKGROUND.imageLocation) ?
                GuiTextures.ENERGY_BAR_BACKGROUND.copy() : ResourceTexture.recipe(source);
        texture.recipeArtwork = true;
        return texture;
    }

    private static ResourceLocation parseRecipeLocation(String value, String metadata) {
        try {
            return recipeLocation(value);
        } catch (RuntimeException e) {
            throw invalid("Invalid GTM recipe texture name", metadata);
        }
    }

    private static String recipeName(ResourceLocation source) {
        String path = source.getPath();
        if (!path.startsWith(GUI_TEXTURE_PATH)) {
            throw invalid("Recipe texture is outside the GUI texture root", source.toString());
        }
        String name = stripPng(path.substring(GUI_TEXTURE_PATH.length()));
        return source.getNamespace().equals(GTPM.MOD_ID) ? name : source.getNamespace() + ":" + name;
    }

    private static String normalizeRecipeName(String name) {
        var normalized = name.trim().replace('\\', '/');
        if (normalized.isEmpty() || normalized.startsWith("/") || normalized.contains("../") ||
                normalized.equals("..") || normalized.startsWith(GUI_TEXTURE_PATH)) {
            throw new IllegalArgumentException("Invalid GTM recipe texture name: " + name);
        }
        return stripPng(normalized);
    }

    private static String stripPng(String name) {
        return name.endsWith(".png") ? name.substring(0, name.length() - 4) : name;
    }

    private static boolean isRecipeArtwork(ResourceLocation source) {
        if (!source.getNamespace().equals(GTPM.MOD_ID)) return false;
        String path = source.getPath();
        return path.startsWith("textures/gui/progress_bar/") || path.startsWith("textures/gui/overlay/");
    }

    private static float[] parseArea(String value, String metadata) {
        var parts = value.split(",", -1);
        if (parts.length != 4) throw invalid("Invalid GTM image texture area", metadata);
        var area = new float[4];
        for (int i = 0; i < parts.length; i++) {
            try {
                area[i] = Float.parseFloat(parts[i]);
            } catch (NumberFormatException e) {
                throw invalid("Invalid GTM image texture area number", metadata);
            }
            if (!Float.isFinite(area[i])) throw invalid("Non-finite GTM image texture area", metadata);
        }
        return area;
    }

    private static IllegalArgumentException invalid(String message, String metadata) {
        return new IllegalArgumentException(message + " '" + metadata + "'");
    }
}
