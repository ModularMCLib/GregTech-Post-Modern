package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IElectricItem;
import com.modularmc.gtpm.api.item.datacomponents.SimpleEnergyContent;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTRecipeSerializers;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ShapedEnergyTransferRecipe extends PatternCraftingRecipe {

    public static final MapCodec<ShapedEnergyTransferRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
            CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
            Ingredient.CODEC.fieldOf("chargeIngredient").forGetter(recipe -> recipe.chargeIngredient),
            Codec.BOOL.fieldOf("overrideCharge").forGetter(recipe -> recipe.overrideCharge),
            Codec.BOOL.fieldOf("transferMaxCharge").forGetter(recipe -> recipe.transferMaxCharge),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result))
            .apply(i, ShapedEnergyTransferRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShapedEnergyTransferRecipe> STREAM_CODEC = StreamCodec.composite(
            CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
            CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
            ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
            Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.chargeIngredient,
            ByteBufCodecs.BOOL, recipe -> recipe.overrideCharge,
            ByteBufCodecs.BOOL, recipe -> recipe.transferMaxCharge,
            ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
            ShapedEnergyTransferRecipe::new);
    public static final RecipeSerializer<ShapedEnergyTransferRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Getter
    private final Ingredient chargeIngredient;
    @Getter
    private final boolean transferMaxCharge;
    @Getter
    private final boolean overrideCharge;

    public ShapedEnergyTransferRecipe(CommonInfo commonInfo, CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
                                      Ingredient chargeIngredient, boolean overrideCharge, boolean transferMaxCharge,
                                      ItemStackTemplate result) {
        super(commonInfo, bookInfo, pattern, result);
        this.chargeIngredient = chargeIngredient;
        this.transferMaxCharge = transferMaxCharge;
        this.overrideCharge = overrideCharge;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        var output = result.create();
        for (int slot = 0; slot < input.size(); slot++) {
            var stack = input.getItem(slot);
            if (chargeIngredient.test(stack) && transferCharge(stack, output)) break;
        }
        return output;
    }

    @Override
    protected ItemStackTemplate displayResult() {
        var output = result.create();
        if (chargeIngredient.items().anyMatch(item -> transferCharge(new ItemStack(item), output))) {
            return ItemStackTemplate.fromNonEmptyStack(output);
        }
        return result;
    }

    private static boolean transferCharge(ItemStack stack, ItemStack output) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem == null) return false;
        output.set(GTDataComponents.ENERGY_CONTENT,
                new SimpleEnergyContent(electricItem.getMaxCharge(), electricItem.getCharge()));
        return true;
    }

    @Override
    public RecipeSerializer<ShapedEnergyTransferRecipe> getSerializer() {
        return GTRecipeSerializers.CRAFTING_SHAPED_ENERGY_TRANSFER.get();
    }
}
