package com.modularmc.gtpm.common.item;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.fluids.GTFluid;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

import org.jetbrains.annotations.Nullable;

public class GTBucketItem extends BucketItem {

    @Trans(source = "%s Bucket",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s桶"))
    private static final String DESCRIPTION_KEY = "item.gtpm.bucket";

    final Material material;
    final String langKey;

    public GTBucketItem(Fluid fluid, Properties properties, Material material, String langKey) {
        super(fluid, properties);
        this.material = material;
        this.langKey = langKey;
    }

    public static int color(ItemStack itemStack, int index) {
        if (itemStack.getItem() instanceof GTBucketItem item) {
            if (index == 1) {
                return IClientFluidTypeExtensions.of(item.content).getTintColor();
            }
        }
        return -1;
    }

    @Override
    public String getDescriptionId() {
        return DESCRIPTION_KEY;
    }

    @Override
    public Component getDescription() {
        Component materialName = material.getLocalizedName();
        return Component.translatable(DESCRIPTION_KEY, Component.translatable(this.langKey, materialName));
    }

    @Override
    public Component getName(ItemStack stack) {
        return this.getDescription();
    }

    @Override
    public int getBurnTime(ItemStack itemStack, @Nullable RecipeType<?> recipeType) {
        if (this.content instanceof GTFluid gtFluid) {
            return gtFluid.getBurnTime();
        }
        return 0;
    }
}
