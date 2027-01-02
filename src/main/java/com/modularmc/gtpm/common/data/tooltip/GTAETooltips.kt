package com.modularmc.gtpm.common.data.tooltip

import com.modularmc.gtpm.api.tooltip.TipRole
import com.modularmc.gtpm.api.tooltip.TipSlot
import com.modularmc.gtpm.api.tooltip.TipSpec
import com.modularmc.gtpm.common.data.tooltip.GTTooltips.FLUID_INPUT
import com.modularmc.gtpm.common.data.tooltip.GTTooltips.FLUID_OUTPUT
import com.modularmc.gtpm.common.data.tooltip.GTTooltips.ITEM_INPUT
import com.modularmc.gtpm.common.data.tooltip.GTTooltips.ITEM_OUTPUT
import com.modularmc.gtpm.common.data.tooltip.GTTooltips.SHARING
import com.modularmc.gtpm.common.data.tooltip.GTTooltips.localized
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE
import com.modularmc.gtpm.integration.ae2.machine.MENormalInputPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine

import com.modularmc.registrate.localization.MinecraftLocale

/** Loaded by GTAEMachines when AE2 is present. */
object GTAETooltips {
	private val ME_SHARED = TipSpec.builder().line(TipRole.SUPPORTED, SHARING.component()).build()
	private val COPY_SETTINGS = REGISTRATE.tips("me_part.copy_settings") { tips, text ->
		tips.line(
			TipRole.RIGHT_CLICK,
			text.localized(
				"Sneak-right-click with a Data Stick to copy settings, or right-click to apply them",
				"手持闪存潜行右键复制设置，直接右键应用设置",
			),
		)
	}

	private val OUTPUT_BUFFER = REGISTRATE.tips("me_part.output_buffer") { tips, text ->
		tips.line(
			TipRole.FEATURE,
			text.localized(
				"Buffers output until the ME network can accept it",
				"缓存产物，直到 ME 网络可以接收",
			),
		)
	}

	@JvmField
	val ME_ITEM_INPUT = networkPort(
		"me_input_bus",
		ITEM_INPUT,
		COPY_SETTINGS,
		"Automatically fetches items from the ME network",
		"自动从 ME 网络获取物品",
	)

	@JvmField
	val ME_ITEM_OUTPUT = networkPort(
		"me_output_bus",
		ITEM_OUTPUT,
		OUTPUT_BUFFER,
		"Stores items directly in the ME network",
		"将物品直接存入 ME 网络",
	)

	@JvmField
	val ME_FLUID_INPUT = networkPort(
		"me_input_hatch",
		FLUID_INPUT,
		COPY_SETTINGS,
		"Automatically fetches fluids from the ME network",
		"自动从 ME 网络获取流体",
	)

	@JvmField
	val ME_FLUID_OUTPUT = networkPort(
		"me_output_hatch",
		FLUID_OUTPUT,
		OUTPUT_BUFFER,
		"Stores fluids directly in the ME network",
		"将流体直接存入 ME 网络",
	)

	private val REQUEST_CRAFTING = REGISTRATE.tips("me_part.request_crafting") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Requests ME crafting when network stock is insufficient", "网络库存不足时自动向 ME 网络请求合成"))
	}

	@JvmField
	val REQUEST_ITEMS = TipSpec.builder().include(ME_ITEM_INPUT).include(REQUEST_CRAFTING).build()

	@JvmField
	val REQUEST_FLUIDS = TipSpec.builder().include(ME_FLUID_INPUT).include(REQUEST_CRAFTING).build()

	@JvmField
	val OUTPUT_ASSEMBLY = REGISTRATE.tips("me_output_assembly") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Directly stores item and fluid products in the ME network", "直接将物品和流体产物存入 ME 网络"))
			.include(OUTPUT_BUFFER).include(ME_SHARED)
	}

	private val STOCKING_SLOTS = REGISTRATE.tipText("me_part.stocking_slots") {
		it.source("Stocking Slots: %s").translation(MinecraftLocale.ZH_CN, "库存配置槽：%s")
	}

	@JvmField
	val STOCKING_ITEMS = REGISTRATE.tips("me_stocking_input_bus") { tips, text ->
		tips.include(ITEM_INPUT)
			.line(TipRole.FEATURE, text.localized("Uses items directly from ME storage", "直接使用 ME 网络储存的物品"))
			.line(TipRole.FEATURE, STOCKING_SLOTS.component(MENormalInputPartMachine.CONFIG_SIZE))
			.line(
				TipRole.FEATURE,
				text.localized(
					"Auto-pull selects matching items with the largest ME stocks",
					"自动拉取优先配置 ME 网络中库存最多且符合筛选条件的物品",
				),
			)
			.include(COPY_SETTINGS).include(ME_SHARED)
	}

	@JvmField
	val STOCKING_FLUIDS = REGISTRATE.tips("me_stocking_input_hatch") { tips, text ->
		tips.include(FLUID_INPUT)
			.line(TipRole.FEATURE, text.localized("Uses fluids directly from ME storage", "直接使用 ME 网络储存的流体"))
			.line(TipRole.FEATURE, STOCKING_SLOTS.component(MENormalInputPartMachine.CONFIG_SIZE))
			.line(
				TipRole.FEATURE,
				text.localized(
					"Auto-pull selects matching fluids with the largest ME stocks",
					"自动拉取优先配置 ME 网络中库存最多且符合筛选条件的流体",
				),
			)
			.include(COPY_SETTINGS).include(ME_SHARED)
	}

	private val TAG_STOCKING = REGISTRATE.tips("me_part.tag_stocking") { tips, text ->
		tips.line(
			TipRole.FEATURE,
			text.localized("Automatically selects ME stock using the allowed and excluded tags", "根据允许和排除标签自动筛选 ME 库存"),
		)
	}

	@JvmField
	val TAG_STOCKING_ITEMS = TipSpec.builder().include(ITEM_INPUT).include(TAG_STOCKING).include(ME_SHARED).build()

	@JvmField
	val TAG_STOCKING_FLUIDS = TipSpec.builder().include(FLUID_INPUT).include(TAG_STOCKING).include(ME_SHARED).build()

	private val LINK_PROXY = REGISTRATE.tips("me_pattern_buffer.link") { tips, text ->
		tips.line(
			TipRole.RIGHT_CLICK,
			text.localized(
				"§fSneak-right-click the §6ME Pattern Buffer§f with a Data Stick, then right-click the §6ME Pattern Buffer Proxy§f to link them.",
				"§f手持闪存潜行右键§6ME样板总成§f，再右键§6ME样板总成镜像§f绑定。",
			),
		)
	}

	private val PATTERN_CAPACITY = REGISTRATE.tipText("me_pattern_buffer") {
		it.source("§6Pattern capacity: %s").translation(MinecraftLocale.ZH_CN, "§6样板容量：%s")
	}

	private val PATTERN_GUIDE = REGISTRATE.tips("me_pattern_buffer.guide") { tips, text ->
		tips.line(TipRole.HEADING, text.localized("Pattern Supply", "提供样板"))
			.line(TipRole.FEATURE, text.localized("Provides ME processing patterns for multiblocks", "为多方块结构提供 ME 加工样板"))
			.line(TipRole.FEATURE, text.localized("Each pattern buffers its dispatched ingredients separately", "各样板分别缓存下发的原料"))
			.line(TipRole.FEATURE, text.localized("Patterns can use ingredients from the shared inventory", "样板可以使用共享库存中的材料"))
			.line(
				TipRole.FEATURE,
				text.localized("The hatch can select its recipe type independently", "可独立指定仓室的配方类型"),
			)
			.line(
				TipRole.MIDDLE_CLICK,
				text.localized("Middle-click a pattern to configure its circuit and item or fluid catalysts", "对着样板按鼠标中键可单独设置电路和物品、流体催化剂"),
			)
	}

	private val CATALYST_REUSE = REGISTRATE.tips("me_catalyst_pattern_buffer") { tips, text ->
		tips.line(TipRole.BONUS, text.localized("Catalysts in the shared item slots can be reused", "共享物品槽中的催化剂可重复使用"))
	}

	@JvmField
	val PATTERN_BUFFER = patternBuffer(MEPatternBufferPartMachine.STANDARD_PATTERN_COUNT)

	@JvmStatic
	@JvmOverloads
	fun patternBuffer(capacity: Int, catalyst: Boolean = false): TipSpec = TipSpec.builder()
		.line(TipRole.STAT, PATTERN_CAPACITY.component(TipSpec.count(capacity.toLong())))
		.include(PATTERN_GUIDE)
		.apply { if (catalyst) include(CATALYST_REUSE) }
		.include(ME_SHARED).include(LINK_PROXY).build()

	@JvmField
	val WILDCARD_PATTERN_BUFFER = REGISTRATE.tips("me_wildcard_pattern_buffer") { tips, text ->
		tips.line(TipRole.STAT, PATTERN_CAPACITY.component(TipSpec.count(1)))
			.line(TipRole.FEATURE, text.localized("Generates wildcard patterns from a processing pattern", "使用加工样板生成通配样板"))
			.line(
				TipRole.FEATURE,
				text.localized("Generates recipes that match the selected recipe type and catalysts", "只生成与所选配方类型和催化剂匹配的样板"),
			)
			.line(TipRole.FEATURE, text.localized("Generated patterns can be disabled by material", "可按材料停用生成的样板"))
			.include(ME_SHARED).include(LINK_PROXY)
	}

	@JvmField
	val PATTERN_CONFIG_INPUT = REGISTRATE.tips("me_pattern_config_input") { tips, text ->
		tips.line(TipRole.REQUIREMENT, text.localized("Configured using patterns", "使用样板配置输入"))
			.line(
				TipRole.FEATURE,
				text.localized(
					"Each pattern defines a group of items and fluids to extract from the ME network",
					"每个槽位用样板配置一组输入，仓室从 ME 网络提取对应的物品与流体",
				),
			)
			.include(ME_SHARED)
	}

	@JvmField
	val PATTERN_BUFFER_PROXY = REGISTRATE.tips("me_pattern_buffer_proxy") { tips, text ->
		tips.line(
			TipRole.FEATURE,
			text.localized(
				"§fConnects a single §6ME Pattern Buffer§f to multiple machines.",
				"§f可以将一个§6ME样板总成§f连接到多台机器。",
			),
		)
			.line(
				TipRole.FEATURE,
				text.localized(
					"§fAll connected proxies share the patterns in the §6original buffer§f.",
					"§f所有已绑定的总成镜像共用§6原始总成§f中的样板。",
				),
			)
			.line(TipSlot.FEATURES, TipRole.LORE, text.localized("§fLet the factory grow!", "§f让工厂蓬勃发展！"))
			.include(ME_SHARED).include(LINK_PROXY)
	}

	private fun networkPort(id: String, inherited: TipSpec, operation: TipSpec, source: String, chinese: String): TipSpec = REGISTRATE.tips(id) { tips, text ->
		tips.include(inherited).line(TipRole.FEATURE, text.localized(source, chinese)).include(operation).include(ME_SHARED)
	}
}
