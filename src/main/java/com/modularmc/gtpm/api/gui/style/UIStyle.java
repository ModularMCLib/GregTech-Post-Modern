package com.modularmc.gtpm.api.gui.style;

import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.styletemplate.OreSprites;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/**
 * Artwork for the existing machine layout. Register immutable artwork with
 * {@link GTRegistrate#uiStyle} during registration. Overrides may replace just the sprites they own.
 * Texture choices are resolved only for palettes registered for this style at client setup. Do not use world state,
 * issue draw calls or change registration from a callback. All parameters and results are non-null.
 */
@NullMarked
public interface UIStyle {

    /** Logical roles keep addon artwork independent of static GT texture instances and legacy XML IDs. */
    enum Sprite {

        BACKGROUND("background"),
        INSET("background_inverse"),
        TITLE("title_bar_background"),
        SLOT("slot"),
        FLUID_SLOT("fluid_slot"),
        BUTTON("button"),
        BUTTON_HOVER("button_hover"),
        BUTTON_DOWN("button_down"),
        SIDE_TAB("side_tab"),
        SIDE_TAB_HOVER("side_tab_hover"),
        SIDE_TAB_SELECTED("side_tab_selected"),
        SELECTED(shared("ore/selected")),
        SELECTED_HOVER(shared("ore/selected_hover")),
        SELECTED_DOWN(shared("ore/selected_down")),
        SCREEN(shared("ore/screen")),
        SCREEN_FRAME(shared("ore/screen_frame")),
        POWER(shared("ore/icon/power")),
        BATCH(shared("ore/icon/batch")),
        DISTINCT_BUSES(shared("ore/icon/distinct_buses")),
        BLACKLIST(shared("ore/icon/blacklist")),
        FILTER_NBT(shared("ore/icon/filter_nbt")),
        LOCK(shared("ore/icon/lock")),
        UNLOCK(shared("ore/icon/unlock")),
        VOIDING(shared("ore/icon/void_multiblock")),
        STRUCTURE_CHECK(shared("ore/icon/structure_check")),
        ITEM_OUTPUT(shared("ore/icon/item_output")),
        FLUID_OUTPUT(shared("ore/icon/fluid_output")),
        ITEM_MODES(shared("ore/icon/item_modes")),
        FLUID_MODES(shared("ore/icon/fluid_modes")),
        COVER_SLOT(shared("icon/io_config/cover_slot_overlay")),
        COVER_SETTINGS(shared("icon/io_config/cover_settings")),
        SETTINGS(ResourceLocation.parse("gtpm:textures/item/material_sets/dull/gear.png")),
        CONFIGURATOR_BUTTON("configurator_button"),
        AUTO_PULL(shared("ore/icon/auto_pull")),
        REFUND(shared("ore/icon/refund")),
        SLOT_DARK(shared("base/slot_dark")),
        NUMBER_BACKGROUND(shared("widget/number_background")),
        CONFIG_ARROW(shared("widget/config_arrow")),
        CONFIG_ARROW_DARK(shared("widget/config_arrow_dark")),
        CLOSE(shared("icon/close")),
        LEFT(shared("widget/left")),
        RIGHT(shared("widget/right"));

        private final ResourceLocation defaultLocation;
        private final @Nullable String relativePath;

        private Sprite(String name) {
            relativePath = "/" + name + ".png";
            defaultLocation = UIPalette.LIGHT.textureRoot().withSuffix(relativePath);
        }

        private Sprite(ResourceLocation shared) {
            defaultLocation = shared;
            relativePath = null;
        }

        private static ResourceLocation shared(String name) {
            return ResourceLocation.parse("gtpm:textures/gui/" + name + ".png");
        }

        /** Stable resource ID for textures without a legacy XML alias. */
        public ResourceLocation defaultLocation() {
            return defaultLocation;
        }

        private ResourceLocation location(UIPalette palette) {
            return relativePath == null ? defaultLocation : palette.textureRoot().withSuffix(relativePath);
        }
    }

    /** Texture resource and multiplicative ARGB tint. Preserve the role's slice margins and icon frames. */
    record Texture(ResourceLocation location, int tint) {

        public Texture {
            Objects.requireNonNull(location, "location");
        }

        public Texture(ResourceLocation location) {
            this(location, -1);
        }
    }

    /** Returns the artwork for one role. Delegate unmodified roles to the default ORE artwork. */
    default Texture texture(Sprite sprite, UIPalette palette) {
        if (sprite == Sprite.SELECTED || sprite == Sprite.SELECTED_HOVER || sprite == Sprite.SELECTED_DOWN) {
            int accent = palette.accentTint();
            if (accent != -1) {
                int tint = switch (sprite) {
                    case SELECTED_HOVER -> FastColor.ARGB32.lerp(0.15f, accent, -1);
                    case SELECTED_DOWN -> FastColor.ARGB32.multiply(accent, 0xFFE0E0E0);
                    default -> accent;
                };
                return new Texture(Sprite.BUTTON_DOWN.location(palette), tint);
            }
        }
        int tint = switch (sprite) {
            case SETTINGS -> palette.gearTint();
            case SLOT_DARK, NUMBER_BACKGROUND -> palette.recessTint();
            case CONFIG_ARROW, CONFIG_ARROW_DARK -> palette.surfaceTint();
            default -> sprite.relativePath == null ? -1 : palette.surfaceTint();
        };
        return new Texture(sprite.location(palette), tint);
    }

    /**
     * Supplies XML progress layers and slot overlays keyed by their original resource IDs.
     * Called once per registered palette at client setup. Unlisted images retain their original artwork.
     * Replacements must preserve the source dimensions and frame order for cropped textures.
     */
    default Map<ResourceLocation, Texture> recipeTextures(UIPalette palette) {
        return Map.of();
    }

    /** Vertical offset in GUI pixels for an icon on the resting or depressed face, within the original hit box. */
    default int buttonOffset(boolean pressed) {
        return pressed ? 2 : -1;
    }

    /** Client-side action face. Keep destructive actions distinct even when the palette replaces the accent. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture actionButton(UIPalette palette, boolean destructive, boolean enabled, boolean pressed) {
        if (!enabled) return tinted(OreSprites.BTN_DISABLED, palette.recessTint());
        if (destructive) {
            return tinted(pressed ? OreSprites.BTN_PRESSED_RED : OreSprites.BTN_DEFAULT_RED, palette.surfaceTint());
        }
        if (palette.accentTint() != -1) {
            return tinted(pressed ? OreSprites.BTN_PRESSED : OreSprites.BTN_DEFAULT, palette.accentTint());
        }
        return tinted(pressed ? OreSprites.BTN_PRESSED_GREEN : OreSprites.BTN_DEFAULT_GREEN, palette.surfaceTint());
    }

    /** Client-side switch artwork occupies the lower ten rows of a 24 by 14 track. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture switchTrack(UIPalette palette, boolean on) {
        return tinted(on ? OreSprites.SWITCH_ON : OreSprites.SWITCH_OFF, palette.surfaceTint());
    }

    /** Client-side ten-pixel thumb. Its position is controlled by the switch state. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture switchThumb(UIPalette palette, boolean on) {
        return tinted(on ? OreSprites.BTN_PRESSED_SMALL : OreSprites.BTN_DEFAULT_SMALL, palette.recessTint());
    }

    @OnlyIn(Dist.CLIENT)
    private static IGuiTexture tinted(IGuiTexture texture, int tint) {
        return tint == -1 ? texture : texture.copy().setColor(tint);
    }

    /** Called on the client when creating a text or numeric input field. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture fieldBackground(UIPalette palette) {
        return tinted(OreSprites.RECT2, palette.recessTint());
    }

    /** Called on the client when creating a field's focus overlay. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture fieldFocus(UIPalette palette) {
        return tinted(OreSprites.WHITE_BORDER, palette.accentTint());
    }
}
