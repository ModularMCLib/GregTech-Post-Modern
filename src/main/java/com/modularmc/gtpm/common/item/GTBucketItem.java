package com.modularmc.gtpm.common.item;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.fluids.GTFluid;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.material.Fluid;

import org.jetbrains.annotations.Nullable;

public class GTBucketItem extends BucketItem {

    @EnUS("%s Bucket")
    @ZhCN("%s桶")
    private static final String DESCRIPTION_KEY = "item.gtpm.bucket";

    private final Material material;
    private final String langKey;

    public GTBucketItem(Fluid fluid, Properties properties, Material material, String langKey) {
        super(fluid, properties.overrideDescription(DESCRIPTION_KEY));
        this.material = material;
        this.langKey = langKey;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(DESCRIPTION_KEY, Component.translatable(langKey, material.getLocalizedName()));
    }

    @Override
    public int getBurnTime(ItemStack itemStack, @Nullable RecipeType<?> recipeType, FuelValues fuelValues) {
        if (this.content instanceof GTFluid gtFluid) {
            return gtFluid.getBurnTime();
        }
        return 0;
    }
}
