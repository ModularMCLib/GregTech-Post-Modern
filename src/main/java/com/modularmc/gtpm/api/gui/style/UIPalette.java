package com.modularmc.gtpm.api.gui.style;

import net.minecraft.util.FastColor;

import org.jspecify.annotations.NullMarked;

/**
 * Immutable machine UI colors. All tints and text colors are ARGB. White leaves a texture unchanged.
 * The dark flag selects the contrast family for artwork, voltage tiers and directional labels.
 * A colored accent uses a neutral button face so it can change hue independently of the panel.
 */
@NullMarked
public record UIPalette(boolean dark, int surfaceTint, int accentTint, int textColor) {

    public static final UIPalette LIGHT = new UIPalette(false, -1, -1, 0xFF202020);
    public static final UIPalette DARK = new UIPalette(true, -1, -1, 0xFFE4E8EB);

    private static final int[] LIGHT_TIERS = {
            0x45474B, 0x414851, 0x006583, 0x9A5100, 0x773D92, 0x1D4199, 0xA23178, 0xA32329,
            0x006869, 0x77131B, 0x1D6723, 0x16531C, 0x856000, 0x2049A0, 0xA31D1D
    };
    private static final int[] DARK_TIERS = {
            0xACB4C0, 0xD0D5D8, 0x55FFFF, 0xFFAA00, 0xDA8EFA, 0x859CFF, 0xFF8AFF, 0xFF6666,
            0x7ED6EC, 0xFF7777, 0x7DFF8A, 0x62DE83, 0xFFFF65, 0x9DABFF, 0xFF6666
    };

    public int recipeBackground() {
        return FastColor.ARGB32.multiply(dark ? 0xFF282F3C : 0xFFC6C6C6, surfaceTint);
    }

    public int sceneBackground() {
        return FastColor.ARGB32.multiply(dark ? 0xFF202A30 : 0xFFB4B4B4, surfaceTint);
    }

    public int itemLabel() {
        return dark ? 0xFFFFCC80 : 0xFF904300;
    }

    public int fluidLabel() {
        return dark ? 0xFF7ADEFF : 0xFF07557D;
    }

    public int gearTint() {
        return dark ? -1 : 0xFF65737C;
    }

    public int tierColor(int tier) {
        return (dark ? DARK_TIERS : LIGHT_TIERS)[tier];
    }
}
