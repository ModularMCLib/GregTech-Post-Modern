package com.modularmc.gtpm.api.item.datacomponents;

import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.utils.codec.CodecUtils;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.With;

public record LargeFluidContent(@With FluidStack stored, @With long amount) {

    // spotless:off
    private static final Codec<FluidStack> STORED = FluidResource.OPTIONAL_CODEC
            .xmap(fluid -> fluid.toStack(FluidType.BUCKET_VOLUME), FluidResource::of);
    public static final Codec<LargeFluidContent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            STORED.fieldOf("stored").forGetter(LargeFluidContent::stored),
            CodecUtils.NON_NEGATIVE_LONG.fieldOf("amount").forGetter(LargeFluidContent::amount)
    ).apply(instance, LargeFluidContent::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, LargeFluidContent> STREAM_CODEC = StreamCodec.composite(
            FluidStack.OPTIONAL_STREAM_CODEC, LargeFluidContent::stored,
            ByteBufCodecs.VAR_LONG, LargeFluidContent::amount,
            LargeFluidContent::new);

    static {
        FieldCodecs.register(LargeFluidContent.class, CODEC, STREAM_CODEC);
    }
    // spotless:on

    public static final LargeFluidContent EMPTY = new LargeFluidContent(FluidStack.EMPTY, 0);

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof LargeFluidContent(FluidStack otherStored, long otherAmount))) return false;

        return amount() == otherAmount &&
                FluidStack.isSameFluidSameComponents(stored, otherStored);
    }

    @Override
    public int hashCode() {
        int result = FluidStack.hashFluidAndComponents(stored());
        result = 31 * result + Long.hashCode(amount());
        return result;
    }
}
