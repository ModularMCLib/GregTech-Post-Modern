package com.modularmc.gtpm.api.item.datacomponents;

import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.utils.codec.CodecUtils;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.With;

public record LargeItemContent(@With ItemStack stored, @With long amount) {

    // spotless:off
    private static final Codec<ItemStack> STORED = ItemResource.OPTIONAL_CODEC
            .xmap(ItemResource::toStack, ItemResource::of);
    public static final Codec<LargeItemContent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            STORED.fieldOf("stored").forGetter(LargeItemContent::stored),
            CodecUtils.NON_NEGATIVE_LONG.fieldOf("amount").forGetter(LargeItemContent::amount)
    ).apply(instance, LargeItemContent::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, LargeItemContent> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, LargeItemContent::stored,
            ByteBufCodecs.VAR_LONG, LargeItemContent::amount,
            LargeItemContent::new);

    static {
        FieldCodecs.register(LargeItemContent.class, CODEC, STREAM_CODEC);
    }
    // spotless:on

    public static final LargeItemContent EMPTY = new LargeItemContent(ItemStack.EMPTY, 0);

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof LargeItemContent(ItemStack otherStored, long otherAmount)))
            return false;

        return amount() == otherAmount &&
                ItemStack.isSameItemSameComponents(stored, otherStored);
    }

    @Override
    public int hashCode() {
        int result = ItemStack.hashItemAndComponents(stored());
        result = 31 * result + Long.hashCode(amount());
        return result;
    }
}
