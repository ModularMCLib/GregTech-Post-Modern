package com.modularmc.gtpm.common.machine.owner;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.api.team.OwnerRef;
import com.modularmc.gtpm.common.team.MachineAssets;
import com.modularmc.gtpm.common.team.TeamDirectory;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.common.UsernameCache;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.*;
import java.util.function.Function;

@TransPrefix(valuePrefix = "behavior.portable_scanner")
@VariantEnUS(id = "machine_ownership", value = "§2Machine Owner Type: %s§r")
@VariantZhCN(id = "machine_ownership", value = "§2机器所有者类型：%s§r")
@VariantEnUS(id = "player_name", value = "§2Player Name: %s§r, §7Player Online: %s§r")
@VariantZhCN(id = "player_name", value = "§2玩家姓名：%s§r，§7玩家在线：%s§r")
public abstract sealed class MachineOwner permits PlayerOwner, FTBOwner, TeamOwner {

    private static Function<UUID, MachineOwner> machineOwnerGenerator;
    public static final UUID EMPTY = new UUID(0, 0);
    protected static final Map<UUID, MachineOwner> MACHINE_OWNERS = new Object2ObjectOpenHashMap<>();
    protected static final Map<UUID, PlayerOwner> PLAYER_OWNERS = new Object2ObjectOpenHashMap<>();

    @Getter
    protected final @NotNull UUID playerUUID;

    protected MachineOwner(UUID playerUUID) {
        this.playerUUID = playerUUID == null ? EMPTY : playerUUID;
    }

    public abstract UUID getUUID();

    public abstract String getName();

    public abstract Component getTypeDisplayName();

    public static void init() {
        var event = new RegisterOwnerTypeEvent();
        if (GTPM.MODS.FTB_TEAMS.isLoaded()) {
            event.register(0, FTBOwner::new);
        } else {
            event.register(0, PlayerOwner::new);
        }
        ModLoader.postEventWrapContainerInModOrder(event);
        machineOwnerGenerator = event.ownershipProvider;
    }

    public void displayInfo(List<Component> compList) {
        compList.add(Component.translatable("behavior.portable_scanner.machine_ownership", getTypeDisplayName()));
    }

    @UnmodifiableView
    public abstract @NotNull Set<UUID> getMembers();

    public boolean isPlayerInTeam(Player player) {
        return isPlayerInTeam(player.getUUID());
    }

    public abstract boolean isPlayerInTeam(UUID playerUUID);

    public boolean isPlayerFriendly(Player player) {
        return isPlayerFriendly(player.getUUID());
    }

    public abstract boolean isPlayerFriendly(UUID playerUUID);

    public static @Nullable MachineOwner getOwner(UUID playerUUID) {
        if (playerUUID == null) {
            return null;
        }
        return MACHINE_OWNERS.computeIfAbsent(playerUUID, MachineOwner.machineOwnerGenerator);
    }

    public static @Nullable PlayerOwner getPlayerOwner(UUID playerUUID) {
        if (playerUUID == null) {
            return null;
        }
        return PLAYER_OWNERS.computeIfAbsent(playerUUID, PlayerOwner::new);
    }

    public static @Nullable MachineOwner fromOwnerRef(@Nullable OwnerRef ownerRef) {
        if (ownerRef instanceof OwnerRef.Player player) {
            return new PlayerOwner(player.getPlayerId());
        }
        if (ownerRef instanceof OwnerRef.Team team) {
            return new TeamOwner(team.getTeamId());
        }
        return null;
    }

    /** Check the configured operator level against the current player's permission set. */
    public static boolean canBypassOwnership(Player player) {
        var level = PermissionLevel.byId(GTPMConfigHolder.INSTANCE.machines.ownerOPBypass);
        return player.permissions().hasPermission(new Permission.HasCommandLevel(level));
    }

    public static boolean canPlace(Player player) {
        if (!(player.level() instanceof ServerLevel level)) return player.level().isClientSide();
        if (canBypassOwnership(player)) return true;
        var directory = TeamDirectory.get(level.getServer());
        return directory.canPerformMachineAction(player.getUUID(), directory.defaultOwner(player.getUUID()),
                MachineAction.PLACE);
    }

    public static boolean canPerform(Player player, MetaMachine machine, MachineAction action) {
        if (player.level().isClientSide()) return true;
        if (canBypassOwnership(player)) return true;
        return MachineAssets.allows(machine, player.getUUID(), action);
    }

    public static boolean canOpenOwnerMachine(Player player, MetaMachine machine) {
        return canPerform(player, machine, MachineAction.VIEW);
    }

    public static boolean canBreakOwnerMachine(Player player, MetaMachine machine) {
        return canPerform(player, machine, MachineAction.BREAK);
    }

    public static void displayPlayerInfo(List<Component> compList, UUID playerUUID) {
        final var playerName = UsernameCache.getLastKnownUsername(playerUUID);
        var online = "gtpm.tooltip.status.trinary.";
        if (GTPM.isClientThread()) {
            var connection = Minecraft.getInstance().getConnection();
            if (connection != null) {
                online += connection.getOnlinePlayerIds().contains(playerUUID);
            } else {
                online += "unknown";
            }
        } else {
            online += ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(playerUUID) != null;
        }
        compList.add(Component.translatable("behavior.portable_scanner.player_name",
                playerName, Component.translatable(online)));
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof MachineOwner that)) return false;

        return playerUUID.equals(that.playerUUID);
    }

    @Override
    public int hashCode() {
        return playerUUID.hashCode();
    }
}
