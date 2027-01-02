package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.texture.GuiTextureMetadata;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
//import com.modularmc.gtpm.integration.emi.gui.EmiIngredient;
import com.modularmc.gtpm.integration.jei.gui.JeiIngredient;
import com.modularmc.gtpm.integration.xei.GTXEIIngredientRole;
import com.modularmc.gtpm.integration.xei.GTXEIIngredientRoleAdapter;
import com.modularmc.gtpm.integration.xei.handlers.item.CycleItemEntryHandler;

import com.lowdragmc.lowdraglib2.gui.slot.ItemResourceHandlerSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.IGUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.utils.XmlUtils;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NullMarked;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * LDLib2 item slot element for GTM recipe XML metadata.
 */
@NullMarked
@LDLRegister(name = GTPM.MOD_ID + "-item-slot", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTItemSlotElement extends ItemSlot {

    private final List<Runnable> extraChangeListeners = new ArrayList<>();
    private Predicate<ItemStack> canPlace = stack -> true;
    private Predicate<Player> canTake = player -> true;
    private IngredientIO ingredientIO = IngredientIO.NONE;
    private float xeiChance = 1.0f;
    private int xeiAmount = 1;
    private Supplier<Stream<ItemStack>> xeiStacks = this::getCurrentItemStream;
    private IGuiTexture contentOverlay = IGuiTexture.EMPTY;
    @Nullable
    private Runnable changeListener;
    @Nullable
    private BiConsumer<GTItemSlotElement, List<Component>> onAddedTooltips;

    public GTItemSlotElement() {
        getStyleBag().removeCandidates(PropertyRegistry.BACKGROUND, slot -> slot.origin() == StyleOrigin.DEFAULT);
        getSlotStyle().hoverOverlay(GuiTextures.HOVER_OVERLAY);
    }

    public GTItemSlotElement(ResourceHandler<ItemResource> itemHandler, int slotIndex) {
        this();
        bind(itemHandler, slotIndex);
    }

    @Override
    public GTItemSlotElement bind(ResourceHandler<ItemResource> handler, int index) {
        bindResourceSlot(handler, index, () -> true);
        if (handler instanceof CycleItemEntryHandler cycle) setCycleItemDisplay(cycle, index);
        return this;
    }

    protected final void bindResourceSlot(ResourceHandler<ItemResource> handler, int index, BooleanSupplier enabled) {
        bind(new ResourceSlot(handler, index, enabled));
    }

    @Override
    public GTItemSlotElement bind(Slot slot) {
        super.bind(slot);
        if (slot instanceof ItemResourceHandlerSlot resourceSlot) {
            applyItemHandlerSlotOptions();
            resourceSlot.addChangeListener(this::notifyChangeListeners);
        }
        return this;
    }

    public GTItemSlotElement setHandlerSlot(ResourceHandler<ItemResource> itemHandler, int slotIndex) {
        return bind(itemHandler, slotIndex);
    }

    public GTItemSlotElement setCycleItemDisplay(CycleItemEntryHandler handler, int slotIndex) {
        xeiStacks = () -> {
            var entry = handler.getEntry(slotIndex);
            return entry == null ? Stream.empty() : entry.getStacks().stream().filter(itemStack -> !itemStack.isEmpty());
        };
        return this;
    }

    public GTItemSlotElement setCanPutItems(boolean canPutItems) {
        return setCanPlace(stack -> canPutItems);
    }

    public GTItemSlotElement setCanTakeItems(boolean canTakeItems) {
        return setCanTake(player -> canTakeItems);
    }

    public GTItemSlotElement setCanPut(Predicate<ItemStack> canPut) {
        return setCanPlace(canPut);
    }

    public GTItemSlotElement setCanPlace(Predicate<ItemStack> canPlace) {
        this.canPlace = canPlace;
        applyItemHandlerSlotOptions();
        return this;
    }

    public GTItemSlotElement setCanTake(Predicate<Player> canTake) {
        this.canTake = canTake;
        applyItemHandlerSlotOptions();
        return this;
    }

    public GTItemSlotElement setChangeListener(Runnable changeListener) {
        this.changeListener = changeListener;
        return this;
    }

    public GTItemSlotElement addChangeListener(Runnable changeListener) {
        this.extraChangeListeners.add(changeListener);
        return this;
    }

    public GTItemSlotElement setIngredientIO(GTXEIIngredientRole ingredientRole) {
        return setIngredientIO(GTXEIIngredientRoleAdapter.toIngredientIO(ingredientRole));
    }

    public GTItemSlotElement setIngredientIO(IngredientIO ingredientIO) {
        this.ingredientIO = ingredientIO;
        return this;
    }

    public IngredientIO getIngredientIO() {
        return ingredientIO;
    }

    public GTItemSlotElement setXEIChance(float xeiChance) {
        this.xeiChance = xeiChance;
        return this;
    }

    public float getXEIChance() {
        return xeiChance;
    }

    public GTItemSlotElement setXEIAmount(int xeiAmount) {
        this.xeiAmount = xeiAmount;
        return this;
    }

    public GTItemSlotElement setXEIPossibleItems(Supplier<Stream<ItemStack>> xeiStacks) {
        this.xeiStacks = xeiStacks;
        return this;
    }

    public GTItemSlotElement setXEIPossibleItems(Stream<ItemStack> xeiStacks) {
        var items = xeiStacks.toList();
        return setXEIPossibleItems(items::stream);
    }

    public GTItemSlotElement setOnAddedTooltips(
                                                BiConsumer<GTItemSlotElement, List<Component>> onAddedTooltips) {
        this.onAddedTooltips = onAddedTooltips;
        return this;
    }

    public GTItemSlotElement setBackgroundTexture(IGuiTexture backgroundTexture) {
        getStyle().backgroundTexture(backgroundTexture);
        return this;
    }

    public GTItemSlotElement setContentOverlay(IGuiTexture contentOverlay) {
        this.contentOverlay = contentOverlay;
        return this;
    }

    /** Queries the current ghost filter without inserting into the menu slot. */
    public boolean canAcceptGhostItem(ItemStack stack) {
        return !stack.isEmpty() && getSlot().mayPlace(stack);
    }

    @Override
    public GTItemSlotElement xeiPhantom() {
        GTPM.runOnClient(() -> () -> {
            if (GTPM.MODS.isJEILoaded()) {
                JeiIngredient.ghostItem(this);
            }
//            if (GTPM.MODS.isEMILoaded()) {
//                EmiIngredient.ghostItem(this);
//            }
        });
        return this;
    }

    public GTItemSlotElement xeiRecipeIngredient() {
        return xeiRecipeIngredient(ingredientIO);
    }

    @Override
    public GTItemSlotElement xeiRecipeIngredient(IngredientIO io) {
        this.ingredientIO = io;
        addXEIRecipeIngredient(io, xeiStacks);
        return this;
    }

    public GTItemSlotElement xeiRecipeIngredient(GTXEIIngredientRole role) {
        return xeiRecipeIngredient(GTXEIIngredientRoleAdapter.toIngredientIO(role));
    }

    public GTItemSlotElement xeiRecipeIngredient(IngredientIO io, Stream<ItemStack> allPossibleItems) {
        this.ingredientIO = io;
        setXEIPossibleItems(allPossibleItems);
        addXEIRecipeIngredient(io, xeiStacks);
        return this;
    }

    public GTItemSlotElement xeiRecipeIngredient(GTXEIIngredientRole role, Stream<ItemStack> allPossibleItems) {
        return xeiRecipeIngredient(GTXEIIngredientRoleAdapter.toIngredientIO(role), allPossibleItems);
    }

    public GTItemSlotElement xeiRecipeIngredient(IngredientIO io,
                                                 Supplier<Stream<ItemStack>> allPossibleItems) {
        this.ingredientIO = io;
        this.xeiStacks = allPossibleItems;
        addXEIRecipeIngredient(io, allPossibleItems);
        return this;
    }

    public GTItemSlotElement xeiRecipeIngredient(GTXEIIngredientRole role,
                                                 Supplier<Stream<ItemStack>> allPossibleItems) {
        return xeiRecipeIngredient(GTXEIIngredientRoleAdapter.toIngredientIO(role), allPossibleItems);
    }

    @Override
    public GTItemSlotElement xeiRecipeSlot() {
        return xeiRecipeSlot(ingredientIO, xeiChance);
    }

    @Override
    public GTItemSlotElement xeiRecipeSlot(IngredientIO io, float chance) {
        this.ingredientIO = io;
        this.xeiChance = chance;
        addXEIRecipeSlot(io, () -> chance, () -> xeiAmount, xeiStacks);
        return this;
    }

    public GTItemSlotElement xeiRecipeSlot(GTXEIIngredientRole role, float chance) {
        return xeiRecipeSlot(GTXEIIngredientRoleAdapter.toIngredientIO(role), chance);
    }

    public GTItemSlotElement xeiRecipeSlot(IngredientIO io, float chance, int amount,
                                           Stream<ItemStack> allPossibleItems) {
        this.ingredientIO = io;
        this.xeiChance = chance;
        this.xeiAmount = amount;
        setXEIPossibleItems(allPossibleItems);
        addXEIRecipeSlot(io, () -> chance, () -> amount, xeiStacks);
        return this;
    }

    public GTItemSlotElement xeiRecipeSlot(GTXEIIngredientRole role, float chance, int amount,
                                           Stream<ItemStack> allPossibleItems) {
        return xeiRecipeSlot(GTXEIIngredientRoleAdapter.toIngredientIO(role), chance, amount, allPossibleItems);
    }

    public GTItemSlotElement xeiRecipeSlot(IngredientIO io, float chance, int amount,
                                           Supplier<Stream<ItemStack>> allPossibleItems) {
        this.ingredientIO = io;
        this.xeiChance = chance;
        this.xeiAmount = amount;
        this.xeiStacks = allPossibleItems;
        addXEIRecipeSlot(io, () -> chance, () -> amount, allPossibleItems);
        return this;
    }

    public GTItemSlotElement xeiRecipeSlot(GTXEIIngredientRole role, float chance, int amount,
                                           Supplier<Stream<ItemStack>> allPossibleItems) {
        return xeiRecipeSlot(GTXEIIngredientRoleAdapter.toIngredientIO(role), chance, amount, allPossibleItems);
    }

    @Override
    public List<Component> getFullTooltipTexts(boolean withItemTooltips) {
        var tooltips = super.getFullTooltipTexts(withItemTooltips && GTPM.isClientSide());
        if (onAddedTooltips != null) {
            onAddedTooltips.accept(this, tooltips);
        }
        return tooltips;
    }

    @Override
    protected void drawSlotOverlay(IGUIContext guiContext) {
        var overlay = getSlotStyle().slotOverlay();
        if (overlay == PropertyRegistry.SLOT_OVERLAY.initialValue) return;
        guiContext.drawTexture(overlay, 0, 0, 16, 16);
    }

    @Override
    public void drawBackgroundAdditional(IGUIContext guiContext) {
        super.drawBackgroundAdditional(guiContext);
        guiContext.drawTexture(contentOverlay, getContentX(), getContentY(), getContentWidth(), getContentHeight());
    }

    @Override
    public void loadXml(Element element) {
        super.loadXml(element);
        if (element.hasAttribute("legacy-background")) {
            getStyle().backgroundTexture(
                    GuiTextureMetadata.parseImageTexture(element.getAttribute("legacy-background")));
        }
        if (element.hasAttribute("legacy-overlay")) {
            slotStyle(style -> style.slotOverlay(
                    GuiTextureMetadata.parseImageTexture(element.getAttribute("legacy-overlay"))));
        }
        if (element.hasAttribute("draw-hover-overlay") && !XmlUtils.getAsBoolean(element, "draw-hover-overlay", true)) {
            slotStyle(style -> style.hoverOverlay(IGuiTexture.EMPTY));
        }
        if (element.hasAttribute("draw-hover-tips")) {
            slotStyle(style -> style.showItemTooltips(XmlUtils.getAsBoolean(element, "draw-hover-tips", true)));
        }
        if (element.hasAttribute("can-put-items")) {
            setCanPutItems(XmlUtils.getAsBoolean(element, "can-put-items", true));
        }
        if (element.hasAttribute("can-take-items")) {
            setCanTakeItems(XmlUtils.getAsBoolean(element, "can-take-items", true));
        }
    }

    private void applyItemHandlerSlotOptions() {
        if (getSlot() instanceof ItemResourceHandlerSlot itemHandlerSlot) {
            itemHandlerSlot.setCanPlace(canPlace);
            itemHandlerSlot.setCanTake(canTake);
        }
    }

    private void notifyChangeListeners() {
        if (changeListener != null) {
            changeListener.run();
        }
        extraChangeListeners.forEach(Runnable::run);
    }

    private void addXEIRecipeIngredient(IngredientIO io, Supplier<Stream<ItemStack>> allPossibleItems) {
        GTPM.runOnClient(() -> () -> {
            if (GTPM.MODS.isJEILoaded()) {
                JEISupport.recipeIngredient(this, io, allPossibleItems);
            }
//            if (GTPM.MODS.isEMILoaded()) {
//                EMISupport.recipeIngredient(this, io, allPossibleItems);
//            }
        });
    }

    private void addXEIRecipeSlot(IngredientIO io, Supplier<Float> chance, IntSupplier amount,
                                  Supplier<Stream<ItemStack>> allPossibleItems) {
        GTPM.runOnClient(() -> () -> {
            if (GTPM.MODS.isJEILoaded()) {
                JEISupport.recipeSlot(this, io, allPossibleItems);
            }
//            if (GTPM.MODS.isEMILoaded()) {
//                EMISupport.recipeSlot(this, chance, amount, allPossibleItems);
//            }
        });
    }

    private Stream<ItemStack> getCurrentItemStream() {
        var itemStack = getValue();
        return itemStack.isEmpty() ? Stream.empty() : Stream.of(itemStack);
    }

    private static final class ResourceSlot extends ItemResourceHandlerSlot {

        private final BooleanSupplier enabled;

        private ResourceSlot(ResourceHandler<ItemResource> handler, int index, BooleanSupplier enabled) {
            super(handler, index);
            this.enabled = enabled;
        }

        @Override
        public boolean isActive() {
            return enabled.getAsBoolean() && super.isActive();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return enabled.getAsBoolean() && super.mayPlace(stack);
        }

        @Override
        public boolean mayPickup(@Nullable Player player) {
            return enabled.getAsBoolean() && super.mayPickup(player);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            // LDLib's default probe takes out the occupant. Transfer reports capacity independently of contents.
            return (int) Math.min(stack.getMaxStackSize(),
                    getItemHandler().getCapacityAsLong(getContainerSlot(), ItemResource.of(stack)));
        }

        @Override
        public ItemStack safeInsert(ItemStack stack, int amount) {
            if (!mayPlace(stack)) return stack;
            var handler = getItemHandler();
            int index = getContainerSlot();
            long limit = Math.min(Math.min(amount, stack.getCount()),
                    stack.getMaxStackSize() - handler.getAmountAsLong(index));
            if (limit <= 0) return stack;
            int accepted;
            try (var transaction = Transaction.openRoot()) {
                accepted = handler.insert(index, ItemResource.of(stack), (int) limit, transaction);
                if (accepted == 0) return stack;
                transaction.commit();
            }
            stack.shrink(accepted);
            setChanged();
            return stack;
        }
    }
}
