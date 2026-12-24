package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.recipe.GTRecipeType;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A single isolated pattern slot exposed as a recipe port. Entry color belongs to the attached part,
 * while all quantities belong to the source. Query on the level thread only, never retain live slot objects
 * across unload or relinking. An unavailable view cannot be used as an ordinary port.
 */
@NullMarked
public interface PatternInput {

    /** Returns the non-null position of the part attached to this machine in the same level. */
    BlockPos entry();

    /** Returns the non-null real buffer position, independent of which proxy was used. */
    BlockPos source();

    /** Returns the zero-based slot of the real buffer. */
    int slot();

    /** Changes when the pattern or buffer is replaced. Reading it never consumes or reserves anything. */
    long revision();

    /** Whether this view still reaches the same live buffer. A stale view must reject new and ongoing work. */
    boolean available();

    /** Whether this slot has private materials. Shared stock does not make every slot a candidate. */
    boolean occupied();

    /** Whether this buffer can offer its own shared materials, even when private slots are empty. */
    boolean hasSharedInputs();

    /** Whether the slot accepts new jobs. Pausing it must not break a job that has already paid its inputs. */
    default boolean enabled() {
        return true;
    }

    /** Optional type constraint for this physical input, evaluated when a new search begins. */
    default @Nullable GTRecipeType recipeType() {
        return null;
    }

    /** Optional registered recipe identity. A missing locked recipe must not silently match a different one. */
    default @Nullable ResourceLocation lockedRecipe() {
        return null;
    }
}
