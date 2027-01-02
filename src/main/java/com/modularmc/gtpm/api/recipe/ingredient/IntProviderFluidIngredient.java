package com.modularmc.gtpm.api.recipe.ingredient;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.data.recipe.GTIngredientTypes;

import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredientType;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.NullMarked;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * Allows a {@link FluidIngredient} to be created with a ranged {@code amount}, which will be randomly rolled upon
 * recipe start (input) / completion (output).
 * Instantiated using {@link IntProviderFluidIngredient#of}, with a {@link FluidIngredient}
 * and either an {@link IntProvider} or {@code int, int} range bounds (inclusive).
 * Functions similarly to {@link IntProviderIngredient}.
 */
@NullMarked
public class IntProviderFluidIngredient extends FluidIngredient implements IRangedIngredient {

    // spotless:off
    public static final MapCodec<IntProviderFluidIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FluidIngredient.CODEC.fieldOf("inner").forGetter(IntProviderFluidIngredient::getInner),
            IntProviders.NON_NEGATIVE_CODEC.fieldOf("count_provider").forGetter(IntProviderFluidIngredient::getCountProvider),
            Codec.INT.optionalFieldOf("sampled_count", -1).forGetter(IRangedIngredient::getSampledCount)
    ).apply(instance, IntProviderFluidIngredient::new));
    // spotless:on
    public static final FluidStack[] EMPTY_STACK_ARRAY = new FluidStack[0];

    @Getter
    private final IntProvider countProvider;
    /**
     * The last result of {@link IntProviderFluidIngredient#rollSampledCount()}. -1 if not rolled.
     */
    @Getter
    @Setter
    protected int sampledCount = -1;
    /**
     * The {@link FluidIngredient} to have a ranged amount.
     */
    @Getter
    private final FluidIngredient inner;

    protected IntProviderFluidIngredient(FluidIngredient inner, IntProvider provider) {
        this.inner = inner;
        this.countProvider = provider;
    }

    protected IntProviderFluidIngredient(FluidIngredient inner, IntProvider provider, int sampledCount) {
        this.inner = inner;
        this.countProvider = provider;
        this.sampledCount = sampledCount;
    }

    public IntProviderFluidIngredient copy() {
        return new IntProviderFluidIngredient(inner, countProvider, sampledCount);
    }

    @Override
    protected Stream<Holder<Fluid>> generateFluids() {
        return inner.fluids().stream();
    }

    @Override
    public SlotDisplay display() {
        return inner.display();
    }

    /** All variants share one sampled amount until the recipe resets this ingredient. */
    public FluidStack[] getFluidStacks() {
        int count = rollSampledCount();
        if (count == 0) return EMPTY_STACK_ARRAY;
        return RecipeHelper.fluidStacks(inner).map(stack -> stack.copyWithAmount(count)).toArray(FluidStack[]::new);
    }

    @Override
    public boolean test(FluidStack stack) {
        return inner.test(stack);
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public FluidIngredientType<?> getType() {
        return GTIngredientTypes.INT_PROVIDER_FLUID_INGREDIENT.get();
    }

    /**
     * Gets a {@link FluidStack} containing the maximum possible output from this {@link IntProviderFluidIngredient}.
     * Mainly used for things like Recipe provider simulations to see if there is enough tank space to handle
     * the recipe output.
     *
     * @return a {@link FluidStack} with amount {@link IntProvider#maxInclusive()}
     */
    public FluidStack getMaxSizeStack() {
        return RecipeHelper.fluidStacks(inner).findFirst().map(stack -> stack.copyWithAmount(countProvider.maxInclusive()))
                .orElse(FluidStack.EMPTY);
    }

    /**
     * If this ingredient has not yet had its {@link IntProviderFluidIngredient#sampledCount} rolled, rolls it and
     * returns the roll.
     * If it has, returns the existing roll.
     *
     * @param random {@link RandomSource}, must be threadsafe, usually called using {@link GTValues#RNG}.
     * @return the amount rolled
     */
    public int rollSampledCount(RandomSource random) {
        if (sampledCount == -1) {
            sampledCount = countProvider.sample(random);
        }
        return sampledCount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(inner, countProvider.codec(), countProvider.minInclusive(), countProvider.maxInclusive());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof IntProviderFluidIngredient other)) {
            return false;
        }

        return this.inner.equals(other.inner) && intProviderEqual(this.countProvider, other.countProvider);
    }

    public static boolean intProviderEqual(IntProvider o1, IntProvider o2) {
        if (o1 == o2) return true;
        if (o1.codec() != o2.codec()) return false;
        return o1.minInclusive() == o2.minInclusive() && o1.maxInclusive() == o2.maxInclusive();
    }

    /**
     * Resets the random roll on this ingredient
     */
    @Override
    public void reset() {
        sampledCount = -1;
    }

    /**
     * @param inner    {@link FluidIngredient}
     * @param provider usually as {@link UniformInt#of(int, int)}
     */
    public static IntProviderFluidIngredient of(FluidIngredient inner, IntProvider provider) {
        return new IntProviderFluidIngredient(inner, provider);
    }

    public static IntProviderFluidIngredient of(FluidStack inner, int min, int max) {
        return IntProviderFluidIngredient.of(FluidIngredient.of(inner), UniformInt.of(min, max));
    }
}
