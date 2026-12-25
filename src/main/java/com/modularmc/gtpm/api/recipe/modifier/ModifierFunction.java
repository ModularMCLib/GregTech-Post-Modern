package com.modularmc.gtpm.api.recipe.modifier;

import com.modularmc.gtpm.api.capability.recipe.CWURecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeCondition;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * Represents a function that accepts a GTRecipe and returns a modified version of the GTRecipe, or null.
 * <p>
 * The passed recipe should NOT be modified.
 * If modifications are applied, a new GTRecipe object should be returned.
 * </p>
 *
 * <p>
 * This is a functional interface whose functional method is {@link #apply(GTRecipe)}
 * </p>
 */
@Trans(key = "gtpm.recipe_modifier.default_fail",
       source = "Recipe Modifier Fail",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方修改失败"))
@FunctionalInterface
public interface ModifierFunction {

    // TODO: Add reasons for any NULL ModifierFunction (replace them with cancel)
    /**
     * Use this static to denote that the recipe should be cancelled
     */
    ModifierFunction NULL = recipe -> null;
    /**
     * Use this static to denote that the recipe doesn't get modified
     */
    ModifierFunction IDENTITY = recipe -> recipe;

    static ModifierFunction cancel(Component reason) {
        return new ModifierFunction() {

            @Override
            public @Nullable GTRecipe apply(@NotNull GTRecipe recipe) {
                return null;
            }

            @Override
            public Component getFailReason() {
                return reason;
            }
        };
    }

    /**
     * Applies this modifier to the passed recipe
     *
     * @param recipe the GTRecipe to apply the modifier to
     * @return A new GTRecipe object with modifications, or null if the recipe should be cancelled
     */
    @Contract(pure = true)
    @Nullable
    GTRecipe apply(@NotNull GTRecipe recipe);

    /**
     * Returns a composed function that first applies {@code before} to its input, then applies this function.
     *
     * @param before the function to apply first
     * @return The composed function of {@code this.apply(before.apply(recipe))}
     */
    default ModifierFunction compose(@NotNull ModifierFunction before) {
        return recipe -> applySafe(before.apply(recipe));
    }

    /**
     * Returns a composed function that first applies this function to its input, then applies {@code after}
     *
     * @param after the function to apply second
     * @return The composed function of {@code after.apply(this.apply(recipe))}
     */
    default ModifierFunction andThen(@NotNull ModifierFunction after) {
        return recipe -> after.applySafe(apply(recipe));
    }

    private GTRecipe applySafe(@Nullable GTRecipe recipe) {
        if (recipe == null) return null;
        return apply(recipe);
    }

    static final Component DEFAULT_FAILURE = Component.translatable("gtpm.recipe_modifier.default_fail");

    default Component getFailReason() {
        return DEFAULT_FAILURE;
    }

    /**
     * Creates a FunctionBuilder to easily build a ModifierFunction that modifies parts of a recipe.
     * <p>
     * Note that <b>tick modifiers <em>do not</em> modify EUt contents</b> and that
     * <b>setting the OC level or parallel count <em>does not</em> modify the contents of the recipe.</b>
     * <p>
     * You should do that by setting the other parameters.
     * </p>
     *
     * @return A new {@link ModifierFunction.FunctionBuilder} instance
     */
    static FunctionBuilder builder() {
        return new FunctionBuilder();
    }

    @Setter
    @Accessors(chain = true, fluent = true)
    final class FunctionBuilder {

        private long parallels = 1;
        private long subtickParallels = 1;
        private long batchParallels = 1;
        private int addOCs = 0;
        private ContentModifier eutModifier = ContentModifier.IDENTITY;
        private ContentModifier durationModifier = ContentModifier.IDENTITY;
        private ContentModifier inputModifier = ContentModifier.IDENTITY;
        private ContentModifier outputModifier = ContentModifier.IDENTITY;
        private ContentModifier tickInputModifier = ContentModifier.IDENTITY;
        private ContentModifier tickOutputModifier = ContentModifier.IDENTITY;
        private final List<RecipeCondition<?>> addedConditions = new ObjectArrayList<>();

        public FunctionBuilder() {}

        public FunctionBuilder conditions(RecipeCondition<?>... conditions) {
            addedConditions.addAll(Arrays.asList(conditions));
            return this;
        }

        public FunctionBuilder modifyAllContents(ContentModifier cm) {
            inputModifier = cm;
            outputModifier = cm;
            tickInputModifier = cm;
            tickOutputModifier = cm;
            return this;
        }

        public FunctionBuilder eutMultiplier(double multiplier) {
            eutModifier = ContentModifier.multiplier(multiplier);
            return this;
        }

        public FunctionBuilder durationMultiplier(double multiplier) {
            durationModifier = ContentModifier.multiplier(multiplier);
            return this;
        }

        /**
         * Builds the ModifierFunction from this builder.
         * <p>
         * Note that <b>tick modifiers <em>do not</em> modify EUt contents</b> and that
         * <b>setting the OC level or parallel count <em>does not</em> modify the contents of the recipe.</b>
         * <p>
         * You should do that by setting the other parameters.
         * </p>
         *
         * @return A new {@link ModifierFunction} from the params of this builder
         */
        public ModifierFunction build() {
            if (parallels == 0) return NULL;
            return recipe -> {
                var conditions = recipe.conditions;
                if (!addedConditions.isEmpty()) {
                    conditions = new ObjectArrayList<>(recipe.conditions.size() + addedConditions.size());
                    conditions.addAll(recipe.conditions);
                    conditions.addAll(addedConditions);
                }
                long power = eutModifier == ContentModifier.IDENTITY ? 0 : RecipeHelper.getRealEUtWithIO(recipe);
                var copied = recipe.derive(
                        inputModifier.applyContents(recipe.inputs),
                        outputModifier.applyContents(recipe.outputs),
                        tickInputModifier.applyTickContents(recipe.tickInputs,
                                power > 0 ? eutModifier.apply(power) : null),
                        tickOutputModifier.applyTickContents(recipe.tickOutputs,
                                power < 0 ? eutModifier.apply(-power) : null),
                        conditions);
                copied.parallels = MathUtils.saturatedMultiplyNonNegative(recipe.parallels, parallels);
                copied.subtickParallels = MathUtils.saturatedMultiplyNonNegative(recipe.subtickParallels,
                        subtickParallels);
                copied.ocLevel = recipe.ocLevel + addOCs;
                copied.batchParallels = MathUtils.saturatedMultiplyNonNegative(recipe.batchParallels, batchParallels);
                long work = RecipeData.getLong(recipe.data, CWURecipeCapability.TOTAL_CWU);
                if (work > 0) {
                    if (addOCs > 0) {
                        int remaining = Math.max(0, 40 - addOCs);
                        long reduced = work / 40 * remaining + work % 40 * remaining / 40;
                        copied.data = RecipeData.putLong(copied.data, CWURecipeCapability.TOTAL_CWU,
                                Math.max(1, reduced));
                    }
                } else {
                    copied.duration = Math.max(1, durationModifier.apply(recipe.duration));
                }
                return copied;
            };
        }
    }
}
