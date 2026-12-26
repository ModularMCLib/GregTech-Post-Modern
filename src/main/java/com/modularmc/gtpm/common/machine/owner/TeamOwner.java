package com.modularmc.gtpm.common.machine.owner;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.team.TeamId;
import com.modularmc.gtpm.common.team.TeamDirectory;
import com.modularmc.gtpm.common.team.TeamText;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectSet;
import it.unimi.dsi.fastutil.objects.ObjectSets;

import java.util.List;
import java.util.UUID;

public final class TeamOwner extends MachineOwner {

    private final TeamId teamId;

    public TeamOwner(TeamId teamId) {
        super(MachineOwner.EMPTY);
        this.teamId = teamId;
    }

    @Override
    public UUID getUUID() {
        return teamId.getValue();
    }

    @Override
    public String getName() {
        return teamId.asString();
    }

    @Override
    public Component getTypeDisplayName() {
        return TeamText.INSTANCE.getType().component();
    }

    @Override
    public ObjectSet<UUID> getMembers() {
        var server = GTPM.getMinecraftServer();
        return server == null ? ObjectSets.emptySet() : TeamDirectory.get(server).teamMembers(teamId);
    }

    @Override
    public boolean isPlayerInTeam(UUID playerUUID) {
        var server = GTPM.getMinecraftServer();
        return server != null && TeamDirectory.get(server).memberships(playerUUID).stream()
                .anyMatch(membership -> membership.getTeamId().equals(teamId));
    }

    @Override
    public boolean isPlayerFriendly(UUID playerUUID) {
        return isPlayerInTeam(playerUUID);
    }

    @Override
    public void displayInfo(List<Component> compList) {
        super.displayInfo(compList);
        compList.add(TeamText.INSTANCE.getOwner().component(teamId.asString()));
    }

    @Override
    public boolean equals(Object object) {
        return object instanceof TeamOwner other && teamId.equals(other.teamId);
    }

    @Override
    public int hashCode() {
        return teamId.hashCode();
    }
}
