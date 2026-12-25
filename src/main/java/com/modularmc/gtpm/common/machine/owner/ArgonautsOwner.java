package com.modularmc.gtpm.common.machine.owner;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.core.MixinHelpers.ClientCallWrapper;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import earth.terrarium.argonauts.api.teams.guild.Guild;
import earth.terrarium.argonauts.api.teams.guild.GuildApi;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.*;

@Trans(key = "gtpm.ownership.name.argonauts",
       source = "Odyssey Allies Guild",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "Odyssey Allies 公会"))
public non-sealed class ArgonautsOwner extends MachineOwner {

    private static final Component displayName = Component.translatable("gtpm.ownership.name.argonauts");

    public ArgonautsOwner(UUID playerUUID) {
        super(playerUUID);
    }

    public @Nullable Guild getPlayerGuild(UUID playerUUID) {
        Level level;
        if (GTPM.isClientThread()) {
            level = ClientCallWrapper.getClientLevel();
        } else {
            var server = GTPM.getMinecraftServer();
            level = server == null ? null : server.overworld();
        }
        return level == null ? null : GuildApi.API.getPlayerGuild(level, playerUUID).orElse(null);
    }

    public @Nullable Guild getGuild() {
        return getPlayerGuild(playerUUID);
    }

    @UnmodifiableView
    @Override
    public @NotNull Set<UUID> getMembers() {
        var guild = getGuild();
        if (guild == null) return Collections.emptySet();
        return new ObjectOpenHashSet<>(guild.members().keySet());
    }

    @Override
    public boolean isPlayerInTeam(UUID playerUUID) {
        if (this.playerUUID.equals(playerUUID)) return true;
        var otherGuild = getPlayerGuild(playerUUID);
        return otherGuild != null && otherGuild.equals(getGuild());
    }

    @Override
    public boolean isPlayerFriendly(UUID playerUUID) {
        var guild = getGuild();
        if (guild == null) {
            return this.playerUUID.equals(playerUUID);
        }
        return guild.isPublic() || guild.isMember(playerUUID) || guild.isAllied(playerUUID);
    }

    @Override
    public UUID getUUID() {
        var guild = getGuild();
        return guild != null ? guild.id() : EMPTY;
    }

    @Override
    public String getName() {
        var guild = getGuild();
        return guild != null ? guild.displayName().getString() :
                Component.translatable("gtpm.tooltip.status.trinary.unknown").getString();
    }

    @Override
    public Component getTypeDisplayName() {
        return displayName;
    }

    @Override
    public void displayInfo(List<Component> compList) {
        super.displayInfo(compList);
        compList.add(Component.translatable("behavior.portable_scanner.guild_name", getName()));
        MachineOwner.displayPlayerInfo(compList, playerUUID);
    }

    @Override
    public boolean equals(Object object) {
        return object instanceof ArgonautsOwner && super.equals(object);
    }

    @Trans(key = "behavior.portable_scanner.guild_name",
           source = "§2Guild Name: %s§r",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§2公会名称：%s§r"))
    private static final class BehaviorTranslations {}
}
