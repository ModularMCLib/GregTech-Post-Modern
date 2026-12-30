package com.modularmc.gtpm.api.gui.style;

import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;
import com.modularmc.gtpm.api.gui.style.UIStyle.Texture;
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.resources.ResourceLocation;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

/** Client-local machine artwork. Registrations never change machine layout, menu slots or network data. */
@NullMarked
public final class MachineUIStyles {

    private static final Map<ResourceLocation, StyleRegistration> STYLES = new Object2ObjectOpenHashMap<>();
    private static final Map<ResourceLocation, Map<ResourceLocation, UIPalette>> PALETTES = new Object2ObjectOpenHashMap<>();

    public static final ResourceLocation ORE = REGISTRATE.uiStyle("ore", new UIStyle() {})
            .defaultPalette("light").register();
    public static final ResourceLocation LIGHT = REGISTRATE.uiPalette("light", UIPalette.LIGHT)
            .forStyle(ORE).register();
    public static final ResourceLocation DARK = REGISTRATE.uiPalette("dark", UIPalette.DARK)
            .forStyle(ORE).register();

    // Common menu construction also needs the built-in appearance before client setup.
    private static MachineUIStyles registry = new MachineUIStyles();
    private final Map<ResourceLocation, Variants> styles;
    private @Nullable Selection selected;

    private MachineUIStyles() {
        var variants = new Object2ObjectOpenHashMap<ResourceLocation, Variants>();
        for (var id : PALETTES.keySet()) {
            if (!STYLES.containsKey(id)) throw new IllegalArgumentException("Unknown machine UI style: " + id);
        }
        STYLES.forEach((id, definition) -> {
            var palettes = PALETTES.get(id);
            if (palettes == null || !palettes.containsKey(definition.defaultPalette)) {
                throw new IllegalArgumentException(
                        "Missing default palette " + definition.defaultPalette + " for " + id);
            }
            var colors = new Object2ObjectOpenHashMap<ResourceLocation, Appearance>();
            palettes.forEach((color, palette) -> colors.put(color, new Appearance(definition.style, palette)));
            variants.put(id, new Variants(definition.defaultPalette, Map.copyOf(colors)));
        });
        styles = Map.copyOf(variants);
    }

    /** Resolve the registered bindings once on the client setup work queue. */
    @ApiStatus.Internal
    public static void init() {
        registry = new MachineUIStyles();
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

    /** Additional client tint shared by the machine window, its title and its side tabs. */
    public static int windowTint() {
        return Long.decode(GTPMConfigHolder.INSTANCE.client.defaultUIColor).intValue() | 0xFF000000;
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

    /** A style declares its fallback by ID so palette registration order does not affect the selection. */
    public record StyleBuilder(GTRegistrate registrate, ResourceLocation id, UIStyle style) {

        public StyleRegistration defaultPalette(String name) {
            return defaultPalette(registrate.makeResourceLocation(name));
        }

        public StyleRegistration defaultPalette(ResourceLocation palette) {
            return new StyleRegistration(id, style, palette);
        }
    }

    public record StyleRegistration(ResourceLocation id, UIStyle style, ResourceLocation defaultPalette) {

        /** Register during the mod's registration phase. Duplicate style IDs are rejected. */
        public ResourceLocation register() {
            if (STYLES.putIfAbsent(id, this) != null) {
                throw new IllegalArgumentException("Duplicate machine UI style: " + id);
            }
            return id;
        }
    }

    /** Palettes are scoped to a single style. Its definition may be registered later in the same phase. */
    public record PaletteBuilder(ResourceLocation id, UIPalette palette) {

        public PaletteRegistration forStyle(ResourceLocation style) {
            return new PaletteRegistration(id, palette, style);
        }
    }

    public record PaletteRegistration(ResourceLocation id, UIPalette palette, ResourceLocation style) {

        /** Register during the mod's registration phase. Duplicate IDs within the same style are rejected. */
        public ResourceLocation register() {
            var colors = PALETTES.computeIfAbsent(style, key -> new Object2ObjectOpenHashMap<>());
            if (colors.putIfAbsent(id, palette) != null) {
                throw new IllegalArgumentException("Duplicate machine UI palette " + id + " for style " + style);
            }
            return id;
        }
    }
}
