package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;

import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Encodes and decodes the texture metadata on GTM XML controls. Theme references are resolved
 * at draw time, so the same template and UVs work with every installed appearance.
 */
@NullMarked
public final class GuiTextureMetadata {

    private static final String RESOURCE_TEXTURE_PREFIX = "resource_texture:";
    private static final String BORDER_TEXTURE_PREFIX = "border_texture:";
    private static final String STYLE_TEXTURE_PREFIX = "style_texture:";
    private static final String RECIPE_TEXTURE_PREFIX = "recipe_texture:";
    private static final String GUI_TEXTURE_PATH = "textures/gui/";

    private GuiTextureMetadata() {}

    /** Returns metadata for a style sprite, using the sprite's default slicing rules. */
    public static String styleTexture(Sprite sprite) {
        return STYLE_TEXTURE_PREFIX + sprite.name().toLowerCase(Locale.ROOT);
    }

    /** Returns metadata for a GTM recipe texture relative to the GUI texture root. */
    public static String recipeTexture(String name) {
        return RECIPE_TEXTURE_PREFIX + normalizeRecipeName(name);
    }

    /** Returns metadata for a recipe texture while shortening GTM GUI resource locations. */
    public static String recipeTexture(ResourceLocation source) {
        return RECIPE_TEXTURE_PREFIX + recipeName(source);
    }

    /** Resolves a GTM recipe texture name relative to the GUI texture root. */
    public static ResourceLocation recipeLocation(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                GTPM.MOD_ID, GUI_TEXTURE_PATH + normalizeRecipeName(name) + ".png");
    }

    /** Encodes a GTM texture as metadata. Ordinary recipe layers opt into the style's recipe artwork. */
    public static String encodeImageTexture(IGuiTexture texture) {
        if (texture == IGuiTexture.EMPTY) return "empty";
        if (texture instanceof ResourceTexture resource) {
            var sprite = resource.sprite();
            String metadata;
            if (sprite != null) {
                metadata = styleTexture(sprite);
            } else if (resource instanceof ResourceBorderTexture && !resource.recipeArtwork) {
                return BORDER_TEXTURE_PREFIX + resource.imageLocation;
            } else if (resource.recipeArtwork || isRecipeArtwork(resource.imageLocation)) {
                metadata = recipeTexture(resource.imageLocation);
            } else {
                metadata = RESOURCE_TEXTURE_PREFIX + resource.imageLocation;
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

    /** Parses explicit style and recipe references, along with the resource IDs in older templates. */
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
        } else if (reference.startsWith(RESOURCE_TEXTURE_PREFIX)) {
            var source = parseResourceLocation(reference.substring(RESOURCE_TEXTURE_PREFIX.length()), metadata);
            texture = resolveLegacyTexture(source, false);
        } else if (areaStart < 0 && reference.startsWith(BORDER_TEXTURE_PREFIX)) {
            var source = parseResourceLocation(reference.substring(BORDER_TEXTURE_PREFIX.length()), metadata);
            return resolveLegacyTexture(source, true);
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
            case SLOT, FLUID_SLOT -> new ResourceBorderTexture(sprite, 18, 1);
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
        if (value.indexOf(':') > 0) return parseResourceLocation(value, metadata);
        try {
            return recipeLocation(value);
        } catch (RuntimeException e) {
            throw invalid("Invalid GTM recipe texture name", metadata);
        }
    }

    private static String recipeName(ResourceLocation source) {
        String path = source.getPath();
        if (source.getNamespace().equals(GTPM.MOD_ID) && path.startsWith(GUI_TEXTURE_PATH)) {
            return stripPng(path.substring(GUI_TEXTURE_PATH.length()));
        }
        return source.toString();
    }

    private static String normalizeRecipeName(String name) {
        var normalized = name.trim().replace('\\', '/');
        if (normalized.isEmpty() || normalized.startsWith("/") || normalized.contains("../") ||
                normalized.equals("..")) {
            throw new IllegalArgumentException("Invalid GTM recipe texture name: " + name);
        }
        return stripPng(normalized);
    }

    private static String stripPng(String name) {
        return name.endsWith(".png") ? name.substring(0, name.length() - 4) : name;
    }

    private static ResourceTexture resolveLegacyTexture(ResourceLocation source, boolean border) {
        var sprite = legacySprite(source);
        if (sprite != null) {
            var texture = createSprite(sprite);
            texture.imageLocation = source;
            return texture;
        }
        if (!border) return isRecipeArtwork(source) ? recipeArtwork(source) : new ResourceTexture(source);
        if (source.getPath().endsWith("slot.png")) {
            return new ResourceBorderTexture(source.toString(), 18, 18, 1, 1);
        }
        return new ResourceBorderTexture(source.toString(), 16, 16, 4, 4);
    }

    private static @Nullable Sprite legacySprite(ResourceLocation source) {
        if (source.getNamespace().equals("ldlib2") && source.getPath().equals("textures/gui/button_common.png")) {
            return Sprite.BUTTON;
        }
        if (!source.getNamespace().equals(GTPM.MOD_ID)) return null;
        return switch (source.getPath()) {
            case "textures/gui/base/background.png" -> Sprite.BACKGROUND;
            case "textures/gui/base/background_inverse.png" -> Sprite.INSET;
            case "textures/gui/base/title_bar_background.png" -> Sprite.TITLE;
            case "textures/gui/base/slot.png" -> Sprite.SLOT;
            case "textures/gui/base/fluid_slot.png" -> Sprite.FLUID_SLOT;
            case "textures/gui/base/display.png" -> Sprite.SCREEN;
            case "textures/gui/base/display_frame.png" -> Sprite.SCREEN_FRAME;
            case "textures/gui/widget/button.png", "textures/gui/widget/vanilla_button.png" -> Sprite.BUTTON;
            case "textures/gui/widget/toggle_button_background.png" -> Sprite.CONFIGURATOR_BUTTON;
            case "textures/gui/widget/button_power.png" -> Sprite.POWER;
            case "textures/gui/widget/button_blacklist.png" -> Sprite.BLACKLIST;
            case "textures/gui/widget/button_batch.png" -> Sprite.BATCH;
            case "textures/gui/widget/button_distinct_buses.png" -> Sprite.DISTINCT_BUSES;
            case "textures/gui/widget/button_filter_nbt.png" -> Sprite.FILTER_NBT;
            case "textures/gui/widget/button_lock.png" -> Sprite.LOCK;
            case "textures/gui/widget/button_void_multiblock.png" -> Sprite.VOIDING;
            case "textures/gui/widget/structure_check.png" -> Sprite.STRUCTURE_CHECK;
            case "textures/gui/widget/button_item_output_overlay.png" -> Sprite.ITEM_OUTPUT;
            case "textures/gui/widget/button_fluid_output_overlay.png" -> Sprite.FLUID_OUTPUT;
            case "textures/gui/icon/io_config/output_config_item_modes.png" -> Sprite.ITEM_MODES;
            case "textures/gui/icon/io_config/output_config_fluid_modes.png" -> Sprite.FLUID_MODES;
            case "textures/gui/widget/button_me_auto_pull.png" -> Sprite.AUTO_PULL;
            case "textures/gui/widget/refund_overlay.png" -> Sprite.REFUND;
            default -> null;
        };
    }

    private static boolean isRecipeArtwork(ResourceLocation source) {
        if (!source.getNamespace().equals(GTPM.MOD_ID)) return false;
        String path = source.getPath();
        return path.startsWith("textures/gui/progress_bar/") || path.startsWith("textures/gui/overlay/");
    }

    private static ResourceLocation parseResourceLocation(String value, String metadata) {
        var location = ResourceLocation.tryParse(value);
        if (location == null) throw invalid("Invalid GTM image texture location", metadata);
        return location;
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
