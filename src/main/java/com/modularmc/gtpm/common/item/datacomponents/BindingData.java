package com.modularmc.gtpm.common.item.datacomponents;

import com.modularmc.gtpm.api.sync_system.FieldCodecs;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.level.EntityGetter;
import net.neoforged.neoforge.common.UsernameCache;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

@TransPrefix(valuePrefix = "gtpm.tooltip")
@VariantEnUS(id = "player_bind", value = "Bound to player: %s")
@VariantZhCN(id = "player_bind", value = "绑定至玩家：%s")
@VariantEnUS(id = "player_name.unknown", value = "Unknown player")
@VariantZhCN(id = "player_name.unknown", value = "未知玩家")
public record BindingData(PermissionLevel permissionLevel, UUID uuid) implements TooltipProvider {

    // spotless:off
    public static final Codec<BindingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PermissionLevel.CODEC.fieldOf("permission_level").forGetter(BindingData::permissionLevel),
            UUIDUtil.STRING_CODEC.fieldOf("uuid").forGetter(BindingData::uuid)
    ).apply(instance, BindingData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BindingData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodec(PermissionLevel.CODEC), BindingData::permissionLevel,
            UUIDUtil.STREAM_CODEC, BindingData::uuid,
            BindingData::new
    );

    static {
        FieldCodecs.register(BindingData.class, CODEC, STREAM_CODEC);
    }
    //spotless:on

    public @Nullable Component getBoundPlayerName(@Nullable EntityGetter level) {
        if (level != null) {
            Player player = level.getPlayerByUUID(this.uuid);
            if (player != null) {
                return player.getDisplayName();
            }
        } else {
            String lastUsername = UsernameCache.getLastKnownUsername(this.uuid);
            if (lastUsername != null) {
                return Component.literal(lastUsername);
            }
        }
        return null;
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag,
                             DataComponentGetter components) {
        Component displayName = getBoundPlayerName(context.level());
        if (displayName == null) {
            displayName = Component.translatable("gtpm.tooltip.player_name.unknown");
        }

        tooltipAdder.accept(Component.translatable("gtpm.tooltip.player_bind", displayName));
    }
}
