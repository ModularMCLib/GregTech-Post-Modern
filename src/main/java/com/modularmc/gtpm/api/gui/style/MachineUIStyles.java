package com.modularmc.gtpm.api.gui.style;

import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;
import com.modularmc.gtpm.api.gui.style.UIStyle.Texture;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.event.IModBusEvent;

import com.mojang.logging.LogUtils;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/** Client-local machine artwork. Registrations never change machine layout, menu slots or network data. */
@NullMarked
public final class MachineUIStyles {

    private static final ResourceLocation ORE = ResourceLocation.parse("gtpm:ore");
    private static final ResourceLocation LIGHT = ResourceLocation.parse("gtpm:light");
    private static final ResourceLocation DARK = ResourceLocation.parse("gtpm:dark");
    private static final UIStyle ORE_STYLE = new UIStyle() {};

    private static volatile MachineUIStyles registry = new MachineUIStyles(new RegisterEvent());
    private final Map<ResourceLocation, Variants> styles;
    private volatile @Nullable Selection selected;

    private MachineUIStyles(RegisterEvent event) {
        var variants = new LinkedHashMap<ResourceLocation, Variants>();
        event.palettes.forEach((id, palettes) -> {
            var definition = event.styles.get(id);
            if (definition == null) {
                throw new IllegalArgumentException("Palettes " + palettes.keySet() + " target unknown UI style " + id);
            }
            var colors = new LinkedHashMap<ResourceLocation, Appearance>();
            palettes.forEach((color, palette) -> colors.put(color, new Appearance(definition.style, palette)));
            variants.put(id, new Variants(definition.defaultPalette, Map.copyOf(colors)));
        });
        styles = Map.copyOf(variants);
    }

    /** Called once on the client setup work queue after all mod listeners are attached. */
    @ApiStatus.Internal
    public static void init() {
        RegisterEvent event = new RegisterEvent();
        ModLoader.postEventWrapContainerInModOrder(event);
        registry = new MachineUIStyles(event);
    }

    /** The style IDs that may be used in client.uiStyle after client setup. */
    public static Set<ResourceLocation> styleIds() {
        return registry.styles.keySet();
    }

    /** The immutable set of palette IDs for the active style, including any style fallback. */
    public static Set<ResourceLocation> paletteIds() {
        return registry.current().paletteIds;
    }

    /** Lists supported palettes without changing the selection. An unknown style has no palettes. */
    public static Set<ResourceLocation> paletteIds(ResourceLocation styleId) {
        var variants = registry.styles.get(styleId);
        return variants == null ? Set.of() : variants.palettes.keySet();
    }

    public static UIPalette palette() {
        return registry.current().appearance.palette;
    }

    public static UIStyle style() {
        return registry.current().appearance.style;
    }

    /** Run synchronously with one matching pair, even if the client configuration reloads during widget setup. */
    public static void withStyle(BiConsumer<UIStyle, UIPalette> action) {
        var appearance = registry.current().appearance;
        action.accept(appearance.style, appearance.palette);
    }

    public static Texture texture(Sprite sprite) {
        return registry.current().appearance.textures[sprite.ordinal()];
    }

    /** Returns the current client override for an XML recipe layer, or null to draw its source. */
    public static @Nullable Texture recipeTexture(ResourceLocation source) {
        return registry.current().appearance.recipeTextures.get(source);
    }

    private Selection current() {
        var client = GTPMConfigHolder.INSTANCE.client;
        String style = client.uiStyle;
        String palette = client.uiPalette;
        Selection cached = selected;
        if (cached != null && Objects.equals(cached.style, style) && Objects.equals(cached.palette, palette)) {
            return cached;
        }
        var styleId = resolve("style", style, styles.keySet(), ORE);
        var variants = styles.get(styleId);
        var paletteIds = variants.palettes.keySet();
        ResourceLocation color = resolve("palette for " + styleId, palette, paletteIds, variants.defaultPalette);
        var selection = new Selection(style, palette, paletteIds, variants.palettes.get(color));
        selected = selection;
        return selection;
    }

    private static ResourceLocation resolve(String option, @Nullable String value, Set<ResourceLocation> ids,
                                            ResourceLocation fallback) {
        var id = value == null || value.indexOf(':') <= 0 ? null : ResourceLocation.tryParse(value);
        if (id != null && ids.contains(id)) return id;
        LogUtils.getLogger().warn("Unsupported machine UI {} '{}', using {}. Available IDs: {}", option, value,
                fallback, ids);
        return fallback;
    }

    private record Variants(ResourceLocation defaultPalette, Map<ResourceLocation, Appearance> palettes) {}

    private record Selection(@Nullable String style, @Nullable String palette, Set<ResourceLocation> paletteIds,
                             Appearance appearance) {}

    private static final class Appearance {

        private final UIStyle style;
        private final UIPalette palette;
        private final Texture[] textures = new Texture[Sprite.values().length];
        private final Map<ResourceLocation, Texture> recipeTextures;

        private Appearance(UIStyle style, UIPalette palette) {
            this.style = style;
            this.palette = palette;
            recipeTextures = Map.copyOf(style.recipeTextures(palette));
            for (Sprite sprite : Sprite.values()) {
                textures[sprite.ordinal()] = Objects.requireNonNull(style.texture(sprite, palette));
            }
        }
    }

    /**
     * Register immutable styles and their palettes on the client mod bus during setup.
     * Only registrations made during dispatch are included in the published snapshot.
     */
    public static final class RegisterEvent extends Event implements IModBusEvent {

        private record StyleDefinition(UIStyle style, ResourceLocation defaultPalette) {}

        private final Map<ResourceLocation, StyleDefinition> styles = new LinkedHashMap<>();
        private final Map<ResourceLocation, Map<ResourceLocation, UIPalette>> palettes = new LinkedHashMap<>();

        private RegisterEvent() {
            registerStyle(ORE, ORE_STYLE, LIGHT, UIPalette.LIGHT);
            registerPalette(ORE, DARK, UIPalette.DARK);
        }

        /**
         * Register a unique style with its required fallback palette. Duplicate IDs are rejected.
         * A missing or unsupported client.uiPalette uses this palette without changing the selected style.
         */
        public void registerStyle(ResourceLocation id, UIStyle style, ResourceLocation defaultPaletteId,
                                  UIPalette defaultPalette) {
            Objects.requireNonNull(style);
            if (styles.containsKey(id)) throw new IllegalArgumentException("Duplicate machine UI style: " + id);
            registerPalette(id, defaultPaletteId, defaultPalette);
            styles.put(id, new StyleDefinition(style, defaultPaletteId));
        }

        /**
         * Add a palette only to the given style. Its ID must be unique within that style.
         * The target style may register later in the same event, but must exist when dispatch finishes.
         */
        public void registerPalette(ResourceLocation styleId, ResourceLocation id, UIPalette palette) {
            Objects.requireNonNull(id);
            Objects.requireNonNull(palette);
            var colors = palettes.computeIfAbsent(Objects.requireNonNull(styleId), key -> new LinkedHashMap<>());
            if (colors.putIfAbsent(id, palette) != null) {
                throw new IllegalArgumentException("Duplicate machine UI palette " + id + " for style " + styleId);
            }
        }
    }
}
