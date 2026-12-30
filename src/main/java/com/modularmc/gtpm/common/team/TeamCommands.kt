package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.*
import com.modularmc.gtpm.common.team.terminal.TeamTerminal

import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.UuidArgument.getUuid
import net.minecraft.commands.arguments.UuidArgument.uuid
import net.minecraft.network.chat.Component

import com.mojang.brigadier.arguments.StringArgumentType.getString
import com.mojang.brigadier.arguments.StringArgumentType.greedyString
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext

import java.util.UUID

private typealias Context = CommandContext<CommandSourceStack>

object TeamCommands {
	@JvmStatic
	fun attach(root: LiteralArgumentBuilder<CommandSourceStack>) {
		val team = literal("team").executes { if (TeamTerminal.open(it.source.playerOrException)) 1 else 0 }
		team.then(literal("terminal").executes { if (TeamTerminal.open(it.source.playerOrException)) 1 else 0 })
		team.then(
			literal("create").then(
				argument("name", greedyString()).executes { ctx ->
					ctx.respond { actor -> create(actor, getString(ctx, "name").trim()) }
				},
			),
		)
		for (query in listOf("list", "invitations", "search")) {
			team.then(
				literal(query).executes { ctx ->
					ctx.respond { actor ->
						val values = when (query) {
							"list" -> memberships(actor).map { TeamText.DETAIL(valueLabel(it.kind), data.teams[it.teamId]?.name.orEmpty(), it.teamId.value.toString()) }

							"invitations" -> data.invitations.values.filter { (val playerId, val status, val expiresAt) ->
								playerId == actor && status == InvitationStatus.PENDING && expiresAt > now()
							}.map { (val id, val teamId, val requestedKind) ->
								TeamText.DETAIL(id.toString(), teamId.value.toString(), valueLabel(requestedKind))
							}

							else -> data.teams.values.filter { visible(actor, it) }.map { TeamText.ITEM(it.name, it.id.value.toString()) }
						}
						TeamResult.Success(values.take(50), data.sequence)
					}
				},
			)
		}
		for (choice in listOf("accept", "decline", "withdraw")) {
			team.then(
				literal(choice).then(
					argument("invitation", uuid()).executes { ctx ->
						val expectWithdraw = when (choice) {
							"withdraw" -> true
							"decline" -> false
							else -> null
						}
						ctx.respond { actor -> answer(actor, getUuid(ctx, "invitation"), choice == "accept", expectWithdraw) }
					},
				),
			)
		}
		team.then(
			literal("context")
				.then(
					literal("personal").executes { ctx ->
						ctx.respond { actor ->
							select(actor, OwnerRef.Player(actor), workContext(actor).revision)
						}
					},
				)
				.then(
					argument("team", uuid()).executes { ctx ->
						ctx.respond { actor ->
							select(actor, OwnerRef.Team(ctx.teamId()), workContext(actor).revision)
						}
					},
				),
		)
		for (action in teamActions) {
			val node = argument("team", uuid()).executes { it.execute(action, "") }
			node.then(argument("options", greedyString()).executes { it.execute(action, getString(it, "options")) })
			team.then(literal(action).then(node))
		}
		root.then(team)
	}

	private fun Context.teamId() = TeamId.nativeTeam(getUuid(this, "team"))

	private fun Context.execute(action: String, input: String) = respond { actor ->
		val id = teamId()
		val first = input.substringBefore(' ')
		val player = if (action in listOf("invite", "transfer", "remove", "ban")) source.server.playerList.getPlayerByName(first) else null
		val args = if (player == null) input else player.uuid.toString() + input.removePrefix(first)
		act(source.server, actor, id, data.teams[id]?.revision ?: 0, action, args)
	}

	private fun Context.respond(block: TeamDirectory.(UUID) -> TeamResult<*>): Int {
		val result = TeamDirectory.get(source.server).block(source.playerOrException.uuid)
		return when (result) {
			is TeamResult.Success -> {
				val message = when (val value = result.value) {
					is TeamRecord -> TeamText.TEAM(value.name, value.id.value.toString(), result.revision)

					is MembershipRecord -> TeamText.MEMBER(valueLabel(value.kind), value.teamId.value.toString())

					is UUID -> TeamMessage.REGISTERED(value.toString())

					is Component -> value

					is Enum<*> -> valueLabel(value)

					is List<*> -> if (value.isEmpty()) {
						TeamMessage.EMPTY()
					} else {
						Component.empty().also { out ->
							value.take(32).forEachIndexed { i, entry ->
								if (i > 0) out.append("\n")
								out.append(TeamText.record(requireNotNull(entry)))
							}
						}
					}

					is String -> Component.literal(value.take(4096))

					else -> TeamMessage.SUCCESS(result.revision)
				}
				source.sendSuccess({ message }, false)
				1
			}

			is TeamResult.Failure -> {
				source.sendFailure(TeamMessage.error(result.code))
				0
			}
		}
	}
}
