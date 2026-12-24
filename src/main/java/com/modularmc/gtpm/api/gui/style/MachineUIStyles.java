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

/** Client-local machine artwork. Registrations never change machine layout, menu slots or network data. */
@NullMarked
public final class MachineUIStyles {

    private static final ResourceLocation ORE = ResourceLocation.parse("gtpm:ore");
    private static final ResourceLocation LIGHT = ResourceLocation.parse("gtpm:light");
    private static final ResourceLocation DARK = ResourceLocation.parse("gtpm:dark");
    private static final UIStyle ORE_STYLE = new UIStyle() {};

    private static volatile MachineUIStyles registry = new MachineUIStyles(new RegisterEvent());
    private static boolean initialized;
    private final Map<ResourceLocation, Map<ResourceLocation, Appearance>> styles;
    private volatile @Nullable Selection selected;

    private MachineUIStyles(RegisterEvent event) {
        var variants = new LinkedHashMap<ResourceLocation, Map<ResourceLocation, Appearance>>();
        event.styles.forEach((id, style) -> {
            var colors = new LinkedHashMap<ResourceLocation, Appearance>();
            event.palettes.forEach((color, palette) -> colors.put(color, new Appearance(style, palette)));
            variants.put(id, Map.copyOf(colors));
        });
        styles = Map.copyOf(variants);
    }

    /** Called once on the client setup work queue after all mod listeners are attached. */
    @ApiStatus.Internal
    public static void init() {
        if (initialized) throw new IllegalStateException("Machine UI styles already initialized");
        initialized = true;
        RegisterEvent event = new RegisterEvent();
        try {
            ModLoader.postEventWrapContainerInModOrder(event);
        } finally {
            event.closed = true;
        }
        registry = new MachineUIStyles(event);
    }

    /** The style IDs that may be used in client.uiStyle after client setup. */
    public static Set<ResourceLocation> styleIds() {
        return registry.styles.keySet();
    }

    /** The palette IDs that may be used in client.uiPalette after client setup. */
    public static Set<ResourceLocation> paletteIds() {
        return registry.styles.get(ORE).keySet();
    }

    public static UIPalette palette() {
        return registry.current().palette;
    }

    public static UIStyle style() {
        return registry.current().style;
    }

    public static Texture texture(Sprite sprite) {
        return registry.current().textures[sprite.ordinal()];
    }

    private Appearance current() {
        var client = GTPMConfigHolder.INSTANCE.client;
        String style = client.uiStyle;
        String palette = client.uiPalette;
        Selection cached = selected;
        if (cached != null && Objects.equals(cached.style, style) && Objects.equals(cached.palette, palette)) {
            return cached.appearance;
        }
        var variants = styles.get(resolve(style, styles.keySet(), ORE));
        ResourceLocation color = resolve(palette, variants.keySet(), LIGHT);
        Appearance appearance = variants.get(color);
        selected = new Selection(style, palette, appearance);
        return appearance;
    }

    private static ResourceLocation resolve(@Nullable String value, Set<ResourceLocation> ids,
                                            ResourceLocation fallback) {
        var id = value == null || value.indexOf(':') <= 0 ? null : ResourceLocation.tryParse(value);
        if (id != null && ids.contains(id)) return id;
        LogUtils.getLogger().warn("Unknown machine UI option '{}', using {}. Registered IDs: {}", value, fallback, ids);
        return fallback;
    }

    private record Selection(@Nullable String style, @Nullable String palette, Appearance appearance) {}

    private static final class Appearance {

        private final UIStyle style;
        private final UIPalette palette;
        private final Texture[] textures = new Texture[Sprite.values().length];

        private Appearance(UIStyle style, UIPalette palette) {
            this.style = style;
            this.palette = palette;
            for (Sprite sprite : Sprite.values()) {
                textures[sprite.ordinal()] = Objects.requireNonNull(style.texture(sprite, palette));
            }
        }
    }

    /**
     * Client mod-bus event. Register a style, a palette or both using IDs in your own namespace.
     * Registration is only valid during dispatch. Duplicate IDs fail at registration, including built-ins.
     */
    public static final class RegisterEvent extends Event implements IModBusEvent {

        private final Map<ResourceLocation, UIStyle> styles = new LinkedHashMap<>();
        private final Map<ResourceLocation, UIPalette> palettes = new LinkedHashMap<>();
        private boolean closed;

        private RegisterEvent() {
            registerStyle(ORE, ORE_STYLE);
            registerPalette(LIGHT, UIPalette.LIGHT);
            registerPalette(DARK, UIPalette.DARK);
        }

        /** Register an immutable style for all available palettes. */
        public void registerStyle(ResourceLocation id, UIStyle style) {
            register(styles, id, style);
        }

        /** Register a palette independently of the styles present at this point in the event. */
        public void registerPalette(ResourceLocation id, UIPalette palette) {
            register(palettes, id, palette);
        }

        private <T> void register(Map<ResourceLocation, T> entries, ResourceLocation id, T value) {
            if (closed) throw new IllegalStateException("Machine UI registration is closed");
            if (entries.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(value)) != null) {
                throw new IllegalArgumentException("Duplicate machine UI registration: " + id);
            }
        }
    }
}
