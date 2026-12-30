package com.modularmc.gtpm.api.gui.style;

import com.modularmc.gtpm.api.GTValues;

import net.minecraft.resources.ResourceLocation;

import com.google.common.primitives.ImmutableIntArray;
import lombok.Builder;
import org.jspecify.annotations.NullMarked;

/**
 * Immutable machine colors. Use {@code LIGHT.toBuilder()} or {@code DARK.toBuilder()} to override individual
 * roles before registration. The texture root selects the base artwork. Colors are ARGB except for the
 * RGB tier labels from ULV through MAX. White tints preserve the original artwork.
 */
@NullMarked
@Builder(toBuilder = true, builderMethodName = "")
public record UIPalette(ResourceLocation textureRoot, int surfaceTint, int accentTint, int textColor,
                        int frameTint, int slotBorderTint, int recipeBackground, int sceneBackground, int recessTint,
                        int hoverColor, int selectionBorder, int gearTint, int itemLabel, int fluidLabel,
                        int successColor, int dangerColor, int errorColor, ImmutableIntArray tierColors) {

    public static final UIPalette LIGHT = new UIPaletteBuilder()
            .textureRoot(ResourceLocation.parse("gtpm:textures/gui/ore/light"))
            .surfaceTint(-1).accentTint(-1).textColor(0xFF202020)
            .frameTint(-1).slotBorderTint(-1)
            .recipeBackground(0xFFC6C6C6).sceneBackground(0xFFB4B4B4).recessTint(-1)
            .hoverColor(0x80FFFFFF).selectionBorder(0xFF116FB5).gearTint(0xFF65737C)
            .itemLabel(0xFF904300).fluidLabel(0xFF07557D)
            .successColor(0xFF245D15).dangerColor(0xFF982520).errorColor(0xFF990000)
            .tierColors(ImmutableIntArray.of(
                    0x45474B, 0x414851, 0x006583, 0x9A5100, 0x773D92, 0x1D4199, 0xA23178, 0xA32329,
                    0x006869, 0x77131B, 0x1D6723, 0x16531C, 0x856000, 0x2049A0, 0xA31D1D))
            .build();
    public static final UIPalette DARK = new UIPaletteBuilder()
            .textureRoot(ResourceLocation.parse("gtpm:textures/gui/ore/dark"))
            .surfaceTint(-1).accentTint(-1).textColor(0xFFE4E8EB)
            .frameTint(0xFF68737E).slotBorderTint(0xFFADB9C0)
            .recipeBackground(0xFF282F3C).sceneBackground(0xFF202A30).recessTint(0xFF8195A8)
            .hoverColor(0x609DCFFF).selectionBorder(0xFF86CFFF).gearTint(-1)
            .itemLabel(0xFFFFCC80).fluidLabel(0xFF7ADEFF)
            .successColor(0xFF93EB85).dangerColor(0xFFFF9388).errorColor(0xFFFF7777)
            .tierColors(ImmutableIntArray.of(
                    0xACB4C0, 0xD0D5D8, 0x55FFFF, 0xFFAA00, 0xDA8EFA, 0x859CFF, 0xFF8AFF, 0xFF6666,
                    0x7ED6EC, 0xFF7777, 0x7DFF8A, 0x62DE83, 0xFFFF65, 0x9DABFF, 0xFF6666))
            .build();

    public UIPalette {
        if (tierColors.length() != GTValues.MAX + 1) {
            throw new IllegalArgumentException("Expected one tier color per voltage from ULV through MAX");
        }
    }

    public int tierColor(int tier) {
        return tierColors.get(tier);
    }
}
