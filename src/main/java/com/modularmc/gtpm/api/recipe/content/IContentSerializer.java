package com.modularmc.gtpm.api.recipe.content;

import com.modularmc.gtpm.api.recipe.chance.logic.ExclusiveGroup;

import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;

public interface IContentSerializer<T> {

    default void toNetwork(RegistryFriendlyByteBuf buf, T content) {
        ByteBufCodecs.fromCodecWithRegistries(codec()).encode(buf, content);
    }

    default T fromNetwork(RegistryFriendlyByteBuf buf) {
        return ByteBufCodecs.fromCodecWithRegistries(codec()).decode(buf);
    }

    default T fromJson(JsonElement json, HolderLookup.Provider provider) {
        return codec().parse(provider.createSerializationContext(JsonOps.INSTANCE), json).getOrThrow();
    }

    default JsonElement toJson(T content, HolderLookup.Provider provider) {
        return codec().encodeStart(provider.createSerializationContext(JsonOps.INSTANCE), content).getOrThrow();
    }

    T of(Object o);

    @SuppressWarnings("unchecked")
    default void toNetworkContent(RegistryFriendlyByteBuf buf, Content content) {
        T inner = (T) content.getContent();
        toNetwork(buf, inner);
        buf.writeVarInt(content.chance);
        buf.writeVarInt(content.maxChance);
        buf.writeVarInt(content.tierChanceBoost);
        // Units are always positive. Zero introduces optional group data without adding bytes to ordinary entries.
        if (content.group != null) {
            buf.writeVarLong(0);
            buf.writeVarInt(content.group.id());
            buf.writeVarInt(content.group.chance());
        }
        buf.writeVarLong(content.units);
    }

    default Content fromNetworkContent(RegistryFriendlyByteBuf buf) {
        T inner = fromNetwork(buf);
        int chance = buf.readVarInt();
        int maxChance = buf.readVarInt();
        int tierChanceBoost = buf.readVarInt();
        long units = buf.readVarLong();
        ExclusiveGroup group = null;
        if (units == 0) {
            group = new ExclusiveGroup(buf.readVarInt(), buf.readVarInt());
            units = buf.readVarLong();
        }
        return Content.decoded(inner, chance, maxChance, tierChanceBoost, units, group);
    }

    Class<T> contentClass();

    Codec<T> codec();
}
