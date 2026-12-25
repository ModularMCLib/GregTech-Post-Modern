package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.content.IContentSerializer;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;
import com.modularmc.gtpm.api.recipe.ui.GTRecipeTypeUI;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.utils.codec.DispatchedMapCodec;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.*;

/**
 * Used to detect whether a machine has a certain capability.
 */
public abstract class RecipeCapability<T> {

    // spotless:off
    public static final Codec<RecipeCapability<?>> DIRECT_CODEC = GTPM.GTCEU_ID
                    .comapFlatMap(
                            id -> GTRegistries.RECIPE_CAPABILITIES.getHolder(id)
                                    .map(DataResult::success)
                                    .orElseGet(() -> DataResult.error(() -> "Unknown registry key in " + GTRegistries.RECIPE_CAPABILITY_REGISTRY + ": " + id)),
                            (Holder.Reference<RecipeCapability<?>> holder) -> holder.key().location()
                    )
            .flatComapMap(Holder.Reference::value, cap -> safeReference(GTRegistries.RECIPE_CAPABILITIES.wrapAsHolder(cap)));
    public static final Codec<Reference2ObjectMap<RecipeCapability<?>, List<Content>>> CODEC = new DispatchedMapCodec<>(
            RecipeCapability.DIRECT_CODEC,
            RecipeCapability::contentCodec);
    public static final Comparator<RecipeCapability<?>> COMPARATOR = Comparator.comparingInt(o -> o.sortIndex);
    // spotless:on

    public final String name;
    public final int color;
    public final boolean doRenderSlot;
    public final int sortIndex;
    public final IContentSerializer<T> serializer;

    protected RecipeCapability(String name, int color, boolean doRenderSlot, int sortIndex,
                               IContentSerializer<T> serializer) {
        this.name = name;
        this.color = color;
        this.doRenderSlot = doRenderSlot;
        this.sortIndex = sortIndex;
        this.serializer = serializer;
    }

    public static Codec<List<Content>> contentCodec(RecipeCapability<?> capability) {
        return Content.codec(capability).listOf();
    }

    /** Return a scaled value, leaving the shared ingredient or numeric value untouched. */
    public abstract T copyWithModifier(T content, ContentModifier modifier);

    // Content is paired with this capability by the recipe's typed builder or decoder.
    @SuppressWarnings("unchecked")
    public final T copyContent(Object content, ContentModifier modifier) {
        return copyWithModifier((T) content, modifier);
    }

    /** Converts a recipe builder input to this capability's content type. */
    public T of(Object o) {
        return serializer.of(o);
    }

    public String slotName(IO io) {
        return "%s_%s".formatted(name, io.name().toLowerCase(Locale.ROOT));
    }

    public String slotName(IO io, int index) {
        return "%s_%s_%s".formatted(name, io.name().toLowerCase(Locale.ROOT), index);
    }

    public MutableComponent getName() {
        return Component.translatable("recipe.capability.%s.name".formatted(name));
    }

    public MutableComponent getColoredName() {
        return getName().withStyle(style -> style.withColor(this.color));
    }

    public boolean isRecipeSearchFilter() {
        return false;
    }

    public List<Object> compressIngredients(@Unmodifiable Collection<Object> ingredients) {
        return new ObjectArrayList<>(ingredients);
    }

    public @Nullable List<AbstractMapIngredient> getDefaultMapIngredient(Object object) {
        return null;
    }

    /**
     * Does the recipe test if this capability is workable? if not, you should test validity somewhere else.
     */
    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean doMatchInRecipe() {
        return true;
    }

    /**
     * Calculate the maximum parallel amount based on the output space of the holder
     *
     * @param holder        the {@link IRecipeCapabilityHolder} that contains all the inputs and outputs of the machine.
     * @param recipe        the recipe from which we get the input to product ratio
     * @param maxMultiplier the upper bound on the multiplier, see {@link #getMaxParallelByInput}
     * @param tick          whether to check regular outputs or tick outputs
     * @return the amount of times a {@link GTRecipe} outputs can be merged into an inventory without voiding products.
     */
    public long limitMaxParallelByOutput(IRecipeCapabilityHolder holder, GTRecipe recipe, long maxMultiplier,
                                         boolean tick) {
        return maxMultiplier;
    }

    /**
     * Finds the maximum number of GTRecipes that can be performed at the same time based on the contents of input
     * inventories
     *
     * @param holder The {@link IRecipeCapabilityHolder} that contains all the inputs and outputs of the machine.
     * @param recipe The {@link GTRecipe} for which to find the maximum that can be run simultaneously
     * @param limit  The hard limit on the amount of recipes that can be performed at one time
     * @param tick   whether to check regular outputs or tick outputs
     * @return The Maximum number of GTRecipes that can be performed at a single time based on the available Items
     */
    public long getMaxParallelByInput(IRecipeCapabilityHolder holder, GTRecipe recipe, long limit, boolean tick) {
        return limit;
    }

    public boolean doAddGuiSlots() {
        return isRecipeSearchFilter();
    }

    /**
     * Item stacks to index for one custom recipe entry in JEI and EMI. Called during client recipe indexing,
     * which may run off the render thread. Return read-only stacks and leave the recipe content untouched.
     */
    public List<ItemStack> getRecipeViewerStacks(T content) {
        return List.of();
    }

    /**
     * Fluid counterparts of {@link #getRecipeViewerStacks}. Both lists may contribute to the same entry.
     * Empty lists leave ingredient discovery to the entry's UI element.
     */
    public List<FluidStack> getRecipeViewerFluidStacks(T content) {
        return List.of();
    }

    @NotNull
    public List<Object> createXEIContainerContents(List<Content> contents, GTRecipeDefinition recipe, IO io) {
        return new ObjectArrayList<>();
    }

    protected int getXEIContainerSlotCount(GTRecipeDefinition recipe, IO io) {
        return io == IO.IN ? recipe.recipeType.getMaxInputs(this) : recipe.recipeType.getMaxOutputs(this);
    }

    @Nullable
    public Object createXEIContainer(List<?> contents) {
        return null;
    }

    @Nullable("null when this capability does not have a LDLib2 recipe element")
    public UIElement createElement() {
        return null;
    }

    /**
     * Return the class of the supported LDLib2 element that should be used to display this capability.
     */
    @Nullable
    public Class<? extends UIElement> getElementClass() {
        return null;
    }

    /**
     * Creates the unbound XML element used by generated LDLib2 recipe templates.
     */
    @Nullable("null when this capability does not have a LDLib2 recipe element")
    public Element createXmlElement(Document document) {
        return null;
    }

    public void applyElementInfo(@NotNull UIElement element,
                                 int index,
                                 boolean isXEI,
                                 IO io,
                                 @Nullable("null when storage == null") GTRecipeTypeUI.RecipeHolder recipeHolder,
                                 @NotNull GTRecipeType recipeType,
                                 @Nullable("null when content == null") GTRecipeDefinition recipe,
                                 @Nullable Content content,
                                 @Nullable Object storage, int recipeTier, int chanceTier) {}

    public boolean isTickSlot(int index, IO io, GTRecipeDefinition recipe) {
        return index >= (io == IO.IN ? recipe.getInputContents(this) : recipe.getOutputContents(this)).size();
    }

    private static DataResult<Holder.Reference<RecipeCapability<?>>> safeReference(Holder<RecipeCapability<?>> value) {
        return value.getDelegate() instanceof Holder.Reference<RecipeCapability<?>> reference ?
                DataResult.success(reference) : DataResult.error(
                        () -> "Unregistered holder in " + GTRegistries.RECIPE_CAPABILITY_REGISTRY + ": " + value);
    }

    /**
     * Should this RecipeCapability bypass distinct checks?
     * E.g. should this bus be added to all recipe checks on a multi, even distinct ones like ME Pattern buffers.
     * for example: energy hatches, soul hatches, other "global per multi" hatches.
     */
    public boolean shouldBypassDistinct() {
        return true;
    }
}
