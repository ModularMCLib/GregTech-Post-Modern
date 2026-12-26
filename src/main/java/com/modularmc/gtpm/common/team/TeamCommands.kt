package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.MembershipKind
import com.modularmc.gtpm.api.team.TeamId
import com.modularmc.gtpm.api.team.OwnerRef

import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder

import java.util.UUID

import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.UuidArgument.uuid

object TeamCommands {
    @JvmStatic
    fun attach(root: LiteralArgumentBuilder<CommandSourceStack>) {
        root.then(
            literal("team")
                        .then(
                            literal("create")
                                .then(
                                    argument("name", StringArgumentType.greedyString()).executes { context ->
                                        val player = context.source.playerOrException
                                        val team = TeamService.get(context.source.server)
                                            .createTeam(player.uuid, context.getArgument<String>("name", String::class.java))
                                        context.source.sendSuccess(
                                            { Component.literal("Created team " + team.name + " (" + team.id.asString() + ")") },
                                            true,
                                        )
                                        1
                                    },
                                ),
                        )
                        .then(
                            literal("join")
                                .then(
                                    argument("team", uuid()).executes { context ->
                                        val player = context.source.playerOrException
                                        val teamId = TeamId.nativeTeam(context.getArgument("team", UUID::class.java))
                                        TeamService.get(context.source.server)
                                            .join(player.uuid, teamId, MembershipKind.PART_TIME)
                                        context.source.sendSuccess(
                                            { Component.literal("Joined " + teamId.asString() + " as part-time") },
                                            true,
                                        )
                                        1
                                    },
                                ),
                        )
                        .then(
                            literal("primary")
                                .then(
                                    argument("team", uuid()).executes { context ->
                                        val player = context.source.playerOrException
                                        val teamId = TeamId.nativeTeam(context.getArgument("team", UUID::class.java))
                                        TeamService.get(context.source.server)
                                            .join(player.uuid, teamId, MembershipKind.PRIMARY)
                                        context.source.sendSuccess(
                                            { Component.literal("Joined " + teamId.asString() + " as primary") },
                                            true,
                                        )
                                        1
                                    },
                                ),
                        )
                        .then(
                            literal("leave")
                                .then(
                                    argument("team", uuid()).executes { context ->
                                        val player = context.source.playerOrException
                                        val teamId = TeamId.nativeTeam(context.getArgument("team", UUID::class.java))
                                        TeamService.get(context.source.server).leave(player.uuid, teamId)
                                        context.source.sendSuccess(
                                            { Component.literal("Left " + teamId.asString()) },
                                            true,
                                        )
                                        1
                                    },
                                ),
                        )
                        .then(
                            literal("context")
                                .then(
                                    literal("personal").executes { context ->
                                        val player = context.source.playerOrException
                                        val service = TeamService.get(context.source.server)
                                        val current = service.workContext(player.uuid)
                                        service.setWorkContext(
                                            player.uuid,
                                            OwnerRef.Player(player.uuid),
                                            current.revision,
                                        )
                                        context.source.sendSuccess(
                                            { Component.literal("Work context set to personal") },
                                            false,
                                        )
                                        1
                                    },
                                )
                                .then(
                                    argument("team", uuid()).executes { context ->
                                        val player = context.source.playerOrException
                                        val teamId = TeamId.nativeTeam(context.getArgument("team", UUID::class.java))
                                        val service = TeamService.get(context.source.server)
                                        val current = service.workContext(player.uuid)
                                        service.setWorkContext(player.uuid, OwnerRef.Team(teamId), current.revision)
                                        context.source.sendSuccess(
                                            { Component.literal("Work context set to " + teamId.asString()) },
                                            false,
                                        )
                                        1
                                    },
                                ),
                        )
                        .then(
                            literal("list").executes { context ->
                                val player = context.source.playerOrException
                                val service = TeamService.get(context.source.server)
                                val primary = service.primaryTeam(player.uuid).orElse(null)
                                val partTime = service.partTimeTeams(player.uuid)
                                context.source.sendSuccess(
                                    {
                                        Component.literal(
                                            "Primary=" + primary + ", part-time=" + partTime.joinToString(),
                                        )
                                    },
                                    false,
                                )
                                1
                            },
                        ),
            )
    }
}
