package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHelper
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolder
import com.modularmc.gtpm.api.item.component.IItemUIFactory
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.BatchExecutor
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest
import com.modularmc.gtpm.api.multiblock.autobuild.batch.*
import com.modularmc.gtpm.api.multiblock.autobuild.bindSources
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections
import com.modularmc.gtpm.api.multiblock.preview.ResolvedStructure
import com.modularmc.gtpm.api.registry.GTRegistries
import com.modularmc.gtpm.api.sync_system.annotations.*
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.managed.SyncItem
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.terminal.TerminalDefinitionPage
import com.modularmc.gtpm.client.gui.multiblock.terminal.TerminalPage
import com.modularmc.gtpm.common.machine.owner.MachineOwner
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation

import com.modularmc.mmclutils.api.collection.map.enums.Enum2IntMap
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.*

class TerminalBehavior(stack: ItemStack = ItemStack.EMPTY, registries: RegistryAccess = RegistryAccess.EMPTY) :
	ItemSyncHolder(stack, registries),
	IItemUIFactory,
	SyncItem {
	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant(
				id = "terminal.access_denied",
				source = "You do not have permission to use this controller.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "你没有权限操作这台主机。")],
			),
			Variant(
				id = "terminal.controller_missing",
				source = "The bound controller is missing or has been replaced.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定的主机不存在或已被替换。")],
			),
			Variant(
				id = "terminal.controller_item_missing",
				source = "Keep one controller item in your inventory before placing the whole structure.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "整体放置前，请在物品栏中准备一个主机方块。")],
			),
			Variant(
				id = "terminal.open",
				source = "Use in the air to choose a structure. Right-click a controller to bind. Sneak-use applies a saved fill plan.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "对空使用选择结构，右键主机绑定，潜行使用复用已保存的补齐方案。")],
			),
			Variant(
				id = "terminal.open_failed",
				source = "Could not open the terminal interface.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无法打开终端界面。")],
			),
			Variant(
				id = "terminal.out_of_range",
				source = "The bound controller is out of reach.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定的主机超出操作范围。")],
			),
			Variant(
				id = "terminal.unbound",
				source = "Bind the terminal to a multiblock controller first.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请先将终端绑定至多方块主机。")],
			),
			Variant(
				id = "terminal.unloaded",
				source = "The bound controller's chunk is not loaded.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定主机所在的区块尚未加载。")],
			),
			Variant(
				id = "terminal.wrong_dimension",
				source = "The bound controller is in another dimension.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定的主机位于其他维度。")],
			),
			Variant(
				id = "terminal.bound",
				source = "Bound to %s at %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定至 %s，坐标：%s。")],
			),
		],
	)
	@SaveField
	var position: BlockPos = BlockPos.ZERO

		private set

	@SaveField var dimension: ResourceLocation = Level.OVERWORLD.location()
		private set

	@SaveField private var definitionId: ResourceLocation? = null

	@SaveField private var planOwner: ResourceLocation? = null

	@SaveField private val savedPlan: ObjectList<StructureRequest> = ObjectArrayList()

	@SaveField private val savedHatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField private val placementTiers: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField private val placementHatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField private var savedCasings = true

	@SaveField private var savedWireless = false

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant(
				id = "terminal.choose_definition",
				source = "Choose a multiblock definition before placing it.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选择要搭建的多方块结构。")],
			),
			Variant(
				id = "terminal.choose_definition_hint",
				source = "Select a registered structure. The terminal will preview it from your inventory.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选择已注册结构，终端会根据你的库存生成预览。")],
			),
			Variant(
				id = "terminal.no_definitions",
				source = "No multiblock definitions are available.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "没有可用的多方块结构定义。")],
			),
			Variant(
				id = "terminal.placement_status",
				source = "Building",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "搭建中")],
			),
			Variant(
				id = "terminal.placement_help",
				source = "R rotate · Shift+R reverse · Scroll height · Shift+scroll depth · Right-click menu",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "R 旋转 · Shift+R 反向 · 滚轮高度 · Shift+滚轮深度 · 右键菜单")],
			),
			Variant(
				id = "terminal.placement_menu",
				source = "Placement",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "搭建")],
			),
			Variant(
				id = "terminal.placement_rotate_left",
				source = "Rotate counter-clockwise",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "逆时针旋转")],
			),
			Variant(
				id = "terminal.placement_rotate_right",
				source = "Rotate clockwise",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "顺时针旋转")],
			),
			Variant(
				id = "terminal.placement_place",
				source = "Place structure",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "放置结构")],
			),
			Variant(
				id = "terminal.placement_cancel",
				source = "Cancel",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "取消")],
			),
		],
	)
	@SaveField
	@SyncBoth
	internal var placementFront = Direction.NORTH

	@SaveField @SyncBoth
	internal var placementUp = Direction.UP

	@SaveField @SyncBoth
	internal var replaceMode = false

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant(
				id = "terminal.build_now",
				source = "Build now",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "开始搭建")],
			),
			Variant(
				id = "terminal.replace_now",
				source = "Replace",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "替换搭建")],
			),
			Variant(
				id = "terminal.replace_hint",
				source = "Fill gaps and replace mismatches. Keep matching blocks and hatches.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "补齐缺格，只替换不符合要求的方块。保留匹配的方块和舱室。",
					),
				],
			),
			Variant(
				id = "terminal.dismantle",
				source = "Dismantle",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "执行拆除")],
			),
			Variant(
				id = "terminal.confirm",
				source = "Confirm",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "确认拆除")],
			),
			Variant(
				id = "terminal.confirm_hint",
				source = "Click again within three seconds to dismantle the selected structures.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请在三秒内再次点击，确认拆除所选结构。")],
			),
			Variant(
				id = "terminal.materials",
				source = "Need %s · Short %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "需 %s · 缺 %s")],
			),
			Variant(
				id = "terminal.targets",
				source = "Remove %s blocks",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "待拆 %s 个方块")],
			),
			Variant(
				id = "terminal.build_hint",
				source = "Fill empty positions and leave installed blocks in place.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "仅补齐空位。已占用的位置会跳过。",
					),
				],
			),
			Variant(
				id = "terminal.demolish_hint",
				source = "Only remove matching blocks. Skip the controller, air and wildcard positions.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "只拆除符合原结构规则的方块。跳过主机及标为“空气”或“任意”的位置。",
					),
				],
			),
			Variant(
				id = "terminal.result",
				source = "%s · P:%s R:%s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s · 放置:%s 拆除:%s")],
			),
			Variant(
				id = "terminal.added",
				source = "Fill %s · Replace %s · Skip %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "补 %s · 换 %s · 跳过 %s")],
			),
			Variant(
				id = "terminal.demand",
				source = "%s needed · %s available · %s missing",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "需要 %s · 可用 %s · 缺 %s")],
			),
			Variant(
				id = "terminal.no_changes",
				source = "No changes",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无需更改")],
			),
		],
	)
	@SaveField
	@SyncBoth
	internal var mode = StructureOperation.BUILD

	@SaveField @SyncBoth
	internal val retained: ObjectSet<String> = ObjectLinkedOpenHashSet()

	@SaveField @SyncBoth
	internal val area: ObjectSet<BlockPos> = ObjectLinkedOpenHashSet()

	@SaveField @SyncBoth
	internal var noHatchMode = true

	@SaveField @SyncBoth
	internal var flipMode = false

	@SaveField @SyncBoth
	internal var wireless = false

	@SaveField @SyncBoth
	internal val favorites: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SyncBoth internal val hatches: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SyncBoth internal val tierChoices: Object2ObjectMap<String, ResourceLocation> = Object2ObjectLinkedOpenHashMap()

	@SaveField @SyncBoth
	internal val dimensions: Reference2IntMap<PatternAxis> = Enum2IntMap(PatternAxis::class.java)

	@SaveField @SyncBoth
	internal val choices: Object2ObjectMap<String, String> = Object2ObjectLinkedOpenHashMap()

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant(
				id = "terminal.me",
				source = "ME supply",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "ME 取料")],
			),
			Variant(
				id = "terminal.stock",
				source = "Materials",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "用料")],
			),
			Variant(
				id = "terminal.scope",
				source = "Selection (%s)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "仅选区 %s 格")],
			),
			Variant(
				id = "terminal.whole",
				source = "Entire structure",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "整个结构")],
			),
			Variant(
				id = "terminal.review",
				source = "Review changes",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "核对差异")],
			),
			Variant(
				id = "terminal.keep",
				source = "Keep",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "保留")],
			),
			Variant(
				id = "terminal.swap",
				source = "Replace",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "替换")],
			),
			Variant(
				id = "terminal.protect",
				source = "Protected",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已保护")],
			),
			Variant(
				id = "terminal.favorite",
				source = "Default next time",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "收藏为下次默认")],
			),
			Variant(
				id = "terminal.unfavorite",
				source = "Clear default",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "取消收藏")],
			),
			Variant(
				id = "terminal.invalid_hatch",
				source = "This position does not accept %s. Reset hatch choices.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "该位置不接受 %s，请重置仓室选型")],
			),
			Variant(
				id = "terminal.hatch_pick",
				source = "Assign hatches · %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "指定仓室 · %s 格")],
			),
			Variant(
				id = "terminal.hatch_reset",
				source = "Auto-select · %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "恢复自动选仓 · %s 格")],
			),
			Variant(
				id = "terminal.preset",
				source = "Save plan",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "保存方案")],
			),
			Variant(
				id = "terminal.saved",
				source = "Sneak-use a matching controller to fill gaps.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "方案已保存，潜行右键同种主机即可补齐。")],
			),
			Variant(
				id = "terminal.items",
				source = "%s × %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s × %s")],
			),
			Variant(
				id = "terminal.choose",
				source = "Choose blocks",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选材")],
			),
			Variant(
				id = "terminal.ports",
				source = "Hatch selection",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "仓室选材")],
			),
			Variant(
				id = "terminal.more",
				source = "More options",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "更多设置")],
			),
			Variant(
				id = "terminal.projection",
				source = "Project",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "投影")],
			),
		],
	)
	@SaveField
	@SyncBoth
	internal val selectedStructures: ObjectSet<String> = ObjectLinkedOpenHashSet(ObjectList.of(MultiblockControllerMachine.DEFAULT_STRUCTURE))

	internal val gradeOptions = Object2ObjectLinkedOpenHashMap<String, Object2ObjectMap<String, ObjectList<ResourceLocation>>>()

	@SyncToClient internal val structures: Object2ObjectMap<String, StructureRequest> = Object2ObjectLinkedOpenHashMap()

	@SyncToClient internal val included: ObjectSet<String> = ObjectLinkedOpenHashSet()

	@SyncToClient internal var preview: ResolvedStructure? = null

	@SyncToClient internal var status: BatchStatus? = null

	@field:TransVariants(
		keyPrefix = "gtpm.multiblock.autobuild",
		value = [
			Variant(
				id = "commit_material_failed",
				source = "Could not commit material for %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无法提交位置 %s 的材料。")],
			),
			Variant(
				id = "count_overflow",
				source = "Automatic-build material counts exceeded the supported range.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建材料数量超出支持范围。")],
			),
			Variant(
				id = "failed",
				source = "Auto-build failed.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建失败。")],
			),
			Variant(
				id = "invalid_repeat",
				source = "Invalid repeat count: %d.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无效重复次数：%d。")],
			),
			Variant(
				id = "invalid_target_level",
				source = "The player and multiblock controller are not in the same server level.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "玩家与多方块主机不在同一个服务端维度。")],
			),
			Variant(
				id = "invalid_tier",
				source = "Invalid tier %2\$d for category %1\$s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "类别 %1\$s 的等级 %2\$d 无效。")],
			),
			Variant(
				id = "missing_material",
				source = "Missing material for %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "位置 %s 缺少材料。")],
			),
			Variant(
				id = "no_candidate",
				source = "No placeable candidate for %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "位置 %s 没有可放置候选。")],
			),
			Variant(
				id = "pattern_unavailable",
				source = "Multiblock structure pattern is not available: %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "多方块结构样式不可用：%s。")],
			),
			Variant(
				id = "player_inventory_unavailable",
				source = "The player's inventory is unavailable.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "玩家物品栏不可用。")],
			),
			Variant(
				id = "refund_failed",
				source = "Committed automatic-build material could not be returned to its source.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已提交的自动搭建材料无法返还原来源。")],
			),
			Variant(
				id = "status.failed",
				source = "Failed",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "失败")],
			),
			Variant(
				id = "status.partial_success",
				source = "Partially successful",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "部分成功")],
			),
			Variant(
				id = "status.success",
				source = "Successful",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "成功")],
			),
			Variant(
				id = "success",
				source = "Auto-build completed: placed %d, removed %d, stages %d.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建完成：放置 %d，拆除 %d，阶段 %d。")],
			),
			Variant(
				id = "unknown_tier_category",
				source = "Unknown tier block category: %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "未知等级方块类别：%s。")],
			),
			Variant(
				id = "unloaded",
				source = "Target position is not loaded: %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "目标位置未加载：%s。")],
			),
			Variant(
				id = "unsupported_liquid_candidate",
				source = "Liquid candidate is not supported: %s.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "暂不支持流体候选：%s。")],
			),
			Variant(
				id = "pattern_reloaded_incompatible",
				source = "The multiblock pattern changed incompatibly. Reopen the terminal.",
				translations = [
					Translation(
						locale = MinecraftLocale.ZH_CN,
						text = "多方块结构样式发生了不兼容变更，请重新打开终端。",
					),
				],
			),
			Variant(
				id = "execution_failed",
				source = "Automatic building failed; the bound terminal session was closed.",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建失败，已关闭绑定的终端会话。")],
			),
			Variant(
				id = "execution_result",
				source = "Auto-build %s: %s placed, %s removed",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建%s：放置%s，拆除%s")],
			),
		],
	)
	@SyncToClient
	internal var firstProblem: Component? = null

	@SyncToClient internal var placed = 0

	@SyncToClient internal var removed = 0

	@SyncToServer internal var settingsRevision = 0

	@SyncToClient internal var acceptedRevision = 0
	internal var refreshUI = false
	private var openedController: MultiblockControllerMachine? = null
	private var openedPlayer: ServerPlayer? = null
	private var boundSources: ObjectList<MaterialRequest.Result> = ObjectList.of()
	private var patternGeneration = 0L

	@ClientFieldChangeListener(fieldName = ["structures", "included", "preview", "acceptedRevision", "status", "firstProblem", "placed", "removed"])
	fun onTerminalChanged() {
		refreshUI = true
	}

	// The revision changes even if the requested toggle produces an identical preview.
	@ServerFieldChangeListener(fieldName = ["settingsRevision"])
	private fun acknowledgeSettings() {
		val controller = openedController ?: return
		status = null
		firstProblem = null
		initialize(controller.definition)
		refresh()
		acceptedRevision = settingsRevision
	}

	@RPCMethod
	fun savePlan(sender: RPCSender, revision: Int) {
		val player = sender.asPlayer() ?: return
		val controller = openedController ?: return
		if (player !== openedPlayer || acceptedRevision != revision || mode != StructureOperation.BUILD || area.isNotEmpty()) return
		// Structure requests are immutable snapshots. Retain neither the menu's live selections nor its storage sessions.
		savedPlan.clear()
		for (name in controller.definition.structureOrder) {
			if (name in included) savedPlan.add(structures.getValue(name))
		}
		planOwner = controller.definition.id
		savedHatches.clear()
		if (!noHatchMode) savedHatches.putAll(hatches)
		savedCasings = noHatchMode
		savedWireless = wireless
		saveToStack()
		player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.saved"), true)
	}

	@RPCMethod
	fun preparePlacement(sender: RPCSender, revision: Int) {
		val player = sender.asPlayer() ?: return
		if (player !== openedPlayer || acceptedRevision != revision || mode != StructureOperation.BUILD || replaceMode || area.isNotEmpty()) return
		placementTiers.clear()
		placementTiers.putAll(tierChoices)
		placementHatches.clear()
		placementHatches.putAll(hatches)
		saveToStack()
	}

	@RPCMethod
	fun selectDefinition(sender: RPCSender, id: ResourceLocation) {
		val player = sender.asPlayer() ?: return
		if (player !== openedPlayer || player.isSpectator) return
		val hand = when {
			player.mainHandItem === stack -> InteractionHand.MAIN_HAND
			player.offhandItem === stack -> InteractionHand.OFF_HAND
			else -> return
		}
		val definition = GTRegistries.MACHINES.get(id) as? MultiblockMachineDefinition ?: return
		if (definitionId != definition.id) {
			dimensions.clear()
			choices.clear()
			selectedStructures.clear()
			selectedStructures.add(MultiblockControllerMachine.DEFAULT_STRUCTURE)
			flipMode = false
		}
		definitionId = definition.id
		position = player.blockPosition().relative(player.direction).immutable()
		dimension = player.level().dimension().location()
		placementFront = player.direction
		placementUp = Direction.UP
		saveToStack()
		player.closeContainer()
		if (!openConfigured(player, hand)) reject(player, "open_failed")
	}

	@RPCMethod
	fun execute(sender: RPCSender, fingerprint: Long) {
		val player = sender.asPlayer() ?: return
		val controller = openedController ?: return
		if (player !== openedPlayer || preview?.fingerprint?.toULong(16)?.toLong() != fingerprint) return
		try {
			val result = controller.autoBuildBatch(player, request(controller.definition), fingerprint)
			refresh()
			status = result.status
			placed = result.placed
			removed = result.removed
			firstProblem = result.structures.firstNotNullOfOrNull { it.problems.firstOrNull()?.message } ?: firstProblem
			val message = Component.translatable("gtpm.multiblock.autobuild.status." + result.status.name.lowercase())
			player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.execution_result", message, placed, removed), true)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Terminal execution failed for {}", definitionId, exception)
			player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.execution_failed"), true)
			player.closeContainer()
		}
	}

	/** Place a fresh controller at a client-selected anchor, then reuse the normal batch transaction. */
	internal fun placeWhole(player: ServerPlayer, anchor: BlockPos, front: Direction, up: Direction, fingerprint: Long) {
		val hand = when {
			player.mainHandItem === stack -> InteractionHand.MAIN_HAND
			player.offhandItem === stack -> InteractionHand.OFF_HAND
			else -> return
		}
		if (mode != StructureOperation.BUILD || replaceMode || area.isNotEmpty() || front.axis == up.axis) return
		if (dimension != player.level().dimension().location()) return reject(player, "wrong_dimension").let { }
		val bound = boundController(player)
		val definition = definitionId?.let { GTRegistries.MACHINES.get(it) as? MultiblockMachineDefinition }
			?: return reject(player, "unbound").let { }
		if (bound != null && !canAccess(bound, player, hand)) return reject(player, "access_denied").let { }
		if (player.isSpectator || player.distanceToSqr(Vec3.atCenterOf(anchor)) > 4096.0 || !player.level().isLoaded(anchor)) return

		if (placementTiers.isNotEmpty()) tierChoices.putAll(placementTiers)
		if (placementHatches.isNotEmpty()) {
			hatches.clear()
			hatches.putAll(placementHatches)
		}
		initialize(definition)
		boundSources = sources(player, wireless)
		val liveRequest = request(definition)
		val livePlan = if (bound != null) {
			BatchPlanner().resolveBatch(bound, player, liveRequest)
		} else {
			BatchPlanner().resolvePlacement(definition, player, liveRequest, position, placementFront, placementUp)
		}
		if (livePlan.plan.fingerprint != fingerprint) {
			player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.stale_plan"), true)
			return
		}
		val targetRequest = BatchRequest(
			liveRequest.structures,
			BuildScope(false, retained, ObjectSet.of(), hatches),
			noHatchMode,
			boundSources,
		)
		val target = BatchPlanner().resolvePlacement(definition, player, targetRequest, anchor, front, up)
		val targetProblem = target.plan.sharedProblems.firstOrNull()
			?: target.plan.executionOrder().firstNotNullOfOrNull { it.problems.firstOrNull() }
		if (targetProblem != null || target.plan.mergedCells.isEmpty()) {
			targetProblem?.message?.let { player.displayClientMessage(it, true) }
			return
		}
		val controllerItem = definition.block.asItem()
		if (controllerItem !is BlockItem) return
		val sourceSlot = player.inventory.items.indexOfFirst { it.`is`(controllerItem) }
		if (sourceSlot < 0 && !player.isCreative) {
			player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.controller_item_missing"), true)
			return
		}
		val sourceStack = if (sourceSlot >= 0) player.inventory.getItem(sourceSlot) else ItemStack(controllerItem)
		val placement = BlockPlaceContext(
			player.level(),
			player,
			InteractionHand.MAIN_HAND,
			sourceStack.copyWithCount(1),
			BlockHitResult.miss(Vec3.atCenterOf(anchor), Direction.UP, anchor),
		)
		if (!controllerItem.place(placement).consumesAction()) return
		if (!player.isCreative) sourceStack.shrink(1)
		target.plan.mergedCells[BlockPos.ZERO]?.representative()?.blockState?.let { desired ->
			if (desired.block == player.level().getBlockState(anchor).block) player.level().setBlock(anchor, desired, 3)
		}
		val controller = MetaMachine.getMachine(player.level(), anchor) as? MultiblockControllerMachine
		if (controller == null || controller.definition.id != definition.id) {
			player.level().removeBlock(anchor, false)
			restoreControllerItem(player, controllerItem)
			return
		}
		val targetPlan = BatchPlanner().resolveBatch(controller, player, targetRequest)
		val targetFailure = targetPlan.plan.sharedProblems.firstOrNull()
			?: targetPlan.plan.executionOrder().firstNotNullOfOrNull { it.problems.firstOrNull() }
		if (targetFailure != null) {
			player.level().removeBlock(anchor, false)
			restoreControllerItem(player, controllerItem)
			player.displayClientMessage(targetFailure.message, true)
			return
		}
		val result = BatchExecutor.execute(controller, player, targetRequest, targetPlan.plan, targetPlan.plan.fingerprint)
		player.displayClientMessage(
			Component.translatable(
				"gtpm.multiblock.autobuild.execution_result",
				Component.translatable("gtpm.multiblock.autobuild.status." + result.status.name.lowercase()),
				result.placed,
				result.removed,
			),
			true,
		)
	}

	private fun restoreControllerItem(player: ServerPlayer, item: BlockItem) {
		if (player.isCreative) return
		val restored = ItemStack(item)
		if (!player.inventory.add(restored)) player.drop(restored, false)
	}

	internal fun initialize(definition: MultiblockMachineDefinition) {
		structures.clear()
		gradeOptions.clear()
		included.clear()
		val planner = BatchPlanner()
		for (name in definition.structureOrder) if (name in selectedStructures) included.add(name)
		if (included.isEmpty()) included.add(MultiblockControllerMachine.DEFAULT_STRUCTURE)
		if (mode == StructureOperation.BUILD) {
			for (name in ObjectArrayList(included)) included.addAll(definition.getRequiredStructures(name))
		}
		val shared = Object2ObjectLinkedOpenHashMap<String, ObjectList<ResourceLocation>>()
		for (name in definition.structureOrder) {
			var request = planner.defaultStructureOptions(definition, name)
			val pattern = definition.getPattern(name)
			for (choice in pattern.getChoiceDescriptors()) {
				val branch = choices[choice.id] ?: continue
				if (branch in choice.alternatives) request = request.withChoice(choice.path, branch)
			}
			var restored = PatternSelections.of(request.choices)
			for ((key, value) in choices) restored = restored.with(key, value)
			request = BatchPlanner.normalizeChoices(pattern, StructureRequest(name, request.repetitions, request.tierChoices, definition.isAllowFlip && flipMode, mode, restored))
			var repetitions = request.repetitions.toIntArray()
			val axes = pattern.getSourceDefinition().axes
			for (repeat in pattern.getRepeatDescriptors()) {
				if (repeat.minimum == repeat.maximum) continue
				val axis = PatternAxis.of(
					when (repeat.axis) {
						PatternAxis.DEPTH -> axes.depth
						PatternAxis.HEIGHT -> axes.height
						PatternAxis.WIDTH -> axes.width
					},
				)
				if (dimensions.containsKey(axis)) repetitions = pattern.resizeLayout(repetitions, request.choices, repeat.index, dimensions.getInt(axis))
			}
			request = BatchPlanner.normalizeChoices(pattern, StructureRequest(name, IntArrayList(repetitions), request.tierChoices, request.flipMode, mode, request.choices))
			structures[name] = request
			val available = planner.activeTierChoiceOptions(definition, request)
			gradeOptions[name] = if (name in included && included.size > 1) Object2ObjectLinkedOpenHashMap(available) else available
			if (name !in included) continue
			for ((group, ids) in available) {
				val previous = shared[group]
				shared[group] = if (previous == null) ids else previous.filterTo(ObjectArrayList()) { it in ids }
			}
		}
		for ((name, request) in structures) {
			val tiers = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
			val available = gradeOptions.getValue(name)
			for ((group, ids) in available) {
				val common = shared[group]
				val values = if (name in included && !common.isNullOrEmpty()) common else ids
				val selected = tierChoices[group]?.takeIf { it in values } ?: favorites[group]?.takeIf { it in values } ?: values.first()
				tiers[group] = selected
				if (name in included) tierChoices[group] = selected
				if (values !== ids) available[group] = values
			}
			structures[name] = StructureRequest(name, request.repetitions, tiers, request.flipMode, mode, request.choices)
		}
		choices.keys.removeIf { key -> (key.startsWith("$") || key.startsWith("@measure:")) && structures.values.none { key in it.choices } }
		for (request in structures.values) choices.putAll(request.choices)
		patternGeneration = generation()
	}

	private fun request(definition: MultiblockMachineDefinition): BatchRequest {
		val ordered = ObjectArrayList<StructureRequest>(included.size)
		for (name in definition.structureOrder) if (name in included) ordered.add(structures.getValue(name))
		return BatchRequest(ordered, BuildScope(replaceMode, retained, area, hatches), noHatchMode, boundSources)
	}

	private fun refresh() {
		val player = checkNotNull(openedPlayer)
		val definition = definitionId?.let { GTRegistries.MACHINES.get(it) as? MultiblockMachineDefinition }
			?: return
		if (patternGeneration != generation()) initialize(definition)
		boundSources = sources(player, wireless)
		val resolved = openedController?.let { BatchPlanner().resolveBatch(it, player, request(definition)) }
			?: BatchPlanner().resolvePlacement(definition, player, request(definition), position, placementFront, placementUp)
		// Execution errors describe the previous attempt. Recheck the live plan even after a failed build.
		val problem = resolved.plan.sharedProblems.firstOrNull()?.message
			?: resolved.plan.executionOrder().firstNotNullOfOrNull { it.problems.firstOrNull()?.message }
		if (problem != firstProblem) status = null
		firstProblem = problem
		if (preview?.fingerprint?.toULong(16)?.toLong() != resolved.plan.fingerprint) {
			status = null
			preview = ResolvedStructure.bound(definition.id, resolved)
		}
	}

	private fun sources(player: ServerPlayer, useWireless: Boolean) = MaterialRequest(ObjectList.of(), stack, null).bindSources(player) { useWireless || it != WIRELESS }

	/** A saved plan can only fill gaps. Re-resolve at the new orientation and check the live supply before committing. */
	private fun reuse(controller: MultiblockControllerMachine, player: ServerPlayer): Boolean {
		val definition = controller.definition
		if (planOwner != definition.id || savedPlan.isEmpty()) return false
		val names = ObjectLinkedOpenHashSet<String>()
		for (entry in savedPlan) {
			if (entry.mode != StructureOperation.BUILD || entry.structureName !in definition.structureOrder || !names.add(entry.structureName)) return false
			val pattern = definition.getPattern(entry.structureName)
			val repeats = pattern.getRepeatDescriptors()
			if (repeats.size != entry.repetitions.size || repeats.any { entry.repetitions.getInt(it.index) !in it.minimum..it.maximum }) return false
		}
		val scope = BuildScope(false, ObjectSet.of(), ObjectSet.of(), savedHatches)
		val request = BatchRequest(savedPlan, scope, savedCasings, sources(player, savedWireless))
		val plan = BatchPlanner().resolveWorld(controller, player, request)
		val problem = plan.sharedProblems.firstOrNull() ?: plan.buildPlans.firstNotNullOfOrNull { it.problems.firstOrNull() }
		if (problem != null) {
			player.displayClientMessage(problem.message, true)
			return false
		}
		val result = controller.autoBuildBatch(player, request, plan.fingerprint)
		val message = Component.translatable("gtpm.multiblock.autobuild.status." + result.status.name.lowercase())
		player.displayClientMessage(
			result.structures.firstNotNullOfOrNull { it.problems.firstOrNull()?.message }
				?: Component.translatable("gtpm.multiblock.autobuild.execution_result", message, result.placed, result.removed),
			true,
		)
		return true
	}

	override fun createSyncHolder(stack: ItemStack, registries: RegistryAccess) = TerminalBehavior(stack, registries)

	override fun onItemUseFirst(itemStack: ItemStack, context: UseOnContext): InteractionResult {
		val player = context.player ?: return InteractionResult.PASS
		val controller = MetaMachine.getMachine(context.level, context.clickedPos) as? MultiblockControllerMachine ?: return InteractionResult.PASS
		if (player is ServerPlayer) {
			val data = create(itemStack, player.registryAccess()) as TerminalBehavior
			if (!data.bind(controller, player, context.hand)) return InteractionResult.FAIL
		}
		return InteractionResult.sidedSuccess(context.level.isClientSide)
	}

	private fun bind(controller: MultiblockControllerMachine, player: ServerPlayer, hand: InteractionHand): Boolean {
		if (!canAccess(controller, player, hand)) return reject(player, "access_denied")
		position = controller.blockPos.immutable()
		dimension = player.level().dimension().location()
		placementFront = controller.frontFacing
		placementUp = controller.upwardsFacing
		if (definitionId != controller.definition.id) {
			dimensions.clear()
			choices.clear()
			selectedStructures.clear()
			selectedStructures.add(MultiblockControllerMachine.DEFAULT_STRUCTURE)
			flipMode = false
		}
		definitionId = controller.definition.id
		saveToStack()
		if (player.isShiftKeyDown) {
			try {
				if (reuse(controller, player)) return true
			} catch (failure: RuntimeException) {
				GTPM.LOGGER.error("Cannot apply saved terminal plan for {} at {}", definitionId, position, failure)
				return reject(player, "open_failed")
			}
		}
		return openBound(player, hand)
	}

	override fun use(item: ItemStack, level: Level, player: Player, usedHand: InteractionHand): InteractionResultHolder<ItemStack> {
		if (player is ServerPlayer) {
			val state = create(item, player.registryAccess()) as TerminalBehavior
			val opened = when {
				state.definitionId == null -> state.openUnbound(player, usedHand)
				state.boundController(player) != null -> state.openBound(player, usedHand)
				else -> state.openConfigured(player, usedHand)
			}
			if (!opened) return InteractionResultHolder.fail(item)
		}
		return InteractionResultHolder.sidedSuccess(item, level.isClientSide)
	}

	override fun canCreateUI(holder: HeldItemUIHolder, player: Player): Boolean {
		val id = definitionId
		return (id == null || GTRegistries.MACHINES.get(id) is MultiblockMachineDefinition) && isUIStillValid(holder, player)
	}

	override fun isUIStillValid(holder: HeldItemUIHolder, player: Player): Boolean {
		if (definitionId == null) return holder.isHoldingOpenedStack && !player.isSpectator
		if (!ItemStack.isSameItem(holder.held, holder.openedStack) || dimension != player.level().dimension().location()) return false
		if (player.level().isClientSide) return true
		if (!player.level().isLoaded(position)) return false
		val controller = boundController(player) ?: return holder.held === stack
		return (openedController == null || openedController === controller) && holder.held === stack && canAccess(controller, player, holder.hand)
	}

	override fun createUI(holder: HeldItemUIHolder, player: Player): UI {
		val id = definitionId
		if (id == null) {
			if (player is ServerPlayer) {
				openedController = null
				openedPlayer = player
				return UI.of(UITemplate.setBounds(UIElement(), 0, 0, MultiblockLayout.WIDTH, MultiblockLayout.HEIGHT))
			}
			return TerminalDefinitionPage.create(this)
		}
		val definition = GTRegistries.MACHINES.get(id) as MultiblockMachineDefinition
		initialize(definition)
		if (player !is ServerPlayer) return TerminalPage.create(this, definition)
		openedController = boundController(player)
		openedPlayer = player
		refresh()
		val root = object : UIElement() {
			private var refreshTicks = 0

			override fun serverTick() {
				super.serverTick()
				if (++refreshTicks < 20) return
				refreshTicks = 0
				try {
					refresh()
				} catch (exception: RuntimeException) {
					GTPM.LOGGER.error("Closed terminal after refresh failed for {}", definition.id, exception)
					player.closeContainer()
				}
			}

			override fun onRemoved() {
				openedController = null
				openedPlayer = null
				super.onRemoved()
			}
		}
		return UI.of(UITemplate.setBounds(root, 0, 0, MultiblockLayout.WIDTH, MultiblockLayout.HEIGHT))
	}

	private fun boundController(player: Player) = (MetaMachine.getMachine(player.level(), position) as? MultiblockControllerMachine)?.takeIf { it.definition.id == definitionId }

	private fun openUnbound(player: ServerPlayer, hand: InteractionHand): Boolean {
		if (player.isSpectator || player.getItemInHand(hand) !== stack) return false
		dimension = player.level().dimension().location()
		position = player.blockPosition().relative(player.direction).immutable()
		placementFront = player.direction
		placementUp = Direction.UP
		saveToStack()
		return try {
			HeldItemUIHelper.open(player, hand) || reject(player, "open_failed")
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Failed to open unbound terminal for {}", player.gameProfile.name, exception)
			reject(player, "open_failed")
		}
	}

	private fun openConfigured(player: ServerPlayer, hand: InteractionHand): Boolean {
		if (definitionId == null || player.isSpectator || player.getItemInHand(hand) !== stack) return false
		return try {
			HeldItemUIHelper.open(player, hand) || reject(player, "open_failed")
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Failed to open terminal builder for {}", player.gameProfile.name, exception)
			reject(player, "open_failed")
		}
	}

	private fun openBound(player: ServerPlayer, hand: InteractionHand): Boolean {
		if (definitionId == null) return reject(player, "unbound")
		if (dimension != player.level().dimension().location()) return reject(player, "wrong_dimension")
		if (!player.level().isLoaded(position)) return reject(player, "unloaded")
		val controller = boundController(player) ?: return reject(player, "controller_missing")
		if (player.distanceToSqr(Vec3.atCenterOf(position)) > 64) return reject(player, "out_of_range")
		if (!canAccess(controller, player, hand)) return reject(player, "access_denied")
		return try {
			openConfigured(player, hand)
		} catch (exception: RuntimeException) {
			GTPM.LOGGER.error("Failed to open terminal bound to {} at {} for {}", definitionId, position, player.gameProfile.name, exception)
			reject(player, "open_failed")
		}
	}

	private fun canAccess(controller: MultiblockControllerMachine, player: Player, hand: InteractionHand) = !player.isSpectator && player.getItemInHand(hand) === stack && controller.level === player.level() &&
		player.distanceToSqr(Vec3.atCenterOf(controller.blockPos)) <= 64 && player.level().mayInteract(player, controller.blockPos) &&
		MachineOwner.canOpenOwnerMachine(player, controller) && MachineOwner.canBreakOwnerMachine(player, controller)

	private fun reject(player: ServerPlayer, reason: String): Boolean {
		player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal." + reason), true)
		return false
	}

	companion object {

		private val WIRELESS = ResourceLocation.parse("gtpm:ae2_wireless")
	}
}
