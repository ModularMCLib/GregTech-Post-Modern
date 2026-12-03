package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.texture.ColorBorderTexture;
import com.modularmc.gtpm.api.gui.texture.ColorRectTexture;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.EncodedPatternItem;
import appeng.items.misc.WrappedGenericStack;

import java.util.function.BooleanSupplier;

/**
 * Item-handler slot that keeps an encoded AE2 pattern as its value while rendering the pattern's primary output.
 */
public final class AEPatternViewSlotElement extends GTItemSlotElement {

    // AE2 19.2's SLOT_BACKGROUND and BACKGROUND_ENCODED_PATTERN sprites.
    private static final ResourceLocation AE2_SLOT_ATLAS = ResourceLocation.fromNamespaceAndPath("ae2",
            "textures/guis/states.png");
    private static final SpriteTexture SLOT_FRAME = SpriteTexture.of(AE2_SLOT_ATLAS).setSprite(192, 192, 18, 18);
    private static final SpriteTexture EMPTY_PATTERN = SpriteTexture.of(AE2_SLOT_ATLAS).setSprite(240, 112, 16, 16);
    private static final IGuiTexture HOVER = GuiTextures.group(new ColorRectTexture(0x669CD3FF),
            new ColorBorderTexture(1, 0xFFDAFFFF));

    private final Level level;

    /**
     * Binds one encoded-pattern slot and routes authoritative handler changes back to the owning Pattern Buffer.
     */
    public AEPatternViewSlotElement(IItemHandlerModifiable patternInventory, int slotIndex, Level level,
                                    Runnable changeListener) {
        this(patternInventory, slotIndex, level, changeListener, () -> true);
    }

    /**
     * Binds a pattern slot whose server-side insertion and extraction stay scoped to one validated opening.
     */
    public AEPatternViewSlotElement(IItemHandlerModifiable patternInventory, int slotIndex, Level level,
                                    Runnable changeListener, BooleanSupplier openingValid) {
        super(patternInventory, slotIndex);
        this.level = level;
        setCanPlace(stack -> openingValid.getAsBoolean() && stack.getItem() instanceof EncodedPatternItem<?>);
        setCanTake(player -> openingValid.getAsBoolean());
        setChangeListener(changeListener);
        getStyle().backgroundTexture(SLOT_FRAME);
        slotStyle(style -> style
                .slotOverlay(EMPTY_PATTERN)
                .hoverOverlay(HOVER)
                .showSlotOverlayOnlyEmpty(true));
    }

    /**
     * Returns the stack rendered for the current encoded pattern without replacing the real slot value.
     */
    public ItemStack getDisplayStack() {
        return displayStack(getValue());
    }

    @Override
    protected void drawItemStack(GUIContext guiContext, ItemStack itemStack) {
        super.drawItemStack(guiContext, displayStack(itemStack));
    }

    private ItemStack displayStack(ItemStack pattern) {
        if (!(pattern.getItem() instanceof EncodedPatternItem<?> encodedPattern)) {
            return pattern;
        }
        if (level.isClientSide()) {
            ItemStack output = encodedPattern.getOutput(pattern);
            return output.isEmpty() ? pattern : output;
        }
        var details = PatternDetailsHelper.decodePattern(pattern, level);
        if (details == null) {
            return pattern;
        }
        var output = details.getPrimaryOutput();
        return output.what() instanceof AEItemKey itemKey ?
                itemKey.toStack() : WrappedGenericStack.wrap(output.what(), 0);
    }
}
