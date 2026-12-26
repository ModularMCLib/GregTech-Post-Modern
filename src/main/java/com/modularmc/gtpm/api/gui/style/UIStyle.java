package com.modularmc.gtpm.api.gui.style;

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
 * Artwork for the existing machine layout. Register an immutable implementation during
 * {@link MachineUIStyles.RegisterEvent}. Overrides may replace just the sprites they own.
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
        REFUND(shared("ore/icon/refund"));

        private final ResourceLocation light;
        private final @Nullable ResourceLocation dark;

        private Sprite(String name) {
            light = shared("ore/light/" + name);
            dark = shared("ore/dark/" + name);
        }

        private Sprite(ResourceLocation shared) {
            light = shared;
            dark = null;
        }

        private static ResourceLocation shared(String name) {
            return ResourceLocation.parse("gtpm:textures/gui/" + name + ".png");
        }

        /** Stable resource ID for textures without a legacy XML alias. */
        public ResourceLocation defaultLocation() {
            return light;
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
                return new Texture(Sprite.BUTTON_DOWN.light, tint);
            }
        }
        if (sprite == Sprite.SETTINGS) return new Texture(sprite.light, palette.gearTint());
        if (sprite.dark == null) return new Texture(sprite.light);
        return new Texture(palette.dark() ? sprite.dark : sprite.light, palette.surfaceTint());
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

    /** Called on the client when creating a numeric input field. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture fieldBackground(UIPalette palette) {
        return OreSprites.RECT2;
    }

    /** Called on the client when creating a numeric input field's focus overlay. */
    @OnlyIn(Dist.CLIENT)
    default IGuiTexture fieldFocus(UIPalette palette) {
        return OreSprites.WHITE_BORDER;
    }
}
