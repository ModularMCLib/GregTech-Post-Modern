package com.modularmc.gtpm.common.machine.trait.customlogic;

import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTRecipeTypes;

import com.modularmc.mmclutils.utils.ItemUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

@TransVariants(keyPrefix = "gtpm.forming_press.naming",
               value = {
                       @Variant(id = "named",
                                source = "§oNamed Item",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§o已命名物品")),
                       @Variant(id = "press",
                                source = "§oNamed Press",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§o名称模板")),
                       @Variant(id = "to_name",
                                source = "§oItem to Name",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§o待命名物品")),
               })
public enum FormingPressLogic implements GTRecipeType.ICustomRecipeLogic {

    INSTANCE;

    @Override
    public @Nullable GTRecipe createCustomRecipe(InputRoute.Materials inputs) {
        ItemStack mold = ItemStack.EMPTY;
        ItemStack item = ItemStack.EMPTY;
        for (var stack : inputs.items()) {
            if (GTItems.SHAPE_MOLD_NAME.isIn(stack) && stack.has(DataComponents.CUSTOM_NAME)) {
                if (mold.isEmpty()) mold = stack;
            } else if (item.isEmpty()) {
                item = stack;
            }
            if (!mold.isEmpty() && !item.isEmpty()) {
                var output = item.copyWithCount(1);
                output.set(DataComponents.CUSTOM_NAME, mold.getHoverName());
                return GTRecipeTypes.FORMING_PRESS_RECIPES.recipeBuilder(ItemUtils.formatStack(output))
                        .notConsumable(mold)
                        .inputItems(item.copyWithCount(1))
                        .outputItems(output)
                        .duration(40).EUt(4)
                        .build();
            }
        }
        return null;
    }

    @Override
    public void buildRepresentativeRecipes(Consumer<GTRecipeDefinition> output) {
        ItemStack press = GTItems.SHAPE_MOLD_NAME.asStack();
        press.set(DataComponents.CUSTOM_NAME, Component.translatable("gtpm.forming_press.naming.press"));
        ItemStack toName = new ItemStack(Items.NAME_TAG);
        toName.set(DataComponents.CUSTOM_NAME, Component.translatable("gtpm.forming_press.naming.to_name"));
        ItemStack named = new ItemStack(Items.NAME_TAG);
        named.set(DataComponents.CUSTOM_NAME, Component.translatable("gtpm.forming_press.naming.named"));
        var recipe = GTRecipeTypes.FORMING_PRESS_RECIPES.recipeBuilder("name_item")
                .notConsumable(press)
                .inputItems(toName)
                .outputItems(named)
                .duration(40)
                .EUt(4)
                .buildDefinition();
        // for EMI to detect it's a synthetic recipe (not ever in JSON)
        recipe.setId(recipe.getId().withPrefix("/"));
        output.accept(recipe);
    }
}
