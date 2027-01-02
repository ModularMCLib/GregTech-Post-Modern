package com.modularmc.gtpm.client.model.item;

import com.modularmc.gtpm.client.util.RenderUtil;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.Nullable;

/** Selects the numeric range of a declared stack property during item model extraction. */
public record GTItemProperty(Identifier property) implements RangeSelectItemModelProperty {

    public static final MapCodec<GTItemProperty> CODEC = Identifier.CODEC.fieldOf("id")
            .xmap(GTItemProperty::new, GTItemProperty::property);

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return RenderUtil.itemProperty(stack, property);
    }

    @Override
    public MapCodec<GTItemProperty> type() {
        return CODEC;
    }
}
