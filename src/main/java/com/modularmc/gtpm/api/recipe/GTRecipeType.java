package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.gui.SteamTexture;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.gui.texture.ProgressTexture;
import com.modularmc.gtpm.api.recipe.category.GTRecipeCategory;
import com.modularmc.gtpm.api.recipe.chance.boost.ChanceBoostFunction;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.recipe.lookup.RecipeAdditionHandler;
import com.modularmc.gtpm.api.recipe.lookup.RecipeDB;
import com.modularmc.gtpm.api.recipe.ui.GTRecipeTypeUI;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;
import com.modularmc.gtpm.api.registry.registrate.provider.GTLanguageProvider;
import com.modularmc.gtpm.api.sound.SoundEntry;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.common.recipe.condition.ResearchCondition;
import com.modularmc.gtpm.data.recipe.builder.GTRecipeBuilder;

import com.modularmc.mmclutils.utils.StringUtils;
import com.modularmc.registrate.localization.LocalizationDeclaration;
import com.modularmc.registrate.providers.core.ProviderType;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import it.unimi.dsi.fastutil.objects.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.*;

@Accessors(chain = true)
public class GTRecipeType implements RecipeType<GTRecipeDefinition> {

    public record Builder(GTRegistrate registrate, String name) {

        public GTRecipeType group(String group) {
            return new GTRecipeType(registrate, name, group);
        }
    }

    static {
        FieldCodecs.register(GTRecipeType.class, ResourceLocation.CODEC
                .xmap(id -> (GTRecipeType) BuiltInRegistries.RECIPE_TYPE.get(id), GTRecipeType::getRegistryName));
    }

    public static final String LANGUAGE_KEY_PATH = "recipe_type";

    private final GTRegistrate registrate;

    @Getter
    @Setter(onMethod_ = { @ApiStatus.Internal })
    public GTRecipeSerializer serializer;

    @Getter
    public final ResourceLocation registryName;
    public final String group;
    @Getter(onMethod_ = { @ApiStatus.Internal })
    private @Nullable LocalizationDeclaration localization;
    public final Object2IntSortedMap<RecipeCapability<?>> maxInputs = new Object2IntAVLTreeMap<>(
            RecipeCapability.COMPARATOR);
    public final Object2IntSortedMap<RecipeCapability<?>> maxOutputs = new Object2IntAVLTreeMap<>(
            RecipeCapability.COMPARATOR);
    @Getter
    @Setter
    private GTRecipeBuilder recipeBuilder;
    @Getter
    @Setter
    private ChanceBoostFunction chanceFunction = ChanceBoostFunction.NONE;
    @Getter
    @Setter
    private GTRecipeTypeUI recipeUI = new GTRecipeTypeUI(this);
    @Setter
    @Getter
    private GTRecipeType smallRecipeMap;
    @Setter
    @Getter
    @Nullable
    private Supplier<ItemStack> iconSupplier;
    @Nullable
    @Setter
    @Getter
    protected SoundEntry sound;
    @Getter
    protected List<Function<DataComponentMap, String>> dataInfos = new ObjectArrayList<>();
    @Getter
    @Setter
    protected boolean isScanner;
    // Does this recipe type have a research item slot? If this is true you MUST create a custom UI.
    @Getter
    @Setter
    protected boolean hasResearchSlot;
    @Getter
    // Must be linked to keep JSON output stable.
    protected final Object2ObjectLinkedOpenHashMap<RecipeType<?>, List<RecipeHolder<GTRecipe>>> proxyRecipes = new Object2ObjectLinkedOpenHashMap<>();
    @Getter
    private final GTRecipeCategory category;
    @Getter
    private final Object2ObjectOpenHashMap<GTRecipeCategory, Set<GTRecipeDefinition>> categoryMap = new Object2ObjectOpenHashMap<>();
    // The client reload builds both indexes before publishing them to JEI and EMI readers.
    private volatile ClientRecipes clientRecipes = new ClientRecipes();
    private final RecipeDB db = new RecipeDB();
    @ApiStatus.Internal
    @Getter
    private final RecipeAdditionHandler additionHandler = new RecipeAdditionHandler(db);
    @Setter
    @Getter
    private boolean offsetVoltageText = false;
    @Setter
    @Getter
    private int voltageTextOffset = 20;
    private final Object2ObjectOpenHashMap<String, Collection<GTRecipeDefinition>> researchEntries = new Object2ObjectOpenHashMap<>();
    @Getter
    private final List<ICustomRecipeLogic> customRecipeLogicRunners = new ObjectArrayList<>();
    @Getter
    private int minRecipeConditions = 0;

    private GTRecipeType(GTRegistrate registrate, String name, String group) {
        this.registrate = registrate;
        this.registryName = registrate.makeResourceLocation(name);
        this.group = group;
        this.category = new GTRecipeCategory(this);
        recipeBuilder = new GTRecipeBuilder(registryName, this);
    }

    public GTRecipeType proxyRecipe(RecipeType<?> type) {
        proxyRecipes.computeIfAbsent(type, key -> new ObjectArrayList<>());
        return this;
    }

    /** Publishes this type, its default category and its serializer through the GT registry lifecycle. */
    public GTRecipeType register() {
        GTRegistries.register(GTRegistries.RECIPE_CATEGORIES, category.registryKey, category);
        GTRegistries.register(BuiltInRegistries.RECIPE_TYPE, registryName, this);
        serializer = GTRegistries.register(BuiltInRegistries.RECIPE_SERIALIZER, registryName, new GTRecipeSerializer());
        if (GTPM.isDataGen() && localization != null) {
            registrate.addDataGeneratorFirst(ProviderType.LANG, provider -> {
                if (BuiltInRegistries.RECIPE_TYPE.get(registryName) == this) {
                    GTLanguageProvider.addLocalization(provider, registrate, getTranslationKey(), localization);
                }
            });
        }
        return this;
    }

    /** Declares the recipe browser name during recipe type registration. */
    public GTRecipeType localization(Consumer<LocalizationDeclaration.Builder> configure) {
        var text = new LocalizationDeclaration.Builder();
        configure.accept(text);
        localization = text.build();
        return this;
    }

    public GTRecipeType setMaxIOSize(int maxInputs, int maxOutputs, int maxFluidInputs, int maxFluidOutputs) {
        return setMaxSize(IO.IN, ItemRecipeCapability.CAP, maxInputs)
                .setMaxSize(IO.IN, FluidRecipeCapability.CAP, maxFluidInputs)
                .setMaxSize(IO.OUT, ItemRecipeCapability.CAP, maxOutputs)
                .setMaxSize(IO.OUT, FluidRecipeCapability.CAP, maxFluidOutputs);
    }

    public GTRecipeType setEUIO(IO io) {
        if (io.support(IO.IN)) {
            setMaxSize(IO.IN, EURecipeCapability.CAP, 1);
        }
        if (io.support(IO.OUT)) {
            setMaxSize(IO.OUT, EURecipeCapability.CAP, 1);
        }
        return this;
    }

    public GTRecipeType setMaxSize(IO io, RecipeCapability<?> cap, int max) {
        if (io == IO.IN || io == IO.BOTH) {
            maxInputs.put(cap, max);
        }
        if (io == IO.OUT || io == IO.BOTH) {
            maxOutputs.put(cap, max);
        }
        return this;
    }

    public GTRecipeType setSlotOverlay(boolean isOutput, boolean isFluid, IGuiTexture slotOverlay) {
        this.recipeUI.setSlotOverlay(isOutput, isFluid, slotOverlay);
        return this;
    }

    public GTRecipeType setSlotOverlay(boolean isOutput, boolean isFluid, boolean isLast, IGuiTexture slotOverlay) {
        this.recipeUI.setSlotOverlay(isOutput, isFluid, isLast, slotOverlay);
        return this;
    }

    public GTRecipeType setProgressBar(ProgressTexture progressBar) {
        this.recipeUI.setProgressBar(progressBar);
        return this;
    }

    public GTRecipeType setSteamProgressBar(SteamTexture progressBar, ProgressTexture.FillDirection moveType) {
        this.recipeUI.setSteamProgressBarTexture(progressBar);
        this.recipeUI.setSteamMoveType(moveType);
        return this;
    }

    public GTRecipeType setUiBuilder(BiConsumer<GTRecipeDefinition, UIElement> uiBuilder) {
        this.recipeUI.setUiBuilder((recipe, root, rootSize) -> uiBuilder.accept(recipe, root));
        return this;
    }

    public GTRecipeType setUiBuilder(GTRecipeTypeUI.RecipeUIBuilder uiBuilder) {
        this.recipeUI.setUiBuilder(uiBuilder);
        return this;
    }

    public GTRecipeType setMaxTooltips(int maxTooltips) {
        this.recipeUI.setMaxTooltips(maxTooltips);
        return this;
    }

    public GTRecipeType setXEIVisible(boolean XEIVisible) {
        this.category.setXEIVisible(XEIVisible);
        return this;
    }

    public GTRecipeType addDataInfo(Function<DataComponentMap, String> dataInfo) {
        this.dataInfos.add(dataInfo);
        return this;
    }

    public void setMinRecipeConditions(int n) {
        minRecipeConditions = Math.max(minRecipeConditions, n);
    }

    /**
     *
     * @param recipeLogic A function which is passed the normal findRecipe() result. Returns null if no valid recipe for
     *                    the custom logic is found.
     */
    public GTRecipeType addCustomRecipeLogic(ICustomRecipeLogic recipeLogic) {
        this.customRecipeLogicRunners.add(recipeLogic);
        return this;
    }

    @Override
    public String toString() {
        return registryName.toString();
    }

    /** Unmodified recipe candidates for previews. Registered entries retain the database's lazy traversal. */
    public @NotNull Iterator<GTRecipe> searchRecipe(IRecipeCapabilityHolder holder, Predicate<GTRecipe> canHandle) {
        if (!holder.hasCapabilityProxies()) return Collections.emptyIterator();
        var iterator = db.iterator(holder, canHandle);
        if (iterator == null) return Collections.emptyIterator();
        if (customRecipeLogicRunners.isEmpty() || iterator.hasNext()) return iterator;
        var recipe = findCustomRecipe(holder, InputRoute.candidates(holder), canHandle);
        return recipe == null ? Collections.emptyIterator() : ObjectIterators.singleton(recipe);
    }

    /** Direct consumers such as tool drops and miners need material matching without machine modifiers. */
    public @Nullable GTRecipe findMatchingRecipe(IRecipeCapabilityHolder holder) {
        return findMatchingRecipe(holder, recipe -> RecipeHelper.matchContents(holder, recipe).isSuccess());
    }

    /**
     * Offers a private, route-bound job to the caller on the level thread. A successful offer stops the search
     * immediately because it may consume inputs. Rejected offers must leave the inventories unchanged.
     */
    public @Nullable GTRecipe findMatchingRecipe(IRecipeCapabilityHolder holder, Predicate<GTRecipe> accept) {
        if (!holder.hasCapabilityProxies()) return null;
        var recipes = db.iterator(holder, recipe -> true);
        if (recipes == null || !recipes.hasNext() && customRecipeLogicRunners.isEmpty()) return null;
        var routes = InputRoute.candidates(holder);
        while (recipes.hasNext()) {
            var template = recipes.next();
            for (int i = 0; i < routes.size(); i++) {
                if (!routes.get(i).permits(template)) continue;
                var candidate = template.copyFor(routes.get(i));
                if (accept.test(candidate)) return candidate;
            }
        }
        return findCustomRecipe(holder, routes, accept);
    }

    private @Nullable GTRecipe findCustomRecipe(IRecipeCapabilityHolder holder, ObjectList<InputRoute> routes,
                                                Predicate<GTRecipe> accept) {
        if (customRecipeLogicRunners.isEmpty()) return null;
        var inputs = new InputRoute.Materials(holder);
        for (var route : routes) {
            inputs.select(route);
            for (var logic : customRecipeLogicRunners) {
                var recipe = logic.createCustomRecipe(inputs);
                if (recipe == null || !route.permits(recipe)) continue;
                recipe.bindInput(route);
                if (accept.test(recipe)) return recipe;
            }
        }
        return null;
    }

    public int getMaxInputs(RecipeCapability<?> cap) {
        return maxInputs.getOrDefault(cap, 0);
    }

    public int getMaxOutputs(RecipeCapability<?> cap) {
        return maxOutputs.getOrDefault(cap, 0);
    }

    //////////////////////////////////////
    // ***** Recipe Builder ******//
    //////////////////////////////////////

    public GTRecipeType prepareBuilder(Consumer<GTRecipeBuilder> onPrepare) {
        onPrepare.accept(recipeBuilder);
        return this;
    }

    public GTRecipeBuilder recipeBuilder(ResourceLocation id) {
        return recipeBuilder.copy(id);
    }

    public GTRecipeBuilder recipeBuilder(ResourceLocation id, Object... append) {
        if (append.length > 0) {
            String toAppend = Arrays.stream(append)
                    .map(Object::toString)
                    .map(StringUtils::toLowerUnderscore)
                    .reduce("", (a, b) -> a + "_" + b);
            id = id.withSuffix(toAppend);
        }
        return recipeBuilder(id);
    }

    public GTRecipeBuilder recipeBuilder(String id) {
        return recipeBuilder(GTPM.id(id));
    }

    public GTRecipeBuilder recipeBuilder(String id, Object... append) {
        return recipeBuilder(GTPM.id(id), append);
    }

    public GTRecipeBuilder copyFrom(GTRecipeBuilder builder) {
        return recipeBuilder.copyFrom(builder);
    }

    public GTRecipeType onRecipeBuild(BiConsumer<GTRecipeBuilder, RecipeOutput> onBuild) {
        recipeBuilder.onSave(onBuild);
        return this;
    }

    public void addDataStickEntry(@NotNull String researchId, @NotNull GTRecipeDefinition recipe) {
        researchEntries.computeIfAbsent(researchId, id -> new ObjectOpenHashSet<>()).add(recipe);
    }

    @Nullable
    public Collection<GTRecipeDefinition> getDataStickEntry(@NotNull String researchId) {
        return researchEntries.get(researchId);
    }

    @Nullable
    public Collection<GTRecipeDefinition> getClientDataStickEntry(String researchId) {
        return clientRecipes.research.get(researchId);
    }

    public boolean removeDataStickEntry(@NotNull String researchId, @NotNull GTRecipeDefinition recipe) {
        Collection<GTRecipeDefinition> collection = researchEntries.get(researchId);
        if (collection == null) return false;
        if (collection.remove(recipe)) {
            if (collection.isEmpty()) {
                return researchEntries.remove(researchId) != null;
            }
            return true;
        }
        return false;
    }

    public RecipeHolder<GTRecipe> toGTRecipe(RecipeHolder<?> holder) {
        var builder = recipeBuilder(holder.id());
        Recipe<?> recipe = holder.value();
        for (var ingredient : recipe.getIngredients()) {
            builder.inputItems(new SizedIngredient(ingredient, 1));
        }
        builder.outputItems(recipe.getResultItem(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)));
        if (recipe instanceof SmeltingRecipe smeltingRecipe) {
            builder.duration(smeltingRecipe.getCookingTime());
        }
        GTRecipe built = builder.build();
        return new RecipeHolder<>(built.id, built);
    }

    public void addToCategoryMap(GTRecipeCategory category, GTRecipeDefinition recipe) {
        setMinRecipeConditions(recipe.conditions.size());
        categoryMap.computeIfAbsent(category, k -> new ObjectLinkedOpenHashSet<>()).add(recipe);
    }

    public Set<GTRecipeCategory> getCategories() {
        return Collections.unmodifiableSet(categoryMap.keySet());
    }

    public Set<GTRecipeDefinition> getRecipesInCategory(GTRecipeCategory category) {
        return Collections.unmodifiableSet(categoryMap.getOrDefault(category, Set.of()));
    }

    public Set<GTRecipeCategory> getClientCategories() {
        return Collections.unmodifiableSet(clientRecipes.categories.keySet());
    }

    public Set<GTRecipeDefinition> getClientRecipesInCategory(GTRecipeCategory category) {
        return Collections.unmodifiableSet(clientRecipes.categories.getOrDefault(category, Set.of()));
    }

    public String getTranslationKey() {
        return this.registryName.toLanguageKey(LANGUAGE_KEY_PATH);
    }

    public Component getName() {
        return Component.translatable(getTranslationKey());
    }

    public @NotNull RecipeDB db() {
        return db;
    }

    /** The recipe manager owns staging from start to publication on the reload application thread. */
    @ApiStatus.Internal
    public void beginStagingRecipes() {
        additionHandler.beginStaging();
        categoryMap.clear();
        researchEntries.clear();
        minRecipeConditions = 0;
    }

    /**
     * Replaces the active lookup database with the recipes collected for the current reload.
     */
    @ApiStatus.Internal
    public void completeStagingRecipes() {
        additionHandler.completeStaging();
        for (Set<GTRecipeDefinition> recipes : categoryMap.values()) {
            for (GTRecipeDefinition recipe : recipes) {
                addResearchEntries(researchEntries, recipe);
            }
        }
    }

    public int getClientMinRecipeConditions() {
        return clientRecipes.maxConditions;
    }

    /** Called once for each type on a client recipe reload, including types that became empty. */
    @ApiStatus.Internal
    public void replaceClientRecipes(Iterable<GTRecipeDefinition> recipes) {
        var next = new ClientRecipes();
        for (var recipe : recipes) {
            next.maxConditions = Math.max(next.maxConditions, recipe.conditions.size());
            next.categories.computeIfAbsent(recipe.recipeCategory, key -> new ObjectLinkedOpenHashSet<>()).add(recipe);
            addResearchEntries(next.research, recipe);
        }
        clientRecipes = next;
    }

    private static final class ClientRecipes {

        private final Reference2ObjectOpenHashMap<GTRecipeCategory, Set<GTRecipeDefinition>> categories = new Reference2ObjectOpenHashMap<>(
                1);
        private final Object2ObjectOpenHashMap<String, Collection<GTRecipeDefinition>> research = new Object2ObjectOpenHashMap<>(
                1);
        private int maxConditions;
    }

    private static void addResearchEntries(Object2ObjectOpenHashMap<String, Collection<GTRecipeDefinition>> index,
                                           GTRecipeDefinition recipe) {
        for (RecipeCondition<?> condition : recipe.conditions) {
            if (condition instanceof ResearchCondition researchCondition) {
                for (ResearchData.ResearchEntry entry : researchCondition.data) {
                    index.computeIfAbsent(entry.researchId(), id -> new ObjectOpenHashSet<>()).add(recipe);
                }
            }
        }
    }

    /**
     * Generates jobs that depend on live stack data, after registered recipes have been tried.
     * Implementations run on the owning level thread and must not retain machine inputs between searches.
     */
    @FunctionalInterface
    public interface ICustomRecipeLogic {

        /**
         * Return a new job for these borrowed, non-null materials, or null to continue the search.
         * Only inspect the supplied stacks. The runtime binds the route, applies modifiers and performs transfers.
         */
        @Nullable
        GTRecipe createCustomRecipe(InputRoute.Materials inputs);

        /**
         * Emits optional display-only recipes during a client reload. Each definition supplies its category.
         * The non-null receiver belongs to the current reload and must not be retained.
         */
        default void buildRepresentativeRecipes(Consumer<GTRecipeDefinition> output) {}
    }
}
