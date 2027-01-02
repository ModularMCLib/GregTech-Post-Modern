package com.modularmc.gtpm.api.recipe.lookup.ingredient.fluid;

import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;

import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;

import org.jspecify.annotations.Nullable;

import java.util.List;

public class FluidDataComponentMapIngredient extends FluidStackMapIngredient {

    private final @Nullable DataComponentFluidIngredient predicate;

    private FluidDataComponentMapIngredient(FluidStack stack, @Nullable DataComponentFluidIngredient predicate) {
        super(stack);
        this.predicate = predicate;
    }

    public static List<AbstractMapIngredient> from(DataComponentFluidIngredient ingredient) {
        return ingredient.fluidSet().stream()
                .<AbstractMapIngredient>map(holder -> new FluidDataComponentMapIngredient(
                        new FluidStack(holder, 1), ingredient))
                .toList();
    }

    public static List<AbstractMapIngredient> from(FluidStack stack) {
        return List.of(new FluidDataComponentMapIngredient(stack, null));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof FluidDataComponentMapIngredient other) ||
                !FluidStack.isSameFluid(stack, other.stack)) return false;
        if (predicate == null) {
            return other.predicate == null ? FluidStack.isSameFluidSameComponents(stack, other.stack) :
                    other.predicate.test(stack);
        }
        if (other.predicate == null) return predicate.test(other.stack);
        return predicate.isStrict() == other.predicate.isStrict() &&
                predicate.components().equals(other.predicate.components()) &&
                predicate.fluidSet().equals(other.predicate.fluidSet());
    }

    @Override
    public String toString() {
        return "MapFluidStackDataComponentIngredient{fluid=" + BuiltInRegistries.FLUID.getKey(stack.getFluid()) + "}";
    }

    @Override
    public boolean isSpecialIngredient() {
        return true;
    }

}
