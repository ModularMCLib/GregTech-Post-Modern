package com.modularmc.gtpm.client.model.item;

import com.modularmc.gtpm.client.util.RenderUtil;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.Nullable;

/** Maps one item model tint slot to the material, paint or fill color of the current stack. */
public record GTItemTintSource(int tintIndex) implements ItemTintSource {

    public static final MapCodec<GTItemTintSource> CODEC = Codec.INT.fieldOf("index")
            .xmap(GTItemTintSource::new, GTItemTintSource::tintIndex);

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        return RenderUtil.itemTint(stack, tintIndex);
    }

    @Override
    public MapCodec<GTItemTintSource> type() {
        return CODEC;
    }
}
