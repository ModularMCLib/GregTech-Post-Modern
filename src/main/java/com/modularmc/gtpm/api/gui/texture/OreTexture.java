package com.modularmc.gtpm.api.gui.texture;

import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.config.GTPMConfigHolder.ClientConfigs.UITheme;

import net.minecraft.resources.ResourceLocation;

/**
 * Fixed-pixel ORE surfaces. Keep the original resource ID for saved recipe XML and choose the palette
 * only when rendering, after the client configuration has loaded.
 */
public final class OreTexture extends ResourceBorderTexture {

    private final ResourceLocation light;
    private final ResourceLocation dark;

    public OreTexture(String name, int size, int border) {
        this(name, "gtpm:textures/gui/base/" + name + ".png", size, border);
    }

    public OreTexture(String name, String id, int size, int border) {
        super(id, size, size, border, border);
        light = ResourceLocation.parse("gtpm:textures/gui/ore/light/" + name + ".png");
        dark = ResourceLocation.parse("gtpm:textures/gui/ore/dark/" + name + ".png");
    }

    private OreTexture(OreTexture source) {
        super(source.imageLocation.toString(), source.imageSize.width, source.imageSize.height,
                source.borderSize.width, source.borderSize.height);
        light = source.light;
        dark = source.dark;
        source.copyStyleTo(this);
    }

    @Override
    public OreTexture copy() {
        return new OreTexture(this);
    }

    @Override
    ResourceLocation renderLocation() {
        return isDark() ? dark : light;
    }

    public static boolean isDark() {
        return GTPMConfigHolder.INSTANCE.client.uiTheme == UITheme.DARK;
    }

    public static int textColor() {
        return isDark() ? 0xFFE4E8EB : 0xFF202020;
    }
}
