package com.modularmc.gtpm.api.recipe;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

import com.mojang.datafixers.util.Function4;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Shaped recipes with custom matching, output or remainder rules. */
@NullMarked
public abstract class PatternCraftingRecipe extends NormalCraftingRecipe {

    protected final ShapedRecipePattern pattern;
    protected final ItemStackTemplate result;

    protected PatternCraftingRecipe(CommonInfo commonInfo, CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
                                    ItemStackTemplate result) {
        super(commonInfo, bookInfo);
        this.pattern = pattern;
        this.result = result;
    }

    protected static <T extends PatternCraftingRecipe> RecipeSerializer<T> serializer(
            Function4<CommonInfo, CraftingBookInfo, ShapedRecipePattern, ItemStackTemplate, T> factory) {
        return new RecipeSerializer<>(RecordCodecBuilder.mapCodec(i -> i.group(
                CommonInfo.MAP_CODEC.forGetter((T recipe) -> recipe.commonInfo),
                CraftingBookInfo.MAP_CODEC.forGetter((T recipe) -> recipe.bookInfo),
                ShapedRecipePattern.MAP_CODEC.forGetter((T recipe) -> recipe.pattern),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter((T recipe) -> recipe.result))
                .apply(i, factory)),
                StreamCodec.composite(
                        CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
                        CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
                        ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
                        ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
                        factory));
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(pattern.ingredients());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return pattern.matches(input);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return result.create();
    }

    @Override
    public List<RecipeDisplay> display() {
        return List.of(new ShapedCraftingRecipeDisplay(pattern.width(), pattern.height(),
                pattern.ingredients().stream().map(Ingredient::optionalIngredientToDisplay).toList(),
                new SlotDisplay.ItemStackSlotDisplay(displayResult()), new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    protected ItemStackTemplate displayResult() {
        return result;
    }
}
