package com.modularmc.gtpm.api.item.datacomponents;

import com.modularmc.gtpm.api.sync_system.FieldCodecs;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

import com.modularmc.gtpm.utils.codec.CodecUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;

public record CreativeMachineInfo(long outputPerCycle, int ticksPerCycle) {

    // spotless:off
    public static final Codec<CreativeMachineInfo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CodecUtils.NON_NEGATIVE_LONG.fieldOf("output_per_cycle").forGetter(CreativeMachineInfo::outputPerCycle),
            ExtraCodecs.POSITIVE_INT.fieldOf("ticks_per_cycle").forGetter(CreativeMachineInfo::ticksPerCycle)
    ).apply(instance, CreativeMachineInfo::new));
    // spotless:on
    public static final StreamCodec<ByteBuf, CreativeMachineInfo> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, CreativeMachineInfo::outputPerCycle,
            ByteBufCodecs.VAR_INT, CreativeMachineInfo::ticksPerCycle,
            CreativeMachineInfo::new);

    static {
        FieldCodecs.register(CreativeMachineInfo.class, CODEC, STREAM_CODEC);
    }
}
