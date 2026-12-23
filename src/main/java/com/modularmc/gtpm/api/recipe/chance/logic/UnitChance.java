package com.modularmc.gtpm.api.recipe.chance.logic;

import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.content.Content;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.mmclutils.utils.RandomUtils;

import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Samples the count of successful independent trials without materializing individual items or millibuckets. */
@NullMarked
public final class UnitChance {

    private UnitChance() {}

    /** Resolve a range once, then draw over the whole logical amount before splitting it across destinations. */
    public static @Nullable Content roll(RandomSource random, RecipeCapability<?> cap, Content entry, int chance,
                                         long runs) {
        if (runs == 0) return null;
        if (!(entry.content instanceof SizedIngredient || entry.content instanceof SizedFluidIngredient)) {
            long copies = sample(random, runs, chance, entry.maxChance);
            return copies == 0 ? null : entry.repeated(cap, copies);
        }
        var range = entry.range();
        long amount = range == null ? entry.amount() :
                MathUtils.saturatedMultiplyNonNegative(Math.max(0, range.sample(random)), entry.units);
        long successes = sample(random, amount, runs, chance, entry.maxChance);
        return successes == 0 ? null : entry.withAmount(successes);
    }

    private static long sample(RandomSource random, long amount, long runs, int chance, int maximum) {
        if (amount > Long.MAX_VALUE / runs) {
            // Saturating the number of trials before applying a small probability would lose valid products.
            double p = (double) chance / maximum;
            double mean = (double) amount * runs * p;
            return Math.round(mean + Math.sqrt(mean * (1 - p)) * random.nextGaussian());
        }
        return sample(random, amount * runs, chance, maximum);
    }

    /** Counts hits in a pool of equally likely trials, using a fast distribution for large populations. */
    public static long sample(RandomSource random, long trials, int chance, int maximum) {
        if (trials == 0 || chance <= 0) return 0;
        if (chance >= maximum) return trials;
        if (trials <= 16) return RandomUtils.occurrences(random, (int) trials, (double) chance / maximum);
        boolean complement = chance > maximum - chance;
        int rare = complement ? maximum - chance : chance;
        double p = (double) rare / maximum;
        long successes;
        if (trials * p < 24) {
            // Geometric gaps give an exact binomial count and cost one draw per rare outcome.
            successes = 0;
            double logMiss = Math.log1p(-p);
            long remaining = trials;
            while (remaining > 0) {
                long skipped = (long) (Math.log1p(-random.nextDouble()) / logMiss);
                if (skipped >= remaining) break;
                remaining -= skipped + 1;
                successes++;
            }
        } else {
            // Normal approximation with a first-order skew correction. Keep the integer center exact above 2^53.
            long tail = trials % maximum * rare;
            long center = trials / maximum * rare + tail / maximum;
            double fraction = (double) (tail % maximum) / maximum;
            double z = random.nextGaussian();
            double delta = Math.sqrt((center + fraction) * (1 - p)) * z + (1 - 2 * p) * (z * z - 1) / 6;
            successes = Math.clamp(center + Math.round(fraction + delta), 0, trials);
        }
        return complement ? trials - successes : successes;
    }
}
