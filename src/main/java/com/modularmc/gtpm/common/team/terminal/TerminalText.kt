package com.modularmc.gtpm.common.team.terminal

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.network.chat.Component

private const val TERMINAL_PREFIX = "gtpm.tooltip.team.terminal"

@TransPrefix(namePrefix = TERMINAL_PREFIX)
internal enum class TerminalText {
	@Trans(source = "Team terminal", translations = [Translation(ZH_CN, "团队终端")])
	TITLE,

	@Trans(source = "%s   %s   %s/%s", translations = [Translation(ZH_CN, "%s   %s   %s/%s")])
	HEADING,

	@Trans(source = "Working as %s", translations = [Translation(ZH_CN, "工作身份  %s")])
	WORK,

	@Trans(source = "Personal", translations = [Translation(ZH_CN, "个人")])
	PERSONAL,

	@Trans(source = "Confirm", translations = [Translation(ZH_CN, "确认操作")])
	CONFIRM,

	@Trans(source = "Read only", translations = [Translation(ZH_CN, "只读")])
	READONLY,

	@Trans(source = "Data changed. Review your selection.", translations = [Translation(ZH_CN, "记录已更新，请重新确认")])
	UPDATED,

	@Trans(source = "%s · No placement rights", translations = [Translation(ZH_CN, "%s · 无建造权限")])
	NO_BUILD,
	;

	operator fun invoke(vararg arguments: Any): Component = Component.translatable("$TERMINAL_PREFIX.$name", *arguments)
}

private const val HINT_PREFIX = "gtpm.tooltip.team.hint"

@TransPrefix(namePrefix = HINT_PREFIX)
internal enum class TerminalHint {
	@Trans(source = "Mode and optional scope UUID", translations = [Translation(ZH_CN, "共享模式和可选范围 UUID")])
	RESEARCH,

	@Trans(source = "Operation ID and arguments", translations = [Translation(ZH_CN, "业务操作键及参数")])
	BUSINESS,

	@Trans(source = "Select the offered asset", translations = [Translation(ZH_CN, "选择待接收的资产")])
	ACCEPTASSET,

	@Trans(source = "Select a row or enter arguments", translations = [Translation(ZH_CN, "选择记录或填写参数")])
	DEFAULT,

	@Trans(source = "Team name", translations = [Translation(ZH_CN, "输入团队名称")])
	CREATE,

	@Trans(source = "Player UUID and membership type", translations = [Translation(ZH_CN, "玩家 UUID 和主兼职类型")])
	INVITE,

	@Trans(source = "Example  OPEN PUBLIC", translations = [Translation(ZH_CN, "例 OPEN PUBLIC")])
	ADMISSION,

	@Trans(source = "Name, tag, description separated by bars", translations = [Translation(ZH_CN, "名称、简称、简介用竖线分隔")])
	PROFILE,

	@Trans(source = "Parent UUID or dash, then name", translations = [Translation(ZH_CN, "上级 UUID 或 - 及名称")])
	DEPARTMENT,

	@Trans(source = "Department UUID or dash, then name", translations = [Translation(ZH_CN, "部门 UUID 或 - 及名称")])
	POSITION,

	@Trans(source = "Player UUID and position UUID", translations = [Translation(ZH_CN, "玩家 UUID 岗位 UUID")])
	ASSIGN,

	@Trans(source = "Role and comma-separated permissions", translations = [Translation(ZH_CN, "角色名 权限键列表")])
	ROLE,

	@Trans(source = "Player, role, scope, expiry", translations = [Translation(ZH_CN, "玩家、角色、范围、到期时间")])
	APPOINT,

	@Trans(source = "Player, permission, scope, expiry", translations = [Translation(ZH_CN, "玩家、权限、范围、到期时间")])
	GRANT,

	@Trans(source = "Use and break (true/false)", translations = [Translation(ZH_CN, "兼职使用和拆除 (true/false)")])
	POLICY,

	@Trans(source = "Asset and FREEZE, PUBLIC or TRANSFER", translations = [Translation(ZH_CN, "实例 FREEZE / PUBLIC / TRANSFER")])
	PLAN,

	@Trans(source = "Asset and team:UUID or player:UUID", translations = [Translation(ZH_CN, "实例 team:UUID 或 player:UUID")])
	OFFER,

	@Trans(source = "Player UUID and add or remove", translations = [Translation(ZH_CN, "玩家 UUID add / remove")])
	REVIEWER,

	@Trans(source = "Provider ID and external UUID", translations = [Translation(ZH_CN, "提供者键 外部 UUID")])
	BIND,

	@Trans(source = "UUID and accept or decline", translations = [Translation(ZH_CN, "UUID accept / decline")])
	CANDIDATE,

	@Trans(source = "Asset ID, side, medium, in/out, rule", translations = [Translation(ZH_CN, "实例、面、介质、方向、规则")])
	PORT,

	@Trans(source = "Asset and restore, public or freeze", translations = [Translation(ZH_CN, "实例 restore / public / freeze")])
	DISPOSE,

	@Trans(source = "Archive with the current asset plan", translations = [Translation(ZH_CN, "确认按当前方案归档")])
	ARCHIVE,
	;

	private val key = "$HINT_PREFIX.$name"

	companion object {
		private val byAction = entries.associateBy { it.name.lowercase() }

		fun forAction(action: String?): Component = Component.translatable((byAction[action] ?: DEFAULT).key)
	}
}
