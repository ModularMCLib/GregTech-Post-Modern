package com.modularmc.gtpm.api.recipe.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.mojang.serialization.Codec;

public class SerializerIngredient implements IContentSerializer<SizedIngredient> {

    public static SerializerIngredient INSTANCE = new SerializerIngredient();

    private SerializerIngredient() {}

    @Override
    public void toNetwork(RegistryFriendlyByteBuf buf, SizedIngredient content) {
        SizedIngredient.STREAM_CODEC.encode(buf, content);
    }

    @Override
    public SizedIngredient fromNetwork(RegistryFriendlyByteBuf buf) {
        return SizedIngredient.STREAM_CODEC.decode(buf);
    }

    @Override
    public SizedIngredient of(Object value) {
        return switch (value) {
            case SizedIngredient ingredient -> ingredient;
            case ItemStack stack -> RecipeHelper.makeSizedIngredient(stack);
            case ItemLike item -> SizedIngredient.of(item, 1);
            case TagKey<?> tag -> new SizedIngredient(Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(
                    tag.cast(Registries.ITEM).orElseThrow())), 1);
            default -> throw new IllegalArgumentException("Unsupported item ingredient " + value);
        };
    }

    @Override
    public Class<SizedIngredient> contentClass() {
        return SizedIngredient.class;
    }

    @Override
    public Codec<SizedIngredient> codec() {
        return SizedIngredient.NESTED_CODEC;
    }
}
