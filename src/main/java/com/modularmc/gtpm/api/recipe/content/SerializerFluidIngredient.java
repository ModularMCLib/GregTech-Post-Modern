package com.modularmc.gtpm.api.recipe.content;

import com.modularmc.gtpm.api.recipe.ingredient.SizedIngredientExtensions;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import com.mojang.serialization.Codec;
import lombok.experimental.ExtensionMethod;

@ExtensionMethod(SizedIngredientExtensions.class)
public class SerializerFluidIngredient implements IContentSerializer<SizedFluidIngredient> {

    public static SerializerFluidIngredient INSTANCE = new SerializerFluidIngredient();

    private SerializerFluidIngredient() {}

    @Override
    public void toNetwork(RegistryFriendlyByteBuf buf, SizedFluidIngredient content) {
        SizedFluidIngredient.STREAM_CODEC.encode(buf, content);
    }

    @Override
    public SizedFluidIngredient fromNetwork(RegistryFriendlyByteBuf buf) {
        return SizedFluidIngredient.STREAM_CODEC.decode(buf);
    }

    @Override
    public SizedFluidIngredient of(Object value) {
        return switch (value) {
            case SizedFluidIngredient ingredient -> ingredient.copy();
            case FluidStack stack -> new SizedFluidIngredient(stack.isComponentsPatchEmpty() ?
                    FluidIngredient.of(stack.getFluid()) : DataComponentFluidIngredient.of(true, stack), stack.getAmount());
            default -> throw new IllegalArgumentException("Unsupported fluid ingredient " + value);
        };
    }

    @Override
    public Class<SizedFluidIngredient> contentClass() {
        return SizedFluidIngredient.class;
    }

    @Override
    public Codec<SizedFluidIngredient> codec() {
        return SizedFluidIngredient.CODEC;
    }
}
