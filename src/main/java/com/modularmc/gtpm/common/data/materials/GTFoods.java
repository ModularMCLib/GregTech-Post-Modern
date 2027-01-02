package com.modularmc.gtpm.common.data.materials;

import com.modularmc.gtpm.api.item.component.FoodStats;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

public class GTFoods {

    public static final FoodStats CHOCOLATE = new FoodStats(
            new FoodProperties.Builder().alwaysEdible().nutrition(4).saturationModifier(0.3F).build(),
            Consumables.defaultFood()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1), 0.1F))
                    .build());

    public static final FoodStats DRINK = new FoodStats(
            new FoodProperties.Builder().alwaysEdible().nutrition(4).saturationModifier(0.3F).build(),
            Consumables.defaultDrink()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HASTE, 800, 1), 0.9F))
                    .build(),
            new UseRemainder(new ItemStackTemplate(Items.GLASS_BOTTLE)));

    public static final FoodStats DOUGH = new FoodStats(new FoodProperties.Builder().nutrition(1).build(),
            Consumables.defaultFood()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 400), 0.4F))
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.POISON, 100), 0.05F))
                    .build());

    public static final FoodStats ANTIDOTE = new FoodStats(new FoodProperties.Builder().alwaysEdible().build(),
            Consumables.defaultFood().consumeSeconds(0.8F).build());

    public static void init() {}
}
