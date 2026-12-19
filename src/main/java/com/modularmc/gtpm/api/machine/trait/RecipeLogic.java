package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.recipe.ActionResult;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.RecipeRunner;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.LayeredRecipeOutput;
import com.modularmc.gtpm.api.recipe.delivery.RecipeDelivery;
import com.modularmc.gtpm.api.recipe.delivery.RecipeProducts;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.sound.AutoReleasedSound;
import com.modularmc.gtpm.api.sync_system.ClassSyncData;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.cover.MachineControllerCover;

import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.util.*;

public class RecipeLogic extends WorkLogic {

    private static final Codec<Reference2ObjectOpenHashMap<RecipeCapability<?>, Object2IntMap<?>>> CHANCE_CACHE_CODEC = Codec
            .dispatchedMap(RecipeCapability.DIRECT_CODEC, RecipeLogic::chanceCacheCodec)
            .xmap(Reference2ObjectOpenHashMap::new, cache -> cache);

    private static <T> Codec<Object2IntMap<?>> chanceCacheCodec(RecipeCapability<T> capability) {
        Codec<Pair<T, Integer>> entry = RecordCodecBuilder.create(instance -> instance.group(
                capability.serializer.codec().fieldOf("entry").forGetter(Pair::getFirst),
                Codec.INT.fieldOf("chance").forGetter(Pair::getSecond)).apply(instance, Pair::of));
        return entry.listOf().xmap(entries -> {
            Object2IntMap<T> cache = capability.makeChanceCache();
            entries.forEach(value -> cache.put(value.getFirst(), value.getSecond().intValue()));
            return cache;
        }, cache -> {
            var entries = new ObjectArrayList<Pair<T, Integer>>(cache.size());
            cache.object2IntEntrySet()
                    .forEach(value -> entries.add(Pair.of(capability.of(value.getKey()), value.getIntValue())));
            return entries;
        });
    }

    public static final MachineTraitType<RecipeLogic> TYPE = new MachineTraitType<>(RecipeLogic.class, false);

    @Override
    public MachineTraitType<RecipeLogic> getTraitType() {
        return TYPE;
    }

    public static final EnumProperty<WorkLogic.Status> STATUS_PROPERTY = GTMachineModelProperties.RECIPE_LOGIC_STATUS;

    public @Nullable List<GTRecipe> lastFailedMatches;

    @SaveField
    @SyncToClient
    @RerenderOnChanged
    protected boolean isActive;

    @Getter
    @SyncToClient
    protected final List<Component> failureReasons = new ObjectArrayList<>();

    @Getter
    protected final Map<ResourceLocation, Component> failureReasonsMap = new Object2ObjectOpenHashMap<>();
    /**
     * unsafe, it may not be found from {@link RecipeManager}. Do not index it.
     */
    @Nullable
    @Getter
    @SaveField
    @SyncToClient
    protected GTRecipe lastRecipe;
    // While progress < duration this is a paid tick, otherwise it is the terminal delivery.
    @SaveField
    private @Nullable Map<RecipeCapability<?>, List<Content>> pendingOutputs;
    @SaveField
    private boolean uncertainDelivery;
    @Getter
    @SaveField
    @SyncToClient
    protected int consecutiveRecipes = 0; // Consecutive recipes that have been run
    /**
     * safe, it is the origin recipe before {@link IRecipeLogicMachine#fullModifyRecipe(GTRecipe)}'
     * which can be found
     * from {@link RecipeManager}.
     */
    @Nullable
    @Getter
    @SaveField
    protected GTRecipe lastOriginRecipe;
    @SaveField
    @Getter
    @SyncToClient
    protected int progress;
    @Getter
    @SyncToClient
    @SaveField
    protected int duration;
    @Getter(onMethod_ = @VisibleForTesting)
    protected boolean recipeDirty;
    protected boolean recipeSearchDirty;
    @SaveField
    @Getter
    protected long totalContinuousRunningTime;
    @SaveField
    protected int runAttempt = 0;
    @SaveField
    protected int runDelay = 0;
    @Getter
    @SaveField(nbtKey = "chance_cache")
    protected final Reference2ObjectOpenHashMap<RecipeCapability<?>, Object2IntMap<?>> chanceCaches = makeChanceCaches();
    protected @Nullable Object workingSound;
    private @Nullable RecipeProducts displayedProducts;
    private boolean handlingRecipeSearch;
    private boolean delayHandlerTriggeredSetup;

    public RecipeLogic() {
        super();
    }

    public IRecipeLogicMachine getRLMachine() {
        return (IRecipeLogicMachine) getMachine();
    }

    /** A confirmed partial delivery must survive a port replacement. Explicit resets can still discard a job. */
    public void onStructureInvalidated() {
        if (pendingOutputs == null) resetRecipeLogic();
        else updateTickSubscription();
    }

    /**
     * Call it to abort current recipe and reset the first state.
     */
    public void resetRecipeLogic() {
        recipeDirty = false;
        recipeSearchDirty = false;
        lastRecipe = null;
        lastOriginRecipe = null;
        pendingOutputs = null;
        displayedProducts = null;
        uncertainDelivery = false;
        runAttempt = 0;
        runDelay = 0;
        consecutiveRecipes = 0;
        progress = 0;
        duration = 0;
        isActive = false;
        lastFailedMatches = null;
        failureReasons.clear();
        failureReasonsMap.clear();
        if (getStatus() != Status.SUSPEND) {
            setStatus(Status.IDLE);
        }
        updateTickSubscription();
        getSyncDataHolder().resyncAllFields();
    }

    @Override
    protected List<Class<?>> validMachineClasses() {
        return List.of(IRecipeLogicMachine.class);
    }

    public void setProgress(int progress) {
        this.progress = progress;
        syncDataHolder.markClientSyncFieldDirty("progress");
    }

    /** Lazily derived from the synchronized job, never persisted or sent as a second payload. */
    public @Nullable RecipeProducts displayedProducts() {
        var recipe = getLastRecipe();
        displayedProducts = isActive() && recipe != null ? RecipeProducts.of(recipe, displayedProducts) : null;
        return displayedProducts;
    }

    public double getProgressPercent() {
        return duration == 0 ? 0.0 : progress / (duration * 1.0);
    }

    /**
     * it should be called on the server side restrictively.
     */
    public RecipeManager getRecipeManager() {
        return GTPM.getMinecraftServer().getRecipeManager();
    }

    @Override
    public void serverTick() {
        if (!isSuspend()) {
            if (!isIdle() && lastRecipe != null) {
                advanceRecipe();
            } else if (lastRecipe != null) {
                findAndHandleRecipe();
            } else
                if (recipeSearchDirty || !getRLMachine().keepSubscribing() || getMachine().getOffsetTimer() % 5 == 0) {
                    findAndHandleRecipe();
                    if (lastFailedMatches != null) {
                        for (GTRecipe match : lastFailedMatches) {
                            if (checkMatchedRecipeAvailable(match)) break;
                        }
                    }
                }
        }
        boolean unsubscribe = false;
        if (isSuspend()) {
            // Machine is paused and can unsubscribe
            unsubscribe = true;
        } else if (lastRecipe == null && isIdle() && !getRLMachine().keepSubscribing() && !recipeDirty &&
                lastFailedMatches == null) {
                    // No recipes available and the machine wants to unsubscribe until notified
                    unsubscribe = true;
                }
        if (isIdle()) {
            failureReasons.clear();
            failureReasons.addAll(failureReasonsMap.values());
        }
        if (unsubscribe && subscription != null) {
            subscription.unsubscribe();
            subscription = null;
        }
    }

    /** Advances an occupied job once. The owner decides when to admit its successor. */
    protected final void advanceRecipe() {
        if (progress < duration) {
            if (runDelay > 0) runDelay--;
            else handleRecipeWorking();
        }
        if (lastRecipe != null && progress >= duration && !isSuspend()) onRecipeFinish();
    }

    protected ActionResult matchRecipe(GTRecipe recipe) {
        return RecipeHelper.matchContents(getRLMachine(), recipe);
    }

    protected ActionResult checkRecipe(GTRecipe recipe) {
        var conditionResult = RecipeHelper.checkConditions(recipe, this);
        if (!conditionResult.isSuccess()) return conditionResult;

        return matchRecipe(recipe);
    }

    public boolean checkMatchedRecipeAvailable(GTRecipe match) {
        for (var route : InputRoute.candidates(getRLMachine())) {
            if (tryStart(match.copyFor(route))) return true;
        }
        return false;
    }

    private boolean tryStart(GTRecipe match) {
        var modified = getRLMachine().fullModifyRecipe(match);
        if (modified != null) {
            var recipeMatch = checkRecipe(modified);
            if (recipeMatch.isSuccess()) {
                setupRecipe(modified);
            } else {
                putFailureReason(this, match, recipeMatch.reason());
            }
            if (lastRecipe != null && getStatus() == Status.WORKING) {
                lastOriginRecipe = match;
                lastFailedMatches = null;
                return true;
            }
        } else {
            putFailureReason(this, match, ModifierFunction.DEFAULT_FAILURE);
        }
        return false;
    }

    public void handleRecipeWorking() {
        assert lastRecipe != null;
        var conditionResult = pendingOutputs != null ? ActionResult.SUCCESS :
                RecipeHelper.checkConditions(lastRecipe, this, true);
        if (conditionResult.isSuccess()) {
            var handleTick = handleTickRecipe(lastRecipe);
            if (handleTick.isSuccess()) {
                setStatus(Status.WORKING);
                if (!getRLMachine().onWorking()) {
                    this.interruptRecipe();
                    return;
                }
                progress++;
                totalContinuousRunningTime++;
            } else {
                if (uncertainDelivery) return;
                setWaiting(handleTick.reason());

                // Machine isn't getting enough power, suspend after 5 attempts.
                if (handleTick.io() == IO.IN && handleTick.capability() == EURecipeCapability.CAP) {
                    runAttempt++;
                    runAttempt = (int) MathUtils.clamp(runAttempt, 0, 5);
                    if (runAttempt == 5) {
                        boolean preventPowerFail = false;
                        if (getMachine() instanceof MultiblockControllerMachine) {
                            var covers = getMachine().getCoverContainer().getCovers();
                            for (var cover : covers) {
                                if (cover instanceof MachineControllerCover mcc) {
                                    if (mcc.preventPowerFail()) {
                                        preventPowerFail = true;
                                        break;
                                    }
                                }
                            }
                        }

                        if (getMachine() instanceof MultiblockControllerMachine && !preventPowerFail) {
                            runAttempt = 0;
                            setStatus(Status.SUSPEND);
                        }
                    }
                    runDelay = runAttempt * 60;
                }
            }
        } else {
            setWaiting(conditionResult.reason());
        }
        if (pendingOutputs == null && (isWaiting() || isSuspend())) {
            regressRecipe();
        }
    }

    protected void regressRecipe() {
        if (progress > 0 && getRLMachine().regressWhenWaiting()) {
            this.progress = 1;
        }
    }

    public Iterator<GTRecipe> searchRecipe() {
        return getRLMachine().getRecipeType().searchRecipe(getRLMachine(), r -> true);
    }

    public void findAndHandleRecipe() {
        if (isWorking() && lastRecipe != null) {
            runDelay = 0;
            return;
        }
        if (handlingRecipeSearch) {
            return;
        }
        handlingRecipeSearch = true;
        try {
            recipeSearchDirty = false;
            lastFailedMatches = null;

            // try to execute last recipe if possible
            if (!recipeDirty && lastRecipe != null && checkRecipe(lastRecipe).isSuccess()) {
                GTRecipe recipe = lastRecipe;
                lastRecipe = null;
                lastOriginRecipe = null;
                setupRecipe(recipe);
            } else {
                // try to find and handle a new recipe
                failureReasonsMap.clear();
                lastRecipe = null;
                lastOriginRecipe = null;
                handleSearchingRecipes(searchRecipe());
            }
            recipeDirty = false;
        } finally {
            handlingRecipeSearch = false;
        }
    }

    protected void handleSearchingRecipes(Iterator<GTRecipe> matches) {
        while (matches.hasNext()) {
            GTRecipe match = matches.next();

            // If a new recipe was found, cache found recipe.
            if (checkMatchedRecipeAvailable(match))
                return;

            if (!matchRecipe(match.copy()).isSuccess()) {
                continue;
            }

            // cache matching recipes.
            if (lastFailedMatches == null) {
                lastFailedMatches = new ObjectArrayList<>();
            }
            lastFailedMatches.add(match);
        }
    }

    public ActionResult handleTickRecipe(GTRecipe recipe) {
        if (pendingOutputs != null) return deliver(recipe, true);
        if (!recipe.hasTick()) return ActionResult.SUCCESS;

        var result = matchTickRecipe(recipe);
        if (!result.isSuccess()) return result;

        result = handleTickRecipeIO(recipe, IO.IN);
        if (!result.isSuccess()) return result;

        result = handleTickRecipeIO(recipe, IO.OUT);
        return result;
    }

    protected ActionResult matchTickRecipe(GTRecipe recipe) {
        return RecipeHelper.matchTickRecipe(getRLMachine(), recipe);
    }

    public void setupRecipe(GTRecipe recipe) {
        Component failReason = getRLMachine().beforeWorking(recipe);
        if (failReason != null) {
            setStatus(Status.IDLE);
            consecutiveRecipes = 0;
            progress = 0;
            duration = 0;
            isActive = false;
            putFailureReason(this, recipe, failReason);
            return;
        }
        if (getRLMachine() instanceof LayeredRecipeOutput layers) recipe = layers.bindLayers(recipe);
        var handledIO = handleRecipeIO(recipe, IO.IN);
        if (handledIO.isSuccess()) {
            if (lastRecipe != null && !recipe.equals(lastRecipe)) {
                chanceCaches.values().forEach(Map::clear);
            }
            failureReasonsMap.clear();
            recipeDirty = false;
            lastRecipe = recipe;
            setStatus(Status.WORKING);
            progress = 0;
            duration = recipe.duration;
            if (delayHandlerTriggeredSetup) {
                runDelay = Math.max(runDelay, 1);
            }
            isActive = true;
        } else {
            setWaiting(handledIO.reason());
        }
    }

    @Override
    public void setStatus(Status status) {
        Status oldStatus = getStatus();
        if (oldStatus == status) {
            return;
        }
        if (oldStatus == Status.WORKING) {
            this.totalContinuousRunningTime = 0;
        }
        super.setStatus(status);
    }

    @Override
    protected void onWaiting() {
        getRLMachine().onWaiting();
    }

    /**
     * mark current handling recipe (if exist) as dirty.
     * do not try it immediately in the next round
     */
    public void markLastRecipeDirty() {
        this.recipeDirty = true;
    }

    /** An active job already checks power every tick. Its own debits must not invalidate the recipe search. */
    public void onRecipePowerChanged() {
        if (isIdle() || isWaiting()) onRecipeHandlerChanged();
    }

    public void onRecipeHandlerChanged() {
        recipeSearchDirty = true;
        updateTickSubscription();
    }

    protected void findAndHandleRecipeFromHandlerChange() {
        if (handlingRecipeSearch || !isIdle() || lastRecipe != null) {
            return;
        }
        delayHandlerTriggeredSetup = true;
        try {
            findAndHandleRecipe();
        } finally {
            delayHandlerTriggeredSetup = false;
        }
    }

    @Override
    public boolean isWorkingEnabled() {
        return !isSuspend() && !isSuspendAfterFinish();
    }

    @Override
    public void setWorkingEnabled(boolean isWorkingAllowed) {
        if (uncertainDelivery) return;
        setSuspendAfterFinish(!isWorkingAllowed);
        if (isWorkingAllowed) {
            if (lastRecipe != null && duration > 0) {
                setStatus(Status.WORKING);
            } else {
                setStatus(Status.IDLE);
            }
        }
    }

    @Override
    public int getMaxProgress() {
        return duration;
    }

    public boolean isActive() {
        return isWorking() || isWaiting() || (isSuspend() && isActive);
    }

    public boolean hasCustomProgressLine() {
        return false;
    }

    /**
     * Show the customized progress line instead of the regular duration progress time in the machine display.
     * <p>
     * Must override and return {@code true} in {@link #hasCustomProgressLine()}.
     *
     * @return the customized progress line
     */
    public @Nullable Component getCustomProgressLine() {
        return null;
    }

    public void onRecipeFinish() {
        if (!finishDelivery()) return;
        if (lastRecipe != null) {
            // Don't ready the next recipe after finish if suspend is set
            // so that the modifiers won't be applied until re-starting.
            if (suspendAfterFinish) {
                setStatus(Status.SUSPEND);
                consecutiveRecipes = 0;
                progress = 0;
                duration = 0;
                isActive = false;
                // Force a recipe recheck.
                lastRecipe = null;
                return;
            }
            if (getRLMachine().alwaysTryModifyRecipe()) {
                if (lastOriginRecipe != null) {
                    var modified = getRLMachine().fullModifyRecipe(lastOriginRecipe.copy());
                    if (modified == null) {
                        markLastRecipeDirty();
                    } else {
                        lastRecipe = modified;
                    }
                } else {
                    markLastRecipeDirty();
                }
            }
            // try it again
            var recipeCheck = checkRecipe(lastRecipe);
            if (!recipeDirty && recipeCheck.isSuccess()) {
                setupRecipe(lastRecipe);
            } else {
                setStatus(Status.IDLE);
                consecutiveRecipes = 0;
                progress = 0;
                duration = 0;
                isActive = false;
            }
        }
    }

    /** Returns true exactly once per completed job, after every non-voided output has been accepted. */
    protected final boolean finishDelivery() {
        if (lastRecipe == null) return false;
        if (pendingOutputs == null) getRLMachine().afterWorking();
        if (lastRecipe == null) return false;
        var result = handleRecipeIO(lastRecipe, IO.OUT);
        if (!result.isSuccess()) {
            if (!uncertainDelivery) setWaiting(result.reason());
            return false;
        }
        runAttempt = 0;
        runDelay = 0;
        consecutiveRecipes++;
        return true;
    }

    protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
        return io == IO.OUT ? deliver(recipe, false) :
                RecipeHelper.handleRecipeIO(getRLMachine(), recipe, io, chanceCaches);
    }

    protected ActionResult handleTickRecipeIO(GTRecipe recipe, IO io) {
        return io == IO.OUT ? deliver(recipe, true) :
                RecipeHelper.handleTickRecipeIO(getRLMachine(), recipe, io, chanceCaches);
    }

    private ActionResult deliver(GTRecipe recipe, boolean tick) {
        if (uncertainDelivery) return ActionResult.FAIL_NO_REASON;
        var products = tick ? recipe.tickOutputs : recipe.outputs;
        if (pendingOutputs == null && products.isEmpty()) return ActionResult.SUCCESS;
        var machine = getRLMachine();
        if (pendingOutputs == null) {
            pendingOutputs = new RecipeRunner(recipe, IO.OUT, tick, machine, chanceCaches, false)
                    .prepareOutputs(products);
        }
        try {
            pendingOutputs = RecipeDelivery.submit(machine, recipe, pendingOutputs);
        } catch (RuntimeException exception) {
            // A foreign output can throw after committing a write. Replaying an unknown receipt duplicates products.
            uncertainDelivery = true;
            GTPM.LOGGER.error("Unconfirmed output for recipe {} at {}, suspending machine", recipe.id, getBlockPos(),
                    exception);
            setStatus(Status.SUSPEND);
            markAsChanged();
            return ActionResult.FAIL_NO_REASON;
        }
        markAsChanged();
        if (pendingOutputs == null) return ActionResult.SUCCESS;
        var blocked = pendingOutputs.keySet().iterator().next();
        return ActionResult.fail(Component.translatable("gtpm.recipe_logic.insufficient_out")
                .append(": ").append(blocked.getName()), blocked, IO.OUT);
    }

    /**
     * Interrupt current recipe without io.
     */
    public void interruptRecipe() {
        if (pendingOutputs != null || lastRecipe == null) return;
        getRLMachine().afterWorking();
        if (lastRecipe != null) {
            setStatus(Status.IDLE);
            progress = 0;
            duration = 0;
        }
    }

    //////////////////////////////////////
    // ******** MISC *********//
    //////////////////////////////////////
    @OnlyIn(Dist.CLIENT)
    public void updateSound() {
        if (isWorking() && getRLMachine().shouldWorkingPlaySound()) {
            var sound = getRLMachine().getRecipeType().getSound();
            if (workingSound instanceof AutoReleasedSound soundEntry) {
                if (soundEntry.soundEntry == sound && !soundEntry.isStopped()) {
                    return;
                }
                soundEntry.release();
                workingSound = null;
            }
            if (sound != null) {
                workingSound = sound.playAutoReleasedSound(
                        () -> getRLMachine().shouldWorkingPlaySound() && isWorking() && !getMachine().isRemoved() &&
                                getMachine().getLevel().isLoaded(getMachine().getBlockPos()) &&
                                MetaMachine.getMachine(getMachine().getLevel(), getMachine().getBlockPos()) ==
                                        getMachine(),
                        getMachine().getBlockPos(), true, 0, 1, 1);
            }
        } else if (workingSound instanceof AutoReleasedSound soundEntry) {
            soundEntry.release();
            workingSound = null;
        }
    }

    @Override
    public IGuiTexture getFancyTooltipIcon() {
        if (showFancyTooltip()) {
            return GuiTextures.INSUFFICIENT_INPUT;
        }
        return IGuiTexture.EMPTY;
    }

    @Override
    public List<Component> getFancyTooltip() {
        if (isWaiting() && waitingReason != null) {
            return List.of(waitingReason);
        }
        if (isIdle() && !failureReasons.isEmpty()) {
            return failureReasons;
        }
        return Collections.emptyList();
    }

    @Override
    public boolean showFancyTooltip() {
        return waitingReason != null || !failureReasons.isEmpty();
    }

    protected Reference2ObjectOpenHashMap<RecipeCapability<?>, Object2IntMap<?>> makeChanceCaches() {
        var map = new Reference2ObjectOpenHashMap<RecipeCapability<?>, Object2IntMap<?>>(
                GTRegistries.RECIPE_CAPABILITIES.size());
        for (RecipeCapability<?> cap : GTRegistries.RECIPE_CAPABILITIES) {
            map.put(cap, cap.makeChanceCache());
        }
        return map;
    }

    static {
        ClassSyncData.getClassData(RecipeLogic.class)
                .setCustomCodecForField("chanceCaches", CHANCE_CACHE_CODEC);
    }

    public static void putFailureReason(Object machine, GTRecipe recipe, Component reason) {
        if (machine instanceof IRecipeLogicMachine rlm) {
            putFailureReason(rlm.getRecipeLogic(), recipe, reason);
        }
    }

    public static void putFailureReason(RecipeLogic logic, GTRecipe recipe, Component reason) {
        var map = logic.getFailureReasonsMap();
        ResourceLocation recipeId = recipe.id;
        if (map.containsKey(recipeId)) {
            if (reason != ModifierFunction.DEFAULT_FAILURE) {
                map.put(recipeId, reason);
            }
        } else {
            map.put(recipeId, reason);
        }
    }
}
