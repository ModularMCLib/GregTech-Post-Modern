package com.modularmc.gtpm.api.item.component;

import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.UseRemainder;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

@NullMarked
public record FoodStats(FoodProperties food, Consumable consumable, @Nullable UseRemainder remainder)
        implements IEdibleItem {

    public FoodStats(FoodProperties food, Consumable consumable) {
        this(food, consumable, null);
    }

    @Override
    public Item.Properties apply(Item.Properties properties) {
        properties.food(food, consumable);
        if (remainder != null) properties.component(DataComponents.USE_REMAINDER, remainder);
        return properties;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag flag) {
        var consumption = stack.get(DataComponents.CONSUMABLE);
        if (consumption != null) GTUtil.addPotionTooltip(consumption.onConsumeEffects(), tooltipComponents);
    }
}
