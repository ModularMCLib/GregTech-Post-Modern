package com.modularmc.gtpm.common.team

import com.modularmc.gtpm.api.team.MembershipKind
import com.modularmc.gtpm.api.team.OwnerRef
import com.modularmc.gtpm.api.team.TeamErrorCode
import com.modularmc.gtpm.api.team.TeamId
import com.modularmc.gtpm.api.team.TeamRecord
import com.modularmc.gtpm.api.team.TeamResult

import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.EntityArgument.getPlayer
import net.minecraft.commands.arguments.EntityArgument.player
import net.minecraft.commands.arguments.UuidArgument.getUuid
import net.minecraft.commands.arguments.UuidArgument.uuid
import net.minecraft.commands.arguments.ResourceLocationArgument.getId
import net.minecraft.commands.arguments.ResourceLocationArgument.id
import net.minecraft.network.chat.Component

import com.mojang.brigadier.arguments.BoolArgumentType.bool
import com.mojang.brigadier.arguments.StringArgumentType.greedyString
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext

object TeamCommands {
	@JvmStatic
	fun attach(root: LiteralArgumentBuilder<CommandSourceStack>) {
		root.then(
			literal("team")
				.then(literal("create").then(argument("name", greedyString()).executes { context ->
					val source = context.source
					val player = source.playerOrException
					run(source, {
						TeamService.get(source.server).createTeamCommand(player.uuid, context.getArgument("name", String::class.java))
					}) { team ->
						Component.literal("Created team ${team.name} (${team.id.asString()})")
					}
				}) )
				.then(literal("list").executes { context ->
					val source = context.source
					val player = source.playerOrException
					val service = TeamService.get(source.server)
					val snapshot = service.snapshot(player.uuid)
					source.sendSuccess(
						{ Component.literal("Primary=${snapshot.primary.orElse(null)}, part-time=${snapshot.partTime.joinToString()}") },
						false,
					)
					1
				})
				.then(literal("info").then(argument("team", uuid()).executes { context ->
					val source = context.source
					val teamId = nativeTeam(context)
					val team = TeamService.get(source.server).findTeam(teamId).orElse(null)
					if (team == null) {
						source.sendFailure(Component.literal("Team not found"))
						0
					} else {
						source.sendSuccess({ describe(team) }, false)
						1
					}
				}))
				.then(literal("join").then(argument("team", uuid()).executes { context ->
					val source = context.source
					val player = source.playerOrException
					run(source, {
						TeamService.get(source.server).joinCommand(player.uuid, nativeTeam(context), MembershipKind.PART_TIME)
					}) { membership ->
						Component.literal("Joined ${membership.teamId.asString()} as part-time")
					}
				}))
				.then(literal("primary").then(argument("team", uuid()).executes { context ->
					val source = context.source
					val player = source.playerOrException
					run(source, {
						TeamService.get(source.server).joinCommand(player.uuid, nativeTeam(context), MembershipKind.PRIMARY)
					}) { membership ->
						Component.literal("Joined ${membership.teamId.asString()} as primary")
					}
				}))
				.then(literal("invite").then(argument("player", player()).then(argument("team", uuid()).executes { context ->
					val source = context.source
					val actor = source.playerOrException
					val target = getPlayer(context, "player")
					val service = TeamService.get(source.server)
					run(source, {
						val teamId = nativeTeam(context)
						val team = service.findTeam(teamId).orElse(null)
						if (team == null) {
							TeamResult.Failure(TeamErrorCode.TEAM_NOT_FOUND)
						} else {
							service.invite(actor.uuid, teamId, target.uuid, MembershipKind.PRIMARY, Long.MAX_VALUE, team.revision)
						}
					}) { invitation ->
						Component.literal("Invitation ${invitation.id} sent to ${target.name.string}")
					}
				})))
				.then(literal("invitations").executes { context ->
					val source = context.source
					val player = source.playerOrException
					val invitations = TeamService.get(source.server).invitations(player.uuid)
					source.sendSuccess({ Component.literal(invitations.joinToString { "${it.id} -> ${it.teamId.asString()}" }) }, false)
					1
				})
				.then(literal("accept").then(argument("invitation", uuid()).executes { context ->
					val source = context.source
					val player = source.playerOrException
					run(source, { TeamService.get(source.server).acceptInvite(player.uuid, getUuid(context, "invitation")) }) { membership ->
						Component.literal("Joined ${membership.teamId.asString()} as ${membership.kind.name.lowercase()}")
					}
				}))
				.then(literal("decline").then(argument("invitation", uuid()).executes { context ->
					val source = context.source
					val player = source.playerOrException
					run(source, { TeamService.get(source.server).declineInvite(player.uuid, getUuid(context, "invitation")) }) {
						Component.literal("Invitation declined")
					}
				}))
				.then(literal("leave").then(argument("team", uuid()).executes { context ->
					val source = context.source
					val player = source.playerOrException
					val service = TeamService.get(source.server)
					val membership = service.memberships(player.uuid).firstOrNull { it.teamId == nativeTeam(context) }
					if (membership == null) {
						source.sendFailure(Component.literal("You are not a member of this team"))
						0
					} else {
						service.leave(player.uuid, membership.teamId)
						source.sendSuccess({ Component.literal("Left ${membership.teamId.asString()}") }, true)
						1
					}
				}))
				.then(literal("transfer").then(argument("team", uuid()).then(argument("player", player()).executes { context ->
					val source = context.source
					val actor = source.playerOrException
					val teamId = nativeTeam(context)
					val team = TeamService.get(source.server).findTeam(teamId).orElse(null)
					if (team == null) {
						source.sendFailure(Component.literal("Team not found"))
						0
					} else {
						run(source, {
							TeamService.get(source.server).transferLeadership(teamId, actor.uuid, getPlayer(context, "player").uuid, team.revision)
						}) { updated -> Component.literal("Leadership transferred to ${updated.leader.orElse(null)}") }
					}
				})))
				.then(literal("archive").then(argument("team", uuid()).executes { context ->
					val source = context.source
					val actor = source.playerOrException
					val teamId = nativeTeam(context)
					val team = TeamService.get(source.server).findTeam(teamId).orElse(null)
					if (team == null) {
						source.sendFailure(Component.literal("Team not found"))
						0
					} else {
						run(source, { TeamService.get(source.server).archiveCommand(teamId, actor.uuid, team.revision) }) {
							Component.literal("Archived ${it.id.asString()}")
						}
					}
				}))
				.then(literal("recover").then(argument("team", uuid()).executes { context ->
					val source = context.source
					val actor = source.playerOrException
					run(source, { TeamService.get(source.server).recover(nativeTeam(context), actor.uuid) }) {
						Component.literal("Recovered ${it.id.asString()}")
					}
				}))
				.then(literal("context")
					.then(literal("personal").executes { context ->
						val source = context.source
						val player = source.playerOrException
						val service = TeamService.get(source.server)
						val current = service.workContext(player.uuid)
						service.setWorkContext(player.uuid, OwnerRef.Player(player.uuid), current.revision)
						source.sendSuccess({ Component.literal("Work context set to personal") }, false)
						1
					})
					.then(argument("team", uuid()).executes { context ->
						val source = context.source
						val player = source.playerOrException
						val service = TeamService.get(source.server)
						val current = service.workContext(player.uuid)
						service.setWorkContext(player.uuid, OwnerRef.Team(nativeTeam(context)), current.revision)
						source.sendSuccess({ Component.literal("Work context set to ${nativeTeam(context).asString()}") }, false)
						1
					}))
				.then(policyCommand())
				.then(organizationCommand())
				.then(approvalCommand())
				.then(literal("assets").executes { context ->
					val source = context.source
					val player = source.playerOrException
					val service = TeamService.get(source.server)
					val assets = service.assetsFor(service.workContext(player.uuid).owner)
					source.sendSuccess({ Component.literal(assets.joinToString { "${it.provider}|${it.instanceId}" }) }, false)
					1
				})
		)
	}

	private fun policyCommand(): LiteralArgumentBuilder<CommandSourceStack> {
		val policy = literal("policy")
		val team = argument("team", uuid())
		val canUse = argument("can_use", bool())
		val canBreak = argument("can_break", bool()).executes { context ->
			val source = context.source
			val actor = source.playerOrException
			val teamId = nativeTeam(context)
			val service = TeamService.get(source.server)
			val record = service.findTeam(teamId).orElse(null)
			if (record == null) {
				source.sendFailure(Component.literal("Team not found"))
				0
			} else {
				run(source, {
					service.setPartTimeMachinePolicyCommand(
						actor.uuid,
						teamId,
						context.getArgument("can_use", Boolean::class.java),
						context.getArgument("can_break", Boolean::class.java),
						record.revision,
					)
				}) { updated -> Component.literal("Updated policy at revision ${updated.revision}") }
			}
		}
	canUse.then(canBreak)
	team.then(canUse)
	policy.then(team)
	return policy
	}

	private fun organizationCommand(): LiteralArgumentBuilder<CommandSourceStack> {
		val organization = literal("organization")
		val department = literal("department")
		val create = literal("create")
		val team = argument("team", uuid())
		val name = argument("name", greedyString()).executes { context ->
			val source = context.source
			val actor = source.playerOrException
			run(source, {
				TeamService.get(source.server).createDepartment(
					actor.uuid,
					nativeTeam(context),
					context.getArgument("name", String::class.java),
					null,
				)
			}) { departmentRecord -> Component.literal("Created department ${departmentRecord.name}") }
		}
		team.then(name)
		create.then(team)
		department.then(create)
		organization.then(department)
		return organization
	}

	private fun approvalCommand(): LiteralArgumentBuilder<CommandSourceStack> {
		val approval = literal("approval")
		val submit = literal("submit")
		val submitTeam = argument("team", uuid())
		val requestType = argument("request_type", id())
		val payload = argument("payload", greedyString()).executes { context ->
			val source = context.source
			val actor = source.playerOrException
			val service = TeamService.get(source.server)
			val team = service.findTeam(nativeTeam(context)).orElse(null)
			if (team == null) {
				source.sendFailure(Component.literal("Team not found"))
				0
			} else {
				run(source, {
					service.submitApproval(
						actor.uuid,
						team.id,
						getId(context, "request_type"),
						context.getArgument("payload", String::class.java),
						team.revision,
					)
				}) { request -> Component.literal("Submitted approval ${request.id}") }
			}
		}
		requestType.then(payload)
		submitTeam.then(requestType)
		submit.then(submitTeam)

		val decide = literal("decide")
		val request = argument("request", uuid())
		val approved = argument("approved", bool()).executes { context ->
			val source = context.source
			val actor = source.playerOrException
			run(source, {
				TeamService.get(source.server).decideApproval(
					actor.uuid,
					getUuid(context, "request"),
					context.getArgument("approved", Boolean::class.java),
				)
			}) { result -> Component.literal("Approval ${result.id} is ${result.status}") }
		}
		request.then(approved)
		decide.then(request)

		approval.then(submit)
		approval.then(decide)
		return approval
	}

	private fun nativeTeam(context: CommandContext<CommandSourceStack>): TeamId =
		TeamId.nativeTeam(getUuid(context, "team"))

	private fun describe(team: TeamRecord): Component = Component.literal(
		"${team.name} ${team.id.asString()} status=${team.status} leader=${team.leader.orElse(null)} " +
			"join=${team.joinPolicy} visibility=${team.visibility} revision=${team.revision}",
	)

	private fun <T> run(
		source: CommandSourceStack,
		operation: () -> TeamResult<T>,
		successText: (T) -> Component,
	): Int {
		return when (val result = operation()) {
			is TeamResult.Success -> {
				source.sendSuccess({ successText(result.value) }, true)
				1
			}

			is TeamResult.Failure -> {
				source.sendFailure(Component.literal("Team command failed: ${result.code.name}"))
				0
			}
		}
	}
}
