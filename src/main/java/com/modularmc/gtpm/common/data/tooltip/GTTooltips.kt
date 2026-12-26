package com.modularmc.gtpm.common.data.tooltip

import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.machine.MachineTooltip
import com.modularmc.gtpm.api.machine.multiblock.CleanroomType
import com.modularmc.gtpm.api.machine.trait.NotifiableEnergyContainer
import com.modularmc.gtpm.api.machine.trait.NotifiableLaserContainer
import com.modularmc.gtpm.api.tooltip.TipLine
import com.modularmc.gtpm.api.tooltip.TipMeter
import com.modularmc.gtpm.api.tooltip.TipRole
import com.modularmc.gtpm.api.tooltip.TipSlot
import com.modularmc.gtpm.api.tooltip.TipSpec
import com.modularmc.gtpm.client.util.TooltipHelper
import com.modularmc.gtpm.common.cover.ConveyorCover
import com.modularmc.gtpm.common.cover.PumpCover
import com.modularmc.gtpm.common.data.GTDataComponents
import com.modularmc.gtpm.common.data.GTMaterials
import com.modularmc.gtpm.common.machine.multiblock.part.DataAccessHatchMachine
import com.modularmc.gtpm.common.machine.multiblock.part.DiodePartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.DualHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.EnergyHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.HyperthreadHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.LaserHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.MufflerPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.ReservoirHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.SteamHatchPartMachine
import com.modularmc.gtpm.common.machine.multiblock.part.SteamItemBusPartMachine
import com.modularmc.gtpm.common.machine.multiblock.steam.SteamParallelMultiblockMachine
import com.modularmc.gtpm.common.machine.storage.DrumMachine
import com.modularmc.gtpm.common.machine.storage.QuantumChestMachine
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine
import com.modularmc.gtpm.common.machine.trait.hpca.HPCAComponentTrait
import com.modularmc.gtpm.common.machine.trait.hpca.HPCAComputationProviderTrait
import com.modularmc.gtpm.common.machine.trait.hpca.HPCACoolantProviderTrait
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE
import com.modularmc.gtpm.config.GTPMConfigHolder
import com.modularmc.gtpm.integration.ae2.machine.MENormalInputPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine
import com.modularmc.gtpm.utils.FormattingUtil

import com.modularmc.mmclutils.utils.NumberUtils
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent

/** Tooltip definitions shared by item, block, and machine registrations. */
@TransVariants(
	keyPrefix = "gtpm.machine",
	value = [
		Variant(
			id = "locked_safe.malfunctioning",
			source = "§cMalfunctioning!",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§c故障中！")],
		), Variant(
			id = "locked_safe.requirements",
			source = "§7Replacements required:",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7需要更换以下部件：")],
		), Variant(
			id = "workbench.tooltip.0",
			source = "Better than Forestry",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "比林业的好")],
		), Variant(
			id = "workbench.tooltip.1",
			source = "Has Item Storage, Tool Storage, pulls from adjacent Inventories, and saves Recipes.",
			translations = [
				Translation(
					locale = MinecraftLocale.ZH_CN,
					text = "具有物品存储、工具存储、从相邻的存储容器中读取物品和保存配方功能。",
				),
			],
		), Variant(
			id = "workbench.tab.workbench",
			source = "Crafting",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "合成")],
		), Variant(
			id = "workbench.tab.item_list",
			source = "Storage",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "存储空间")],
		), Variant(
			id = "workbench.tab.crafting",
			source = "Crafting",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "合成")],
		), Variant(
			id = "workbench.tab.container",
			source = "Container",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "存储")],
		), Variant(
			id = "workbench.storage_note.0",
			source = "(Available items from connected",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "（相邻的物品容器中")],
		), Variant(
			id = "workbench.storage_note.1",
			source = "inventories usable for crafting)",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可参与合成的物品）")],
		),
	],
)
object GTTooltips {
	// Blocks

	@JvmField
	val BRITTLE_CHARCOAL: TipSpec = REGISTRATE.tips("brittle_charcoal") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("Produced by the Charcoal Pile Igniter.", "产自木炭堆点火器。"))
			.line(TipRole.BONUS, text.localized("Mine this to get Charcoal.", "挖掘可掉落木炭。"))
	}

	@JvmField
	val LASER_PIPE: TipSpec = REGISTRATE.tips("laser_pipe") { tips, text ->
		tips
			.line(
				TipRole.FEATURE,
				text.localized("§7Transmitting power with §fno loss§7 in straight lines", "§f无损§7传递能量，仅限直线摆放"),
			)
	}

	@JvmField
	val OPTICAL_PIPE: TipSpec = REGISTRATE.tips("optical_pipe") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("§7Transmitting §fComputation§7 or §fResearch Data§7", "§7传递§f算力§7或§f研究数据§7"))
	}

	@JvmField
	val BRONZE_CASING: TipSpec = REGISTRATE.tips("bronze_steam_casing") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("For your first Steam Machines", "用来制作你的第一批蒸汽机器"))
	}

	@JvmField
	val STEEL_CASING: TipSpec = REGISTRATE.tips("steel_steam_casing") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("For improved Steam Machines", "用来制作更高等级的蒸汽机器"))
	}

	@JvmField
	val FILTER_CASING: TipSpec = REGISTRATE.tips("filter_casing") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Creates a §aParticle-Free§7 environment", "创建一个§a无尘§7环境"))
	}

	@JvmField
	val STERILIZING_FILTER_CASING: TipSpec = REGISTRATE.tips("sterilizing_filter_casing") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Creates a §aSterilized§7 environment", "创造一个§a无菌§7环境"))
	}

	// Items

	@JvmField
	val PORTABLE_SCANNER: TipSpec = REGISTRATE.tips("portable_scanner") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Scans blocks and machines for information.", "扫描方块和机器以获取信息。"))
	}

	private val SOLAR_PANEL: TipSpec = REGISTRATE.tips("solar_panel") { tips, text ->
		val lore = text.localizedTemplate("May the Sun be with you.", "愿太阳与你同在。")
		tips.dynamicLine(TipRole.LORE) { lore.component().withStyle(TooltipHelper.RAINBOW_HSL_SLOW) }
			.line(TipRole.FEATURE, text.localized("Produces §fEnergy§7 from the §eSun§7 as §fCover§7.", "§7作§f覆盖板§7时利用§e太阳§7生产§f能量§7。"))
	}

	@JvmField
	val BASIC_SOLAR_PANEL: TipSpec = TipSpec.builder()
		.include(SOLAR_PANEL).line(TipRole.STAT, voltageOut(1, GTValues.ULV)).build()

	private val PUMP: TipSpec = REGISTRATE.tips("electric_pump") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("§7Transfers §fFluids§7 at specific rates as §fCover§7.", "§7作§f覆盖板§7时以特定速率传输§f流体§7。"))
	}

	private val REGULATOR: TipSpec = REGISTRATE.tips("fluid_regulator") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("§7Limits §fFluids§7 to specific quantities as §fCover§7.", "§7作§f覆盖板§7时限制§f流体§7的流量。"))
	}

	private val CONVEYOR: TipSpec = REGISTRATE.tips("conveyor_module") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("§7Transfers §fItems§7 at specific rates as §fCover§7.", "§7作§f覆盖板§7时以特定速率传输§f物品§7。"))
	}

	private val ROBOT_ARM: TipSpec = REGISTRATE.tips("robot_arm") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("§7Limits §fItems§7 to specific quantities as §fCover§7.", "作§f覆盖板§7时限制§f物品§7到特定数量。"))
	}

	@JvmField
	val INFINITE_WATER: TipSpec = REGISTRATE.tips("infinite_water_cover") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("§7Fills attached containers with §9Water§7 as §fCover§7.", "§7作§f覆盖板§7时为所附着的容器供§9水§7。"))
			.line(TipRole.STAT, Component.translatable("$UNIVERSAL_TOOLTIP_PREFIX.produces_fluid", 16000 / 20))
	}

	@field:Trans(source = "Inhalation", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "吸入")])
	private const val INHALATION_KEY = "gtpm.hazard_trigger.inhalation"

	@JvmField
	val FACE_MASK: TipSpec = protection(INHALATION_KEY)

	@field:Trans(source = "Skin contact", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "皮肤接触")])
	private const val SKIN_CONTACT_KEY = "gtpm.hazard_trigger.skin_contact"

	@JvmField
	val RUBBER_GLOVES: TipSpec = protection(SKIN_CONTACT_KEY)

	@JvmStatic
	fun solarPanel(tier: Int): TipSpec = TipSpec.builder().include(SOLAR_PANEL).line(TipRole.STAT, voltageOut(GTValues.V[tier], tier)).build()

	@JvmStatic
	fun pump(tier: Int): TipSpec = fluidTransfer(PUMP, tier)

	@JvmStatic
	fun regulator(tier: Int): TipSpec = fluidTransfer(REGULATOR, tier)

	@JvmStatic
	fun conveyor(tier: Int): TipSpec = itemTransfer(CONVEYOR, tier)

	@JvmStatic
	fun robotArm(tier: Int): TipSpec = itemTransfer(ROBOT_ARM, tier)

	private fun fluidTransfer(feature: TipSpec, tier: Int): TipSpec = TipSpec.builder().include(feature)
		.line(
			TipRole.STAT,
			Component.translatable(
				"$UNIVERSAL_TOOLTIP_PREFIX.fluid_transfer_rate",
				NumberUtils.formatGrouped(PumpCover.PUMP_SCALING.applyAsInt(tier).toLong()),
			),
		)
		.build()

	private fun itemTransfer(feature: TipSpec, tier: Int): TipSpec {
		val items = ConveyorCover.CONVEYOR_SCALING.applyAsInt(tier)
		val transfer = if (items >= 64 && items % 64 == 0) {
			Component.translatable(
				"$UNIVERSAL_TOOLTIP_PREFIX.item_transfer_rate_stacks",
				items / 64,
			)
		} else {
			Component.translatable("$UNIVERSAL_TOOLTIP_PREFIX.item_transfer_rate", items)
		}
		return TipSpec.builder().include(feature).line(TipRole.STAT, transfer).build()
	}

	private fun voltageOut(voltage: Long, tier: Int): Component = Component.translatable("$UNIVERSAL_TOOLTIP_PREFIX.voltage_out", voltage, GTValues.VNF[tier])

	@field:Trans(source = "Protects from:", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "免受：")])
	private const val PROTECTION_DESCRIPTION_KEY = "gtpm.hazard_trigger.protection.description"

	private fun protection(effect: String): TipSpec = TipSpec.builder()
		.group(
			Component.translatable(PROTECTION_DESCRIPTION_KEY),
			TipSpec.builder().line(TipRole.SUPPORTED, Component.translatable(effect)).build(),
		)
		.build()

	// Machines

	@field:TransVariants(
		keyPrefix = UNIVERSAL_TOOLTIP_PREFIX,
		value = [
			Variant(
				id = "amperage_in",
				source = "§eAmperage IN: §f%sA",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§e输入电流：§f%sA")],
			), Variant(
				id = "amperage_in_out",
				source = "§eAmperage IN/OUT: §f%sA",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§e输入/输出电流：§f%sA")],
			), Variant(
				id = "base_production_fluid",
				source = "§eBase Production: §f%s mB/t",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§e基础产出速率：§f%s mB/t")],
			), Variant(
				id = "deprecated",
				source = "§4§lWARNING:§r§4 DEPRECATED. WILL BE REMOVED IN A FUTURE VERSION.§r",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§4§l警告：§r§4已弃用。将在未来版本中移除。§r")],
			), Variant(
				id = "energy_storage_capacity",
				source = "§cEnergy Capacity: §r%s EU",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§c能量缓存：§r%s EU")],
			), Variant(
				id = "fluid_storage_capacity",
				source = "§9Fluid Capacity: §f%s mB",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§9流体容量：§f%s mB")],
			), Variant(
				id = "fluid_storage_capacity_mult",
				source = "§9Fluid Capacity: §f%s §7Tanks, §f%s mB §7each",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§9流体容量：§r共§f%s§7个流体槽，每个§f%s mB§7")],
			), Variant(
				id = "fluid_stored",
				source = "§2Fluid Stored: §f%s, %s mB",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§2内部流体：%2\$s mB§f%1\$s")],
			), Variant(
				id = "fluid_transfer_rate",
				source = "§bTransfer Rate: §f%s mB/t",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§b传输速率：§f%s mB/t")],
			), Variant(
				id = "item_storage_capacity",
				source = "§6Item Slots: §f%s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§6物品槽位数量：§f%s")],
			), Variant(
				id = "item_stored",
				source = "§dItem Stored: §f%s, %s items",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§d内部物品：§f%2\$s个%1\$s")],
			), Variant(
				id = "item_transfer_rate",
				source = "§bTransfer Rate: §f%s items/s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§b传输速率：§f%s物品/s")],
			), Variant(
				id = "item_transfer_rate_stacks",
				source = "§bTransfer Rate: §f%s stacks/s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§b传输速率：§f%s组/s")],
			), Variant(
				id = "max_voltage_in",
				source = "§aMax Voltage IN: §f%s (%s§f)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§a最大输入电压：§f%s（%s§f）")],
			), Variant(
				id = "max_voltage_in_out",
				source = "§aMax Voltage IN/OUT: §f%s EU/t (%s§f)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§a最大输入/输出电压：§f%s EU/t（%s§f）")],
			), Variant(
				id = "max_voltage_out",
				source = "§aMax Voltage OUT: §f%s (%s§f)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§a最大输出电压：§f%s（%s§f）")],
			), Variant(
				id = "parallel",
				source = "§dMax Parallel: §f%s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§d最大并行：§f%s")],
			), Variant(
				id = "produces_fluid",
				source = "§eProduces: §f%s mB/t",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§e产出速率：§f%s mB/t")],
			), Variant(
				id = "requires_redstone",
				source = "§4Requires Redstone power",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§4需要红石信号")],
			), Variant(
				id = "uses_per_op",
				source = "Uses §f%s EU/operation",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "每次工作时消耗§f%s EU§7")],
			), Variant(
				id = "uses_per_second",
				source = "Uses §f%s EU/s §7while working",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "工作时消耗§f%s EU/s§7")],
			), Variant(
				id = "voltage_in",
				source = "§aVoltage IN: §f%s EU/t (%s§f)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§a输入电压：§f%s EU/t（%s§f）")],
			), Variant(
				id = "voltage_in_out",
				source = "§aVoltage IN/OUT: §f%s EU/t (%s§f)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§a输入/输出电压：§f%s EU/t（%s§f）")],
			), Variant(
				id = "voltage_out",
				source = "§aVoltage OUT: §f%s EU/t (%s§f)",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§a输出电压：§f%s EU/t（%s§f）")],
			), Variant(
				id = "working_area",
				source = "§bWorking Area: §f%sx%s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§b工作范围：§f%sx%s")],
			), Variant(
				id = "working_area_chunks",
				source = "§bWorking Area: §f%sx%s Chunks",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§b工作范围：§f%sx%s 区块")],
			), Variant(
				id = "working_area_chunks_max",
				source = "§bMax Working Area: §f%sx%s Chunks",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§b最大工作范围：§f%sx%s 区块")],
			),
		],
	)
	private const val UNIVERSAL_TOOLTIP_PREFIX = "gtpm.universal.tooltip"

	@field:Trans(
		source = "§fAccepts Exactly §6One §fEnergy Hatch.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§f只允许有且仅有§6一个§f能源仓。")],
	)
	private const val EXACTLY_ONE_ENERGY_HATCH = "gtpm.multiblock.exact_hatch_1.tooltip"

	private val PIPELINE: TipSpec = REGISTRATE.tips("long_distance_pipeline") { tips, text ->
		tips
			.line(
				TipRole.FEATURE,
				text.localized("Connect with §fLong Distance Pipe§7 blocks to create a pipeline.", "使用§f长距离管道§7方块连接管道接口以创建管路。"),
			)
			.line(
				TipRole.REQUIREMENT,
				text.localized("Pipelines must have exactly §f1 Input§7 and §f1 Output§7 endpoint.", "管路必须有且仅有一个§f1输入§7接口和一个§f1输出§7接口。"),
			)
			.line(TipRole.FEATURE, text.localized("Only pipeline endpoints need to be §fchunk-loaded§7.", "只有管道接口需要被§f区块加载§7。"))
	}

	@JvmField
	val ITEM_PIPELINE: TipSpec = pipeline("item_pipeline") { GTPMConfigHolder.INSTANCE.machines.ldItemPipeMinDistance }

	@JvmField
	val FLUID_PIPELINE: TipSpec = pipeline("fluid_pipeline") { GTPMConfigHolder.INSTANCE.machines.ldFluidPipeMinDistance }

	@JvmField
	val SINGLE_ENERGY_HATCH: TipSpec = TipSpec.builder()
		.line(TipRole.REQUIREMENT, Component.translatable(EXACTLY_ONE_ENERGY_HATCH)).build()

	private fun pipeline(name: String, minDistance: () -> Int): TipSpec = REGISTRATE.tips(name) { tips, text ->
		val distance = text.localizedTemplate("§bMinimum Endpoint Distance: §f%s Blocks", "§b最低接口间距：§f%s格方块")
		tips.include(PIPELINE).dynamicLine(TipRole.STAT) {
			val minimum = minDistance()
			if (minimum > 0) distance.component(minimum) else null
		}
	}

	@JvmStatic
	fun singleEnergyHatch(): Component = Component.translatable(EXACTLY_ONE_ENERGY_HATCH)

	@field:TransVariants(
		keyPrefix = "gtpm.machine",
		value = [
			Variant(
				id = "available_recipe_map_1.tooltip",
				source = "Available Recipe Types: %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可用配方类型：%s")],
			), Variant(
				id = "available_recipe_map_2.tooltip",
				source = "Available Recipe Types: %s, %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可用配方类型：%s，%s")],
			), Variant(
				id = "available_recipe_map_3.tooltip",
				source = "Available Recipe Types: %s, %s, %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可用配方类型：%s，%s，%s")],
			), Variant(
				id = "available_recipe_map_4.tooltip",
				source = "Available Recipe Types: %s, %s, %s, %s",
				translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "可用配方类型：%s，%s，%s，%s")],
			),
		],
	)
	private const val AVAILABLE_RECIPES = "gtpm.machine.available_recipe_map_"

	@JvmStatic
	fun recipeTypes(vararg names: Component): Component {
		require(names.size in 1..4) { "Expected one to four recipe types" }
		return Component.translatable(AVAILABLE_RECIPES + names.size + ".tooltip", *names)
	}

	@field:TransVariants(
		keyPrefix = "gtpm.creative_tooltip",
		value = [
			Variant(id = "1", source = "§7You just need", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7你需要")]),
			Variant(id = "2", source = " Creative Mode", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "创造模式")]),
			Variant(id = "3", source = "§7 to use this", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7来使用它")]),
		],
	)
	@JvmField
	val CREATIVE_MODE: TipSpec = TipSpec.builder()
		.dynamicLine(TipSlot.FEATURES, TipRole.REQUIREMENT) {
			Component.translatable("gtpm.creative_tooltip.1")
				.append(Component.translatable("gtpm.creative_tooltip.2").withStyle(TooltipHelper.RAINBOW_HSL_SLOW))
				.append(Component.translatable("gtpm.creative_tooltip.3"))
		}
		.build()

	@field:Trans(
		key = "gtpm.machine.world_accelerator.description",
		source = "Tick accelerates nearby blocks in one of 2 modes: §fTile Entity§7 or §fRandom Tick§7. Use Screwdriver to change mode.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "以两种模式之一加速周围方块的更新刻：§f方块实体§r或§f随机刻§7。使用螺丝刀切换模式。")],
	)
	@JvmField
	val WORLD_ACCELERATOR: TipSpec = TipSpec.builder()
		.line(TipRole.FEATURE, Component.translatable("gtpm.machine.world_accelerator.description"))
		.build()

	// Multiblock parts

	private val SHARING: TipSpec.Template = REGISTRATE.tipText("part_sharing.shared") {
		it.source("Multiblock sharing: §aAllowed").translation(MinecraftLocale.ZH_CN, "多方块结构共享：§a允许")
	}

	private val SHARED: TipSpec = TipSpec.builder()
		.line(TipSlot.FEATURES, TipRole.STAT, SHARING.component()).build()

	@JvmField
	val EXCLUSIVE: TipSpec = REGISTRATE.tips("part_sharing.exclusive") { tips, text ->
		tips.line(TipSlot.FEATURES, TipRole.STAT, text.localized("Multiblock sharing: §4Forbidden", "多方块结构共享：§4禁止"))
	}

	private val CONTROL_HATCH: TipSpec = REGISTRATE.tips("control_hatch") { tips, text ->
		tips
			.line(TipRole.UNSUPPORTED, text.localized("Cannot be shared by multiple multiblocks", "不可由多个多方块结构共享"))
			.line(
				TipRole.DETAIL,
				text.localized("A control hatch can only belong to one machine at a time.", "一个控制仓只能同时连接一台机器。"),
			)
	}

	private val THREAD_CAPACITY: TipSpec.Template = REGISTRATE.tipText("hyperthread_hatch.capacity") {
		it.source("Provides up to %s independent processing threads.").translation(MinecraftLocale.ZH_CN, "可为机器提供 %s 条独立加工线程。")
	}

	private val THREAD_PARALLEL: TipSpec = REGISTRATE.tips("hyperthread_hatch") { tips, text ->
		tips
			.line(
				TipRole.DETAIL,
				text.localized("Each thread has the full parallel limit and shares power and supplies.", "每条线程都可使用完整并行上限，共用功率与库存。"),
			)
			.include(CONTROL_HATCH)
	}

	private val ITEM_SLOTS: TipSpec.Template = REGISTRATE.tipText("part.item_slots") {
		it.source("§6Item Slots: §7%s").translation(MinecraftLocale.ZH_CN, "§6物品槽位数量：§7%s")
	}

	private val FLUID_CAPACITY: TipSpec.Template = REGISTRATE.tipText("part.fluid_capacity") {
		it.source("§9Fluid Capacity: §7%s mB").translation(MinecraftLocale.ZH_CN, "§9流体容量：§7%s mB")
	}

	private val MULTIPLE_TANKS: TipSpec.Template = REGISTRATE.tipText("part.multiple_tanks") {
		it.source("§9Fluid Capacity: §7%s tanks, %s mB each").translation(MinecraftLocale.ZH_CN, "§9流体容量：§7共%s个流体槽，每个%s mB")
	}

	private val RECOVERY_CHANCE: TipSpec.Template = REGISTRATE.tipText("muffler_hatch.recovery") {
		it.source("§bRecovery Chance: §7%s").translation(MinecraftLocale.ZH_CN, "§b回收概率：§7%s")
	}

	private val ITEM_INPUT: TipSpec = REGISTRATE.tips("item_bus.input") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Item Input for Multiblocks", "为多方块结构输入物品"))
	}

	@JvmField
	val ITEM_OUTPUT: TipSpec = REGISTRATE.tips("item_bus.output") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Item Output for Multiblocks", "为多方块结构输出物品"))
	}

	@JvmField
	val FLUID_INPUT: TipSpec = REGISTRATE.tips("fluid_hatch.input") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Fluid Input for Multiblocks", "为多方块结构输入流体"))
	}

	@JvmField
	val FLUID_OUTPUT: TipSpec = REGISTRATE.tips("fluid_hatch.output") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Fluid Output for Multiblocks", "为多方块结构输出流体"))
	}

	private val DUAL_INPUT: TipSpec = REGISTRATE.tips("dual_hatch.input") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Item and Fluid Input for Multiblocks", "为多方块结构输入物品和流体"))
	}

	private val DUAL_OUTPUT: TipSpec = REGISTRATE.tips("dual_hatch.output") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Item and Fluid Output for Multiblocks", "为多方块结构输出物品和流体"))
	}

	private val STEAM_ONLY: TipSpec = REGISTRATE.tips("steam_part.requirement") { tips, text ->
		tips.line(TipRole.UNSUPPORTED, text.localized("Cannot be used in non-steam multiblocks", "无法用于非蒸汽驱动的多方块结构"))
	}

	@JvmField
	val STEAM_HATCH: TipSpec = REGISTRATE.tips("steam_input_hatch") { tips, text ->
		tips
			.include(fluidStorage(1, SteamHatchPartMachine.INITIAL_TANK_CAPACITY.toLong()))
			.line(TipRole.FEATURE, text.localized("§eAccepted fluid: §fSteam", "§e接受流体：§f蒸汽"))
			.line(
				TipSlot.FEATURES,
				TipRole.STAT,
				text.localized(
					"Conversion rate: %s mB/EU",
					"转换比例：%s mB/EU",
					Component
						.literal(FormattingUtil.formatNumber2Places(SteamParallelMultiblockMachine.CONVERSION_RATE))
						.withStyle(ChatFormatting.RED),
				),
			)
			.include(STEAM_ONLY).include(SHARED)
	}

	private val ITEM_PASSTHROUGH: TipSpec = REGISTRATE.tips("item_passthrough_hatch") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Transfers items from one side to the other", "将物品从一侧传输到另一侧"))
	}

	private val FLUID_PASSTHROUGH: TipSpec = REGISTRATE.tips("fluid_passthrough_hatch") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Transfers fluids from one side to the other", "将流体从一侧输送到另一侧"))
	}

	@JvmField
	val RESERVOIR: TipSpec = REGISTRATE.tips("reservoir_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Automatically refills its water tank", "自动补满内部水槽"))
			.include(fluidStorage(1, ReservoirHatchPartMachine.FLUID_AMOUNT.toLong()))
			.include(SHARED)
	}

	@JvmField
	val COKE_OVEN_HATCH: TipSpec = REGISTRATE.tips("coke_oven_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Allows automation access for the Coke Oven", "使焦炉能够自动化"))
			.include(EXCLUSIVE)
	}

	@JvmField
	val PUMP_HATCH: TipSpec = REGISTRATE.tips("pump_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Primitive Fluid Output for the Water Pump", "为原始水泵输出流体"))
			.include(SHARED)
	}

	@JvmField
	val TANK_VALVE: TipSpec = REGISTRATE.tips("tank_valve") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("Fills and drains multiblock tanks", "用于吞吐多方块储罐中的流体"))
			.line(TipRole.FEATURE, text.localized("Automatically outputs when facing down", "正面向下时自动输出"))
			.include(EXCLUSIVE)
	}

	private val MUFFLER: TipSpec = REGISTRATE.tips("muffler_hatch") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("Recovers waste from machines", "从机器中回收废料"))
			.line(
				TipSlot.REQUIREMENTS,
				TipRole.WARNING,
				text.localized("DO NOT OBSTRUCT THE OUTPUT!", "切 勿 阻 隔 输 出 口！"),
			)
	}

	@JvmField
	val ROTOR_HOLDER: TipSpec = REGISTRATE.tips("rotor_holder") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("Rotor Holder for Multiblocks", "为多方块结构固定转子，"))
			.line(TipRole.FEATURE, text.localized("Holds Rotor in place so it will not fly away", "使其不能飞走"))
			.line(
				TipSlot.FEATURES,
				TipRole.REQUIREMENT,
				text.localized("Keep the 3×3 area in front clear", "正面 3×3 区域必须保持通畅"),
			)
			.include(EXCLUSIVE)
	}

	@JvmStatic
	fun itemBus(tier: Int, io: IO): TipSpec = TipSpec.builder().include(if (io == IO.OUT) ITEM_OUTPUT else ITEM_INPUT)
		.include(itemStorage(ItemBusPartMachine.itemSlots(tier)))
		.include(SHARED).build()

	@JvmStatic
	fun steamBus(io: IO): TipSpec = TipSpec.builder().include(if (io == IO.OUT) ITEM_OUTPUT else ITEM_INPUT)
		.include(STEAM_ONLY).include(itemStorage(ItemBusPartMachine.itemSlots(SteamItemBusPartMachine.TIER)))
		.include(SHARED).build()

	@JvmStatic
	fun fluidHatch(description: TipSpec, tier: Int, initialCapacity: Int, tanks: Int): TipSpec = TipSpec.builder().include(description)
		.include(fluidStorage(tanks, FluidHatchPartMachine.getTankCapacity(initialCapacity, tier).toLong()))
		.include(SHARED).build()

	@JvmStatic
	fun itemPassthrough(tier: Int): TipSpec = TipSpec.builder().include(ITEM_PASSTHROUGH)
		.include(itemStorage(ItemBusPartMachine.itemSlots(tier)))
		.include(SHARED).build()

	@JvmStatic
	fun fluidPassthrough(tier: Int): TipSpec = fluidHatch(FLUID_PASSTHROUGH, tier, FluidHatchPartMachine.INITIAL_TANK_CAPACITY_1X, 1)

	@JvmStatic
	fun dualHatch(tier: Int, io: IO): TipSpec {
		val itemSlots = DualHatchPartMachine.itemSlots(tier)
		val tanks = DualHatchPartMachine.tankSlotsForInventory(itemSlots)
		return TipSpec.builder().include(if (io == IO.OUT) DUAL_OUTPUT else DUAL_INPUT)
			.include(itemStorage(itemSlots))
			.include(
				fluidStorage(
					tanks,
					DualHatchPartMachine.getTankCapacity(DualHatchPartMachine.INITIAL_TANK_CAPACITY, tier).toLong(),
				),
			)
			.include(SHARED).build()
	}

	@JvmStatic
	fun hyperthreadHatch(tier: Int): TipSpec = TipSpec.builder()
		.line(
			TipSlot.STATS,
			TipRole.BONUS,
			THREAD_CAPACITY.component(HyperthreadHatchPartMachine.threadCapacity(tier)),
		)
		.include(THREAD_PARALLEL).build()

	@JvmStatic
	fun parallelHatch(capacity: Long): TipSpec = TipSpec.builder()
		.line(TipRole.STAT, MachineTooltip.maxParallel(TipSpec.count(capacity)))
		.include(CONTROL_HATCH).build()

	@JvmStatic
	fun muffler(tier: Int): TipSpec = TipSpec.builder().include(MUFFLER)
		.line(
			TipSlot.FEATURES,
			TipRole.STAT,
			RECOVERY_CHANCE.component(MufflerPartMachine.recoveryPercent(tier).toString() + "%"),
		)
		.include(SHARED).build()

	private fun itemStorage(slots: Int): TipSpec = TipSpec.builder().line(TipSlot.FEATURES, TipRole.STAT, ITEM_SLOTS.component(slots)).build()

	private fun fluidStorage(tanks: Int, capacityPerTank: Long): TipSpec {
		val capacity = NumberUtils.formatGrouped(capacityPerTank)
		return TipSpec.builder()
			.line(
				TipSlot.FEATURES,
				TipRole.STAT,
				if (tanks == 1) FLUID_CAPACITY.component(capacity) else MULTIPLE_TANKS.component(tanks, capacity),
			)
			.build()
	}

	// Energy hatches

	private val INPUT: TipSpec = REGISTRATE.tips("energy_hatch.input") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Energy Input for Multiblocks", "为多方块结构输入能量"))
	}

	private val OUTPUT: TipSpec = REGISTRATE.tips("energy_hatch.output") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Energy Output for Multiblocks", "为多方块结构输出能量"))
	}

	private val SUBSTATION_INPUT: TipSpec = REGISTRATE.tips("substation_hatch.input") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Energy Input for the Power Substation", "为蓄能变电站输入能量"))
	}

	private val SUBSTATION_OUTPUT: TipSpec = REGISTRATE.tips("substation_hatch.output") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Energy Output for the Power Substation", "为蓄能变电站输出能量"))
	}

	private val LASER_INPUT: TipSpec = REGISTRATE.tips("laser_hatch.input") { tips, text ->
		tips.line(TipSlot.SUMMARY, TipRole.FEATURE, text.localized("Receives power over a distance", "从远处接收能量"))
	}

	private val LASER_OUTPUT: TipSpec = REGISTRATE.tips("laser_hatch.output") { tips, text ->
		tips.line(TipSlot.SUMMARY, TipRole.FEATURE, text.localized("Transmits power over a distance", "向远处传输能量"))
	}

	private val LASER_CABLES: TipSpec = REGISTRATE.tips("laser_hatch.cables") { tips, text ->
		tips
			.line(
				TipSlot.SUMMARY,
				TipRole.REQUIREMENT,
				text.localized("§cLaser cables must run in a straight line", "§c激光线缆必须呈直线铺设"),
			)
	}

	private val DIODE: TipSpec = REGISTRATE.tips("diode") { tips, text ->
		tips
			.line(
				TipSlot.SUMMARY,
				TipRole.FEATURE,
				text.localized("Routes energy in one direction and limits amperage", "限制电流并允许能量单向流通"),
			)
			.line(TipRole.RIGHT_CLICK, text.localized("Use a Soft Mallet to change the amperage limit", "用软锤右击以切换电流上限"))
	}

	private val VOLTAGE_IN: TipSpec.Template = REGISTRATE.tipText("energy_hatch.voltage_in") {
		it.source("§aInput Voltage: %s EU/t (%s)").translation(MinecraftLocale.ZH_CN, "§a输入电压：%s EU/t（%s）")
	}

	private val VOLTAGE_OUT: TipSpec.Template = REGISTRATE.tipText("energy_hatch.voltage_out") {
		it.source("§aOutput Voltage: %s EU/t (%s)").translation(MinecraftLocale.ZH_CN, "§a输出电压：%s EU/t（%s）")
	}

	private val VOLTAGE_BOTH: TipSpec.Template = REGISTRATE.tipText("diode.voltage") {
		it.source("§aInput / Output Voltage: %s EU/t (%s)").translation(MinecraftLocale.ZH_CN, "§a输入/输出电压：%s EU/t（%s）")
	}

	private val DIODE_AMPS: TipSpec.Template = REGISTRATE.tipText("diode.amperage") {
		it.source("§eAmperage Limit: %s–%s A").translation(MinecraftLocale.ZH_CN, "§e电流上限：%s–%s A")
	}

	private val AMPERAGE_IN: TipSpec.Template = REGISTRATE.tipText("energy_hatch.amperage_in") {
		it.source("§eInput Amperage: %s A").translation(MinecraftLocale.ZH_CN, "§e输入电流：%s A")
	}

	private val AMPERAGE_OUT: TipSpec.Template = REGISTRATE.tipText("energy_hatch.amperage_out") {
		it.source("§eOutput Amperage: %s A").translation(MinecraftLocale.ZH_CN, "§e输出电流：%s A")
	}

	private val CAPACITY: TipSpec.Template = REGISTRATE.tipText("energy_hatch.capacity") {
		it.source("§cEnergy Capacity: %s EU").translation(MinecraftLocale.ZH_CN, "§c能量缓存：%s EU")
	}

	private val STORED_ENERGY: TipSpec.Template = REGISTRATE.tipText("energy_hatch.stored") {
		it.source("§cStored Energy: %s / %s EU").translation(MinecraftLocale.ZH_CN, "§c储能：%s / %s EU")
	}

	@JvmStatic
	fun energyHatch(tier: Int, io: IO, amperage: Int): TipSpec = stats(tier, io, amperage, EnergyHatchPartMachine.getHatchEnergyCapacity(tier, io, amperage))
		.include(if (io == IO.OUT) OUTPUT else INPUT).include(SHARED).build()

	@JvmStatic
	fun substationHatch(tier: Int, io: IO, amperage: Int): TipSpec = stats(tier, io, amperage, EnergyHatchPartMachine.getHatchEnergyCapacity(tier, io, amperage))
		.include(if (io == IO.OUT) SUBSTATION_OUTPUT else SUBSTATION_INPUT).include(SHARED).build()

	@JvmStatic
	fun laserHatch(tier: Int, io: IO, amperage: Int): TipSpec = stats(
		tier,
		io,
		amperage,
		LaserHatchPartMachine.getHatchEnergyCapacity(tier, amperage),
		ChatFormatting.WHITE,
	)
		.include(if (io == IO.OUT) LASER_OUTPUT else LASER_INPUT)
		.include(LASER_CABLES).include(EXCLUSIVE).build()

	@JvmStatic
	fun diode(tier: Int): TipSpec = TipSpec.builder().include(DIODE)
		.line(
			TipRole.STAT,
			VOLTAGE_BOTH.component(NumberUtils.formatGrouped(GTValues.V[tier]), GTValues.VNF[tier]),
		)
		.line(
			TipRole.STAT,
			DIODE_AMPS.component(
				DiodePartMachine.AmpMode.MODE_1A.getAmpValue(),
				DiodePartMachine.MAX_AMPS,
			),
		)
		.include(SHARED).build()

	private fun stats(tier: Int, io: IO, amperage: Int, capacity: Long, valueColor: ChatFormatting = ChatFormatting.GRAY): TipSpec.Builder {
		val voltage = if (io == IO.OUT) VOLTAGE_OUT else VOLTAGE_IN
		val amps = if (io == IO.OUT) AMPERAGE_OUT else AMPERAGE_IN
		val capacityLine = TipLine(
			CAPACITY.component(NumberUtils.formatGrouped(capacity))
				.withStyle(ChatFormatting.WHITE),
			TipRole.STAT,
		)
		return TipSpec.builder()
			.line(
				TipRole.STAT,
				voltage.component(NumberUtils.formatGrouped(GTValues.V[tier]), GTValues.VNF[tier])
					.withStyle(valueColor),
			)
			.line(TipRole.STAT, amps.component(NumberUtils.formatGrouped(amperage.toLong())).withStyle(valueColor))
			.dynamic { context, lines ->
				val machine = context.machine
				val container = machine?.getTrait(NotifiableEnergyContainer.TYPE)
					?: machine?.getTrait(NotifiableLaserContainer.TYPE)
				if (container == null) {
					lines.add(capacityLine)
				} else {
					val stored = container.energyStored
					val maximum = container.energyCapacity
					val text = STORED_ENERGY.component(
						NumberUtils.formatGrouped(stored),
						NumberUtils.formatGrouped(maximum),
					).withStyle(ChatFormatting.WHITE)
					lines.add(TipLine(text, TipRole.STAT, TipMeter.of(stored, maximum, TipMeter.ENERGY_START, TipMeter.ENERGY_END)))
				}
			}
	}

	// Maintenance

	private val DISABLED: TipSpec = REGISTRATE.tips("maintenance_hatch.disabled") { tips, text ->
		tips
			.line(
				TipRole.UNSUPPORTED,
				text.localized("Maintenance is disabled by the server configuration", "服务端配置已关闭维护机制"),
			)
	}

	@JvmField
	val MANUAL: TipSpec = maintenance(
		REGISTRATE.tips("maintenance_hatch") { tips, text ->
			tips.line(TipRole.SUMMARY, text.localized("Repairs multiblock faults with tools or duct tape", "使用工具或胶带修复多方块结构的维护故障"))
		},
	)

	@JvmField
	val AUTOMATIC: TipSpec = maintenance(
		REGISTRATE.tips("auto_maintenance_hatch") { tips, text ->
			tips.line(TipRole.SUMMARY, text.localized("Automatically handles multiblock maintenance", "自动维护多方块结构"))
		},
	)
	private val CLEANING: TipSpec = REGISTRATE.tips("cleaning_maintenance_hatch") { tips, text ->
		tips
			.line(TipRole.SUPPORTED, text.localized("Provides air purification", "附带清洁功能"))
			.line(TipSlot.FEATURES, TipRole.STAT, text.localized("Cleanroom type:", "清洁方式："))
	}

	@JvmStatic
	fun maintenance(active: TipSpec): TipSpec = TipSpec.builder()
		.include(EXCLUSIVE)
		.deferred { if (GTPMConfigHolder.INSTANCE.machines.enableMaintenance) active else DISABLED }
		.build()

	@JvmStatic
	fun cleaning(cleanroom: CleanroomType): TipSpec = TipSpec.builder().include(AUTOMATIC).include(CLEANING)
		.line(
			TipSlot.FEATURES,
			TipRole.STAT,
			Component.literal("  ")
				.append(Component.translatable(cleanroom.translationKey).withStyle(ChatFormatting.GREEN)),
		)
		.build()

	// Storage

	@field:Trans(
		source = "§7Compact place to store all your fluids",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7小小身体，大大肚量")],
	)
	private const val QUANTUM_TANK_TOOLTIP_KEY = "gtpm.machine.quantum_tank.tooltip"

	@JvmStatic
	fun tank(capacity: Long): TipSpec {
		return TipSpec.builder()
			.line(TipSlot.SUMMARY, TipRole.LORE, Component.translatable(QUANTUM_TANK_TOOLTIP_KEY))
			.line(
				TipRole.STAT,
				Component.translatable(
					"$UNIVERSAL_TOOLTIP_PREFIX.fluid_storage_capacity",
					NumberUtils.formatGrouped(capacity),
				),
			)
			.dynamic { context, lines ->
				val fluid: FluidStack
				var amount: Long
				val machine = context.machine
				if (machine is QuantumTankMachine) {
					fluid = machine.stored
					amount = machine.storedAmount
				} else if (machine is DrumMachine) {
					fluid = machine.stored
					amount = fluid.amount.toLong()
				} else {
					val content = context.stack.get(GTDataComponents.LARGE_FLUID_CONTENT)
					if (content == null) {
						fluid = context.stack
							.getOrDefault(
								GTDataComponents.FLUID_CONTENT,
								SimpleFluidContent.EMPTY,
							)
							.copy()
						amount = fluid.amount.toLong()
					} else {
						fluid = content.stored
						amount = content.amount
					}
				}
				if (fluid.isEmpty) return@dynamic
				if (amount == 0L) amount = fluid.amount.toLong()
				val text: Component = Component.translatable(
					"$UNIVERSAL_TOOLTIP_PREFIX.fluid_stored",
					fluid.hoverName,
					NumberUtils.formatGrouped(amount),
				)
				lines.add(
					TipLine(
						text,
						TipRole.STAT,
						TipMeter.of(amount, capacity, TipMeter.FLUID_START, TipMeter.FLUID_END),
					),
				)
			}
			.build()
	}

	@field:Trans(
		source = "§7Better than Storage Drawers",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7比储物抽屉好")],
	)
	private const val QUANTUM_CHEST_TOOLTIP_KEY = "gtpm.machine.quantum_chest.tooltip"

	@field:Trans(
		source = "§6Item Capacity: §f%s items",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§6物品容量：§f%s物品")],
	)
	private const val TOTAL_ITEM_STORAGE_KEY = "$UNIVERSAL_TOOLTIP_PREFIX.item_storage_total"

	@JvmStatic
	fun chest(capacity: Long): TipSpec = TipSpec.builder()
		.line(TipSlot.SUMMARY, TipRole.LORE, Component.translatable(QUANTUM_CHEST_TOOLTIP_KEY))
		.dynamic { context, lines ->
			val item: ItemStack
			val amount: Long
			val machine = context.machine
			if (machine is QuantumChestMachine) {
				item = machine.stored
				amount = machine.storedAmount
			} else {
				val storage = context.stack.get(GTDataComponents.LARGE_ITEM_CONTENT)
				item = if (storage == null) ItemStack.EMPTY else storage.stored
				amount = if (storage == null) 0 else storage.amount
			}
			val capacityText: Component = Component.translatable(
				TOTAL_ITEM_STORAGE_KEY,
				NumberUtils.formatGrouped(capacity),
			)
			var meterText = capacityText
			if (!item.isEmpty) {
				lines.add(TipLine(capacityText, TipRole.STAT))
				meterText = Component.translatable(
					"$UNIVERSAL_TOOLTIP_PREFIX.item_stored",
					item.hoverName,
					NumberUtils.formatGrouped(amount),
				)
			}
			lines.add(
				TipLine(
					meterText,
					TipRole.STAT,
					TipMeter.of(amount, capacity, TipMeter.FLUID_START, TipMeter.FLUID_END),
				),
			)
		}
		.build()

	// Multiblocks

	@JvmField
	val ELECTRIC_BLAST_FURNACE: TipSpec = REGISTRATE.tips("electric_blast_furnace") { tips, text ->
		tips.line(TipRole.SUMMARY, text.localized("Where's the electric smoker?", "电力高炉有了，那电力烟熏炉呢？"))
	}

	@JvmField
	val DISTILLATION_TOWER_REQUIREMENT: TipSpec = REGISTRATE.tips("distillation_tower") { tips, text ->
		tips.line(TipRole.STAT, text.localized("§eRequirement: §fEach fluid product of a distillation recipe needs its own layer.", "§e运行要求：§f蒸馏配方的每种流体产物都需要一层蒸馏塔节。"))
	}

	@JvmField
	val RESEARCH_STATION: TipSpec = REGISTRATE.tips("research_station") { tips, text ->
		tips
			.line(TipSlot.SUMMARY, TipRole.LORE, text.localized("More than just a Multiblock Scanner", "不仅仅是一个多方块扫描仪"))
			.line(
				TipRole.FEATURE,
				text.localized("Used to scan onto §fData Orbs§7 and §fData Modules§7.", "用于扫描§f数据球§7和§f数据模块§7。"),
			)
			.line(TipRole.REQUIREMENT, text.localized("Requires §fComputation§7 to work.", "需要§f算力§7来进行工作。"))
			.line(
				TipRole.BONUS,
				text.localized("Providing more Computation allows the recipe to run faster.", "提供更多的算力可以使研究进展的更快。"),
			)
	}

	@JvmField
	val HIGH_PERFORMANCE_COMPUTATION_ARRAY: TipSpec = REGISTRATE.tips("hpca") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("Just your average Supercomputer", "只是普通的超级计算机"))
			.line(TipRole.FEATURE, text.localized("Used to generate §fComputation§7 (and heat).", "用于生产§f算力§7（同时会产生热量）。"))
			.line(
				TipRole.REQUIREMENT,
				text.localized("Requires HPCA components to generate §fCWU/t§7 (Compute Work Units).", "需要HPCA组件来生产§fCWU/t§7（计算工作单元）。"),
			)
			.line(
				TipSlot.REQUIREMENTS,
				TipRole.WARNING,
				text.localized("Overheating can damage computation components.", "过热可能损坏计算组件。"),
			)
	}

	@field:Trans(
		key = "gtpm.machine.fluid_drilling_rig.description",
		source = "§7Drills fluids from veins under bedrock.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7钻取基岩之下的漫漫流体。")],
	)
	@JvmField
	val FLUID_DRILLING_RIG: TipSpec = TipSpec.builder()
		.line(TipRole.FEATURE, Component.translatable("gtpm.machine.fluid_drilling_rig.description"))
		.build()

	@field:Trans(
		key = "gtpm.machine.bedrock_ore_miner.description",
		source = "§7Drills ores from veins under bedrock.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7钻掘基岩之下的叠叠矿石。")],
	)
	@JvmField
	val BEDROCK_ORE_MINER: TipSpec = TipSpec.builder()
		.line(TipRole.FEATURE, Component.translatable("gtpm.machine.bedrock_ore_miner.description"))
		.build()

	@field:Trans(
		source = "The Fusion Reactor MK 1 is a large multiblock structure used for fusing elements into heavier ones. It can only use LuV, ZPM, and UV Energy Hatches. For every Hatch it has, its buffer increases by 10M EU, and has a maximum of 160M.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "核聚变反应堆MK-I是台大型多方块结构，用于融合元素形成更重的元素。它仅可使用LuV，ZPM或UV等级的能源仓。每个能源仓可增加10MEU的能量缓存，最大能量缓存为160MEU。",
			),
		],
	)
	private const val LUV_FUSION_REACTOR_DESCRIPTION: String = "gtpm.multiblock.luv_fusion_reactor.description"

	@field:Trans(
		source = "The Fusion Reactor MK 2 is a large multiblock structure used for fusing elements into heavier ones. It can only use ZPM and UV Energy Hatches. For every Hatch it has, its buffer increases by 20M EU, and has a maximum of 320M.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "核聚变反应堆MK-II是台大型多方块结构，用于融合元素形成更重的元素。它仅可使用ZPM或UV等级的能源仓。每个能源仓可增加20MEU的能量缓存，最大能量缓存为320MEU。",
			),
		],
	)
	private const val ZPM_FUSION_REACTOR_DESCRIPTION: String = "gtpm.multiblock.zpm_fusion_reactor.description"

	@field:Trans(
		source = "The Fusion Reactor MK 3 is a large multiblock structure used for fusing elements into heavier ones. It can only use UV Energy Hatches. For every Hatch it has, its buffer increases by 40M EU, and has a maximum of 640M.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "核聚变反应堆MK-III是台大型多方块结构，用于融合元素形成更重的元素。它仅可使用UV等级的能源仓。每个能源仓可增加40MEU的能量缓存，最大能量缓存为640MEU。",
			),
		],
	)
	private const val UV_FUSION_REACTOR_DESCRIPTION: String = "gtpm.multiblock.uv_fusion_reactor.description"

	@JvmStatic
	fun fusionReactor(tier: Int): TipSpec {
		val description = when (tier) {
			GTValues.LuV -> LUV_FUSION_REACTOR_DESCRIPTION
			GTValues.ZPM -> ZPM_FUSION_REACTOR_DESCRIPTION
			GTValues.UV -> UV_FUSION_REACTOR_DESCRIPTION
			else -> error("Unsupported fusion reactor tier: $tier")
		}
		return TipSpec.builder().line(TipRole.FEATURE, Component.translatable(description)).build()
	}

	@field:Trans(
		source = "Digging Ore instead of You",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "替你挖矿")],
	)
	private const val LARGE_MINER_EV: String = "gtpm.machine.large_miner.ev.tooltip"

	@field:Trans(
		source = "Biome Excavator",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "挖掉整个生物群系")],
	)
	private const val LARGE_MINER_IV: String = "gtpm.machine.large_miner.iv.tooltip"

	@field:Trans(
		source = "Terrestrial Harvester",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "掀翻整片大陆")],
	)
	private const val LARGE_MINER_LUV: String = "gtpm.machine.large_miner.luv.tooltip"

	@field:Trans(
		source = "A multiblock mining machine that covers a large area and produces huge quantity of ore.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "一种占地面积大、产矿量大的多方块采矿机。")],
	)
	private const val LARGE_MINER_DESCRIPTION = "gtpm.machine.miner.multi.description"

	@field:Trans(
		source = "Has Silk Touch and Chunk Aligned Modes.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "具有精准采集和区块对齐模式。")],
	)
	private const val LARGE_MINER_MODES = "gtpm.machine.miner.multi.modes"

	@field:Trans(
		source = "Produces §f3x§7 more crushed ore than a §fMacerator§7.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "它能产出§f三倍§7于§f研磨机§7的粉碎矿石。")],
	)
	private const val LARGE_MINER_PRODUCTION = "gtpm.machine.miner.multi.production"

	@JvmStatic
	fun largeMiner(tier: Int): TipSpec {
		val lore = when (tier) {
			GTValues.EV -> LARGE_MINER_EV
			GTValues.IV -> LARGE_MINER_IV
			GTValues.LuV -> LARGE_MINER_LUV
			else -> error("Unsupported large miner tier: $tier")
		}
		return TipSpec.builder()
			.line(TipSlot.FEATURES, TipRole.LORE, Component.translatable(lore))
			.line(TipRole.FEATURE, Component.translatable(LARGE_MINER_DESCRIPTION))
			.line(TipRole.FEATURE, Component.translatable(LARGE_MINER_MODES))
			.line(TipSlot.FEATURES, TipRole.BONUS, Component.translatable(LARGE_MINER_PRODUCTION))
			.build()
	}

	// HPCA components

	private val UPKEEP: TipSpec.Template = REGISTRATE.tipText("hpca_component.upkeep") {
		it.source("§eUpkeep Energy: §7%s EU/t").translation(MinecraftLocale.ZH_CN, "§e维持耗能：§7%s EU/t")
	}

	private val MAX_ENERGY: TipSpec.Template = REGISTRATE.tipText("hpca_component.max_energy") {
		it.source("§6Max Energy Use: §7%s EU/t").translation(MinecraftLocale.ZH_CN, "§6最大耗能：§7%s EU/t")
	}

	private val COMPUTATION: TipSpec.Template = REGISTRATE.tipText("hpca_component.computation") {
		it.source("§9Computation: §7%s CWU/t").translation(MinecraftLocale.ZH_CN, "§9算力：§7%s CWU/t")
	}

	private val COOLING_REQUIRED: TipSpec.Template = REGISTRATE.tipText("hpca_component.cooling_required") {
		it.source("§cRequires up to §7%s cooling").translation(MinecraftLocale.ZH_CN, "§c最多需要 §7%s 冷却")
	}

	private val COOLING_PROVIDED: TipSpec.Template = REGISTRATE.tipText("hpca_component.cooling_provided") {
		it.source("§aCooling Provided: §7%s").translation(MinecraftLocale.ZH_CN, "§a提供冷却：§7%s")
	}

	private val COOLANT: TipSpec.Template = REGISTRATE.tipText("hpca_component.coolant") {
		it.source("§cRequires up to §7%s mB/t§7 of %s").translation(MinecraftLocale.ZH_CN, "§c最多需要 §7%s mB/t§7 的%s")
	}

	private val ACTIVE_COOLING: TipSpec = REGISTRATE.tips("hpca_component.active_cooling") { tips, text ->
		tips.line(TipRole.STAT, text.localized("§bCooling type: §fActive", "§b冷却类型：§f主动"))
	}

	private val PASSIVE_COOLING: TipSpec = REGISTRATE.tips("hpca_component.passive_cooling") { tips, text ->
		tips.line(TipRole.STAT, text.localized("§bCooling type: §fPassive", "§b冷却类型：§f被动"))
	}

	private val BRIDGE: TipSpec = REGISTRATE.tips("hpca_component.bridge") { tips, text ->
		tips
			.line(
				TipSlot.SUMMARY,
				TipRole.SUPPORTED,
				text.localized("Allows the §fHPCA§7 to connect to §fNetwork Switches", "允许§fHPCA§7与§f网络交换机§7连接"),
			)
	}

	private val OVERHEAT: TipSpec = REGISTRATE.tips("hpca_component.overheat") { tips, text ->
		val warning = text.localizedTemplate("HPCA overheating can damage this component", "HPCA 过热可能损坏此组件")
		tips.dynamicLine(TipSlot.REQUIREMENTS, TipRole.WARNING) {
			warning.component().withStyle(TooltipHelper.BLINKING_ORANGE.getCurrent())
		}
	}

	@JvmStatic
	fun hpcaComponent(specification: HPCAComponentTrait): TipSpec {
		val tips = TipSpec.builder().include(EXCLUSIVE)
		if (specification.upkeepEUt() > 0 && specification.upkeepEUt() != specification.maxEUt()) {
			tips.line(TipRole.STAT, UPKEEP.component(NumberUtils.formatGrouped(specification.upkeepEUt().toLong())))
		}
		if (specification.maxEUt() > 0) {
			tips.line(TipRole.STAT, MAX_ENERGY.component(NumberUtils.formatGrouped(specification.maxEUt().toLong())))
		}
		if (specification is HPCAComputationProviderTrait) {
			tips.line(TipRole.STAT, COMPUTATION.component(specification.getCWUPerTick()))
				.line(TipRole.STAT, COOLING_REQUIRED.component(specification.getCoolingPerTick()))
		} else if (specification is HPCACoolantProviderTrait) {
			tips.include(if (specification.isActiveCooler()) ACTIVE_COOLING else PASSIVE_COOLING)
			if (specification.isActiveCooler()) {
				tips.line(
					TipRole.STAT,
					COOLANT.component(specification.getMaxCoolantPerTick(), GTMaterials.PCBCoolant.getLocalizedName()),
				)
			}
			tips.line(TipRole.STAT, COOLING_PROVIDED.component(specification.getCoolingAmount()))
		}
		if (specification.allowBridging()) tips.include(BRIDGE)
		if (specification.canBeDamaged()) tips.include(OVERHEAT)
		return tips.build()
	}

	// Research parts

	@JvmField
	val COMPUTATION_INPUT: TipSpec = REGISTRATE.tips("computation_receiver_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Receives computation for multiblocks", "为多方块结构接收算力"))
			.include(EXCLUSIVE)
	}

	@JvmField
	val COMPUTATION_OUTPUT: TipSpec = REGISTRATE.tips("computation_transmitter_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Transmits computation from multiblocks", "从多方块结构传输算力"))
			.include(EXCLUSIVE)
	}

	@JvmField
	val DATA_INPUT: TipSpec = REGISTRATE.tips("data_receiver_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Receives research data for multiblocks", "为多方块结构接收研究数据"))
			.include(EXCLUSIVE)
	}

	@JvmField
	val DATA_OUTPUT: TipSpec = REGISTRATE.tips("data_transmitter_hatch") { tips, text ->
		tips
			.line(TipRole.SUMMARY, text.localized("Transmits research data from multiblocks", "从多方块结构传输研究数据"))
			.include(EXCLUSIVE)
	}

	@JvmField
	val OBJECT_HOLDER: TipSpec = REGISTRATE.tips("object_holder") { tips, text ->
		tips
			.line(
				TipRole.SUMMARY,
				text.localized("Holds the research object and data item for the Research Station", "为研究站存放研究对象和数据物品"),
			)
			.line(TipRole.FEATURE, text.localized("Both slots lock during research", "研究期间两个槽位都会锁定"))
	}

	private val DATA_ACCESS: TipSpec = REGISTRATE.tips("data_access_hatch") { tips, text ->
		tips.line(TipRole.FEATURE, text.localized("Provides research data to multiblocks", "向多方块结构提供研究数据"))
	}

	private val SLOTS: TipSpec.Template = REGISTRATE.tipText("data_access_hatch.slots") {
		it.source("Data Item Slots: %s").translation(MinecraftLocale.ZH_CN, "数据物品槽位：%s")
	}

	@JvmField
	val CREATIVE_DATA_ACCESS: TipSpec = REGISTRATE.tips("creative_data_access_hatch") { tips, text ->
		tips
			.line(TipRole.FEATURE, text.localized("Provides access to all research data", "允许访问所有研究数据"))
			.include(CREATIVE_MODE)
			.include(SHARED)
	}

	@JvmStatic
	fun dataAccessHatch(tier: Int): TipSpec = TipSpec.builder().include(DATA_ACCESS)
		.line(TipRole.FEATURE, SLOTS.component(DataAccessHatchMachine.dataSlots(tier)))
		.include(EXCLUSIVE).build()

	// ME parts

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

	// Machine descriptions

	@field:Trans(
		source = "§7An early way to get Steam Power",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7获取蒸汽能源的早期手段")],
	)
	private const val LP_STEAM_SOLID_BOILER: String = "gtpm.machine.lp_steam_solid_boiler.tooltip"

	@field:Trans(
		source = "§7Faster than the Small Steam Solid Fuel Boiler",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7比小型固体燃料锅炉更快")],
	)
	private const val HP_STEAM_SOLID_BOILER: String = "gtpm.machine.hp_steam_solid_boiler.tooltip"

	@field:Trans(
		source = "§7Steam Power by Sun",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7来自太阳的蒸汽能源")],
	)
	private const val LP_STEAM_SOLAR_BOILER: String = "gtpm.machine.lp_steam_solar_boiler.tooltip"

	@field:Trans(
		source = "§7Steam Power by Sun",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7来自太阳的蒸汽能源")],
	)
	private const val HP_STEAM_SOLAR_BOILER: String = "gtpm.machine.hp_steam_solar_boiler.tooltip"

	@field:Trans(
		source = "§7A Boiler running off Liquids",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7消耗液体的锅炉")],
	)
	private const val LP_STEAM_LIQUID_BOILER: String = "gtpm.machine.lp_steam_liquid_boiler.tooltip"

	@field:Trans(
		source = "§7Faster than Small Steam Liquid Boiler",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7比小型液体燃料锅炉更快")],
	)
	private const val HP_STEAM_LIQUID_BOILER: String = "gtpm.machine.hp_steam_liquid_boiler.tooltip"

	@field:Trans(
		source = "§7Extracting your first Rubber",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7提取你的第一块橡胶")],
	)
	private const val LP_STEAM_EXTRACTOR: String = "gtpm.machine.lp_steam_extractor.tooltip"

	@field:Trans(
		source = "§7Extracting your first Rubber",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7提取你的第一块橡胶")],
	)
	private const val HP_STEAM_EXTRACTOR: String = "gtpm.machine.hp_steam_extractor.tooltip"

	@field:Trans(
		source = "§7Macerating your Ores without Byproducts",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7粉碎你的矿石，但没有副产物")],
	)
	private const val LP_STEAM_MACERATOR: String = "gtpm.machine.lp_steam_macerator.tooltip"

	@field:Trans(
		source = "§7Macerating your Ores without Byproducts",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7粉碎你的矿石，但没有副产物")],
	)
	private const val HP_STEAM_MACERATOR: String = "gtpm.machine.hp_steam_macerator.tooltip"

	@field:Trans(
		source = "§7Compressing Items",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7压缩物品")],
	)
	private const val LP_STEAM_COMPRESSOR: String = "gtpm.machine.lp_steam_compressor.tooltip"

	@field:Trans(
		source = "§7Compressing Items",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7压缩物品")],
	)
	private const val HP_STEAM_COMPRESSOR: String = "gtpm.machine.hp_steam_compressor.tooltip"

	@field:Trans(source = "§7Forge Hammer", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7锻造锤")])
	private const val LP_STEAM_FORGE_HAMMER: String = "gtpm.machine.lp_steam_forge_hammer.tooltip"

	@field:Trans(source = "§7Forge Hammer", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7锻造锤")])
	private const val HP_STEAM_FORGE_HAMMER: String = "gtpm.machine.hp_steam_forge_hammer.tooltip"

	@field:Trans(
		source = "§7Smelting things with compressed Steam",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7利用蒸汽冶炼物品")],
	)
	private const val LP_STEAM_FURNACE: String = "gtpm.machine.lp_steam_furnace.tooltip"

	@field:Trans(
		source = "§7Smelting things with compressed Steam",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7利用蒸汽冶炼物品")],
	)
	private const val HP_STEAM_FURNACE: String = "gtpm.machine.hp_steam_furnace.tooltip"

	@field:Trans(
		source = "§7Combination Smelter",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7融合冶炼炉")],
	)
	private const val LP_STEAM_ALLOY_SMELTER: String = "gtpm.machine.lp_steam_alloy_smelter.tooltip"

	@field:Trans(
		source = "§7Combination Smelter",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7融合冶炼炉")],
	)
	private const val HP_STEAM_ALLOY_SMELTER: String = "gtpm.machine.hp_steam_alloy_smelter.tooltip"

	@field:Trans(
		source = "§7Place Water and Lava horizontally adjacent",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7在水平相邻处放置熔岩和水")],
	)
	private const val LP_STEAM_ROCK_CRUSHER: String = "gtpm.machine.lp_steam_rock_crusher.tooltip"

	@field:Trans(
		source = "§7Place Water and Lava horizontally adjacent",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7在水平相邻处放置熔岩和水")],
	)
	private const val HP_STEAM_ROCK_CRUSHER: String = "gtpm.machine.hp_steam_rock_crusher.tooltip"

	@field:Trans(
		source = "§7Mines ores below the Miner!",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7只挖掘机器下方的矿石！")],
	)
	private const val STEAM_MINER: String = "gtpm.machine.steam_miner.tooltip"

	@field:Trans(
		source = "§7Requires flammable Liquids",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7需要液体燃料")],
	)
	private const val COMBUSTION_GENERATOR: String = "gtpm.machine.combustion_generator.tooltip"

	@field:Trans(
		source = "§7Converts Steam into EU",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7将蒸汽转化为 EU")],
	)
	private const val STEAM_TURBINE: String = "gtpm.machine.steam_turbine.tooltip"

	@field:Trans(
		source = "§7Requires flammable Gases",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7需要气体燃料")],
	)
	private const val GAS_TURBINE: String = "gtpm.machine.gas_turbine.tooltip"

	@field:Trans(
		source = "Hit with a Soft Mallet to change Amperage flow.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "用软锤右击以改变电流。")],
	)
	private const val DIODE_TOOLTIP_TOOL_USAGE: String = "gtpm.machine.diode.tooltip_tool_usage"

	@field:Trans(
		source = "§f%d §7ticks per Bucket",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "每桶§f%d§7tick")],
	)
	private const val PUMP_TOOLTIP_BUCKETS: String = "gtpm.machine.pump.tooltip_buckets"

	@field:Trans(
		source = "Just for filling space",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "只是为了填充空间")],
	)
	private const val HPCA_EMPTY_COMPONENT: String = "gtpm.machine.hpca.empty_component.tooltip"

	@field:Trans(
		source = "Free cooling! Is anything free?",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "免费冷却！有免费的吗？")],
	)
	private const val HPCA_HEAT_SINK_COMPONENT: String = "gtpm.machine.hpca.heat_sink_component.tooltip"

	@field:Trans(
		source = "Less free, more effective cooling",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "不再免费，但效果更好")],
	)
	private const val HPCA_ACTIVE_COOLER_COMPONENT: String = "gtpm.machine.hpca.active_cooler_component.tooltip"

	@field:Trans(
		source = "Baby's first computation",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "宝宝的第一次计算")],
	)
	private const val HPCA_COMPUTATION_COMPONENT: String = "gtpm.machine.hpca.computation_component.tooltip"

	@field:Trans(
		source = "Computation big leagues",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "计算大联盟")],
	)
	private const val HPCA_ADVANCED_COMPUTATION_COMPONENT: String = "gtpm.machine.hpca.advanced_computation_component.tooltip"

	@field:Trans(
		source = "So that's where the \"Array\" in HPCA comes from",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "这就是高性能计算阵列中“阵列”一词的来源")],
	)
	private const val HPCA_BRIDGE_COMPONENT: String = "gtpm.machine.hpca.bridge_component.tooltip"

	@field:Trans(
		source = "Free recyclable materials",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "免费的可回收材料")],
	)
	private const val HPCA_COMPUTATION_COMPONENT_DAMAGED: String = "gtpm.machine.hpca.computation_component.damaged.tooltip"

	@field:Trans(
		source = "It only cost an arm and a leg",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "只花了一只胳膊和一条腿")],
	)
	private const val HPCA_ADVANCED_COMPUTATION_COMPONENT_DAMAGED: String =
		"gtpm.machine.hpca.advanced_computation_component.damaged.tooltip"

	@field:Trans(
		source = "Converts logs into Brittle Charcoal in a 9x4x9 area beneath it.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "将下方最大9x4x9区域内的原木烧制成脆木炭块。")],
	)
	private const val CHARCOAL_PILE_DESCRIPTION_0: String = "gtpm.multiblock.charcoal_pile.description.0"

	@field:Trans(source = "", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "")])
	private const val CHARCOAL_PILE_DESCRIPTION_1: String = "gtpm.multiblock.charcoal_pile.description.1"

	@field:Trans(
		source = "The floor of the pit must be made from bricks, and any ground-related block can be used for the walls and roof. No air can be inside the pit.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "木炭堆底部必须由砖块构成，壁面和顶面则可选用泥土、沙子等任何土地类方块。堆内必须填满，不可存在空气。",
			),
		],
	)
	private const val CHARCOAL_PILE_DESCRIPTION_2: String = "gtpm.multiblock.charcoal_pile.description.2"

	@field:Trans(source = "", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "")])
	private const val CHARCOAL_PILE_DESCRIPTION_3: String = "gtpm.multiblock.charcoal_pile.description.3"

	@field:Trans(
		source = "Larger pits take more time to process logs, but are more efficient.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "木炭堆的尺寸越大，所需的处理时间就越长，但效率更高。",
			),
		],
	)
	private const val CHARCOAL_PILE_DESCRIPTION_4: String = "gtpm.multiblock.charcoal_pile.description.4"

	@field:Trans(
		source = "This is a machine that monitors machines proxied by the Digital Interface Cover. You can easily monitor the Fluids, Items, Energy, and States of machines proxied in Energy Network.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "这台机器可以监控由数字接口覆盖板代理的机器。您可以方便地监视能源网络中代理的机器的流体、物品、能量和状态。",
			),
		],
	)
	private const val CENTRAL_MONITOR_0: String = "gtpm.multiblock.central_monitor.tooltip.0"

	@field:Trans(
		source = "You can build the central monitor screen from 3X2 to %dX%d (width X height).",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "监控器屏幕的搭建尺寸为3x2到%dx%d （宽x高）。")],
	)
	private const val CENTRAL_MONITOR_1: String = "gtpm.multiblock.central_monitor.tooltip.1"

	@field:Trans(
		source = "The default height is 3. You can adjust the screen height in the GUI before the structure is formed.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "默认高度为3，在结构形成之前，您可以在GUI中调整屏幕高度。",
			),
		],
	)
	private const val CENTRAL_MONITOR_2: String = "gtpm.multiblock.central_monitor.tooltip.2"

	@field:Trans(
		source = "Energy consumption: %d EU/s for each screen.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "能源消耗：每块屏幕%d EU/s。")],
	)
	private const val CENTRAL_MONITOR_3: String = "gtpm.multiblock.central_monitor.tooltip.3"

	@field:Trans(
		source = "The GUI can be opened with a right-click of a screwdriver.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "用螺丝刀右击即可打开GUI。")],
	)
	private const val MONITOR_SCREEN_0: String = "gtpm.multiblock.monitor_screen.tooltip.0"

	@field:Trans(
		source = "The proxy mode of Digital Interface Cover can delegate machines' capabilities and GUI. (Yes, you can connect pipes directly on the screen.)",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "数字接口覆盖板的代理模式可托管机器的功能与界面（是的，你可以在屏幕上直接连接管道）。",
			),
		],
	)
	private const val MONITOR_SCREEN_1: String = "gtpm.multiblock.monitor_screen.tooltip.1"

	@field:Trans(
		source = "The screen also supports plugins.",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "该屏幕也支持插件。")],
	)
	private const val MONITOR_SCREEN_2: String = "gtpm.multiblock.monitor_screen.tooltip.2"

	@field:Trans(
		source = "A Multiblock Macerator at the Steam Age. Requires at least 14 Bronze Casings to form. Cannot use normal Input/Output busses, nor Fluid Hatches other than the Steam Hatch.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "蒸汽时代的多方块研磨机。需要至少14块青铜机械方块成型。仅可使用输入/输出总线（蒸汽），并且只能用蒸汽仓供给蒸汽。",
			),
		],
	)
	private const val STEAM_GRINDER_DESCRIPTION: String = "gtpm.multiblock.steam_grinder.description"

	@field:Trans(
		source = "A Multi Smelter at the Steam Age. Requires at least 6 Bronze Casings to form. Cannot use normal Input/Output busses, nor Fluid Hatches other than the Steam Hatch. Steam Hatch must be on the bottom layer, no more than one.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "蒸汽时代的多方块熔炉。需要至少6块青铜机械方块成型。仅可使用输入/输出总线（蒸汽），并且只能用蒸汽仓供给蒸汽。蒸汽仓必须放置于结构底层，数量至多为一个。",
			),
		],
	)
	private const val STEAM_OVEN_DESCRIPTION: String = "gtpm.multiblock.steam_oven.description"

	@field:Trans(
		source = "The Primitive Blast Furnace (PBF) is a multiblock structure used for cooking steel in the early game. Although not very fast, it will provide you with steel for your first setups.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "土高炉是一种在游戏前期用来生产钢的多方块结构。尽管它不是很快，却能为你的发展提供钢材。",
			),
		],
	)
	private const val PRIMITIVE_BLAST_FURNACE_BRONZE_DESCRIPTION: String =
		"gtpm.multiblock.primitive_blast_furnace.bronze.description"

	@field:Trans(
		source = "The Coke Oven is a multiblock structure used for getting coke and creosote in the early game. It doesn't require fuel and has an internal tank of 32 buckets for creosote. Its inventory can be accessed via its Coke Oven Hatch.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "焦炉是一种多方块结构，用于在早期生产焦煤和杂酚油，无需燃料即可工作，内部至多可容纳 32 桶杂酚油。其存储可通过焦炉仓进行访问。",
			),
		],
	)
	private const val COKE_OVEN_DESCRIPTION: String = "gtpm.multiblock.coke_oven.description"

	@field:Trans(
		source = "The Vacuum Freezer is a multiblock structure mainly used for freezing Hot Ingots into regular Ingots. However, it can also freeze other substances, such as Water.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "真空冷冻机是一种多方块结构，主要用于将热锭冷却为成品锭。此外，它还可以冻结水等其他物质。",
			),
		],
	)
	private const val VACUUM_FREEZER_DESCRIPTION: String = "gtpm.multiblock.vacuum_freezer.description"

	@field:Trans(
		source = "The Implosion Compressor is a multiblock structure that uses explosives to turn gem dusts into their corresponding gems.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "聚爆压缩机是一种多方块结构，能够借助炸药将宝石粉转化为相应的宝石。",
			),
		],
	)
	private const val IMPLOSION_COMPRESSOR_DESCRIPTION: String = "gtpm.multiblock.implosion_compressor.description"

	@field:Trans(
		source = "The Pyrolyse Oven is a multiblock structure used for turning Logs into Charcoal and Creosote Oil, or Ash and Heavy Oil.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "热解炉是一种用于将原木处理为木炭、杂酚油、灰烬或重油的多方块结构。",
			),
		],
	)
	private const val PYROLYSE_OVEN_DESCRIPTION: String = "gtpm.multiblock.pyrolyse_oven.description"

	@field:Trans(
		source = "The Oil Cracking Unit is a multiblock structure used for turning Light and Heavy Fuel into their Cracked variants.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "裂化机是一种用于将轻燃油和重燃油裂化为相应裂化物的多方块结构。",
			),
		],
	)
	private const val CRACKER_DESCRIPTION: String = "gtpm.multiblock.cracker.description"

	@field:Trans(
		source = "The Large Combustion Engine is a multiblock structure that acts as a Combustion Generator for EV power.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "大型内燃引擎是一种产出§5EV§r能量的多方块结构，工作方式与内燃发电机类似。",
			),
		],
	)
	private const val LARGE_COMBUSTION_ENGINE_DESCRIPTION: String = "gtpm.multiblock.large_combustion_engine.description"

	@field:Trans(
		source = "The Extreme Combustion Engine is a multiblock structure that acts as a Combustion Generator for IV power.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "极限内燃引擎是一种产出§9IV§r能量的多方块结构，工作方式与内燃发电机类似。",
			),
		],
	)
	private const val EXTREME_COMBUSTION_ENGINE_DESCRIPTION: String = "gtpm.multiblock.extreme_combustion_engine.description"

	@field:Trans(
		source = "The Distillation Tower is a multiblock structure used for distilling the various types of Oil and some of their byproducts. Each layer must have exactly one output hatch, starting from the second one. The bottom layer can output items and insert fluids in any position.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "蒸馏塔是一种用于蒸馏不同石油及其副产品的多方块结构。",
			),
		],
	)
	private const val DISTILLATION_TOWER_DESCRIPTION: String = "gtpm.multiblock.distillation_tower.description"

	@field:Trans(
		source = "The Electric Blast Furnace (EBF) is a multiblock structure used for smelting alloys, cooking metals and refining ores. It is required for obtaining high-tier alloys and metals, such as aluminium, stainless steel, titanium, and naquadah alloy.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "电力高炉是一种用来熔炼合金、熔化金属或冶炼矿石的多方块结构。也可用于获取高级的合金和金属，例如铝、不锈钢、钛或硅岩合金。",
			),
		],
	)
	private const val ELECTRIC_BLAST_FURNACE_DESCRIPTION: String = "gtpm.multiblock.electric_blast_furnace.description"

	@field:Trans(
		source = "The Multi Smelter is a multiblock structure used for smelting massive amounts of items at once. Different tiers of coils provide a speed boost and energy efficiency gain. 32 is the base value of items smelted per operation, and can be multiplied by using higher level coils.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "工业熔炉是一种用于一次性烧制大量物品的多方块结构。不同级别的线圈会提供速度增幅和能量效率增幅。每次运作的基础烧制数量为32，且可以使用高等级的线圈增加烧制数量。",
			),
		],
	)
	private const val MULTI_FURNACE_DESCRIPTION: String = "gtpm.multiblock.multi_furnace.description"

	@field:Trans(
		source = "Large Boilers are multiblocks that generate steam from an energy source and water. Said energy source is either any Solid Fuel with a Burn Time, or a Diesel/Semi-Fluid Fuel. Can be throttled back in increments of 5%% to reduce Steam output and Fuel consumption.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "大型锅炉是种用水和能量源生产蒸汽的多方块结构。这里说的“能量源”通常是指任何可以烧的固体燃料，或者柴油/半流质燃料。能够以每次5%%的幅度节流来减少蒸汽产出和燃料消耗。",
			),
		],
	)
	private const val LARGE_BOILER_DESCRIPTION: String = "gtpm.multiblock.large_boiler.description"

	@field:Trans(
		source = "Large Turbines are multiblocks that generate power from steam, gases, and plasma by having them spin the turbine's rotor. Energy output is based on rotor efficiency and current speed of turbine. Gearbox casings are used in the center of the structure.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "大型涡轮是一种使用蒸汽、燃气或等离子体转动涡轮转子来发电的多方块结构。转子效率和转子转速影响能量的输出。",
			),
		],
	)
	private const val LARGE_TURBINE_DESCRIPTION: String = "gtpm.multiblock.large_turbine.description"

	@field:Trans(
		source = "The Assembly Line is a large multiblock structure consisting of 5 to 16 \"slices\". In theory, it's large Assembling Machine, used for creating advanced crafting components.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "装配线是由5到16“片”组成的大型多方块结构。理论上，它是一个大型组装机，用于生产高级元件。",
			),
		],
	)
	private const val ASSEMBLY_LINE_DESCRIPTION: String = "gtpm.multiblock.assembly_line.description"

	@field:Trans(
		source = "The Large Chemical Reactor performs chemical reactions at 100%% energy efficiency. Overclocks multiply both speed and energy by 4. The multiblock requires exactly 1 Cupronickel Coil Block, which must be placed adjacent to the PTFE Pipe casing located in the center.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "大型化学反应釜能够以 100%% 的能效进行化学反应。超频将使得处理速度与耗能提升 4 倍。该多方块结构需要在中心位置的聚四氟乙烯管道方块旁放置 1 个白铜线圈方块。",
			),
		],
	)
	private const val LARGE_CHEMICAL_REACTOR_DESCRIPTION: String = "gtpm.multiblock.large_chemical_reactor.description"

	@field:Trans(
		source = "The Primitive Water Pump is a pre-Steam Era multiblock that collects water once per second, depending on the Biome it is in. It can use a Pump, ULV, or LV Output Hatch, increasing the amount of water per tier. Follows the formula: Biome Coefficient * Hatch Multiplier.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "原始水泵是一台前蒸汽时代的多方块设施，每秒进行一次水资源收集，每秒的收集量取决于其所处的生物群系。水泵输出仓以及 §8ULV§r 和 §7LV§r 的输出仓均可用于该设施，输出仓的等级越高，水资源的产出量也越高。产出量遵循的公式为：生物群系系数 * 输出仓倍数。",
			),
		],
	)
	private const val PRIMITIVE_WATER_PUMP_DESCRIPTION: String = "gtpm.multiblock.primitive_water_pump.description"

	@field:Trans(
		source = "Biome Coefficient:",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "生物群系系数：")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_0: String = "gtpm.multiblock.primitive_water_pump.extra1.0"

	@field:Trans(
		source = "  Ocean, River: 1000 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  海洋，河流：1000 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_1: String = "gtpm.multiblock.primitive_water_pump.extra1.1"

	@field:Trans(
		source = "  Swamp: 800 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  沼泽：800 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_2: String = "gtpm.multiblock.primitive_water_pump.extra1.2"

	@field:Trans(
		source = "  Jungle: 350 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  丛林：350 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_3: String = "gtpm.multiblock.primitive_water_pump.extra1.3"

	@field:Trans(
		source = "  Snowy: 300 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  覆雪群系：300 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_4: String = "gtpm.multiblock.primitive_water_pump.extra1.4"

	@field:Trans(
		source = "  Plains, Forest: 250 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  平原，森林：250 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_5: String = "gtpm.multiblock.primitive_water_pump.extra1.5"

	@field:Trans(
		source = "  Taiga: 175 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  针叶林：175 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_6: String = "gtpm.multiblock.primitive_water_pump.extra1.6"

	@field:Trans(
		source = "  Beach: 170 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  沙滩：170 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_7: String = "gtpm.multiblock.primitive_water_pump.extra1.7"

	@field:Trans(
		source = "  Other: 100 mB/s",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  其他：100 mB/s")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA1_8: String = "gtpm.multiblock.primitive_water_pump.extra1.8"

	@field:Trans(
		source = "Hatch Multipliers:",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "输出乘数：")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA2_0: String = "gtpm.multiblock.primitive_water_pump.extra2.0"

	@field:Trans(
		source = "  Pump Hatch: 1x",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "  水泵仓：1x")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA2_1: String = "gtpm.multiblock.primitive_water_pump.extra2.1"

	@field:Trans(
		source = "  ULV Output Hatch: 2x",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§8ULV§r输出仓：2x")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA2_2: String = "gtpm.multiblock.primitive_water_pump.extra2.2"

	@field:Trans(
		source = "  LV Output Hatch: 4x",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7LV§r输出仓：4x")],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA2_3: String = "gtpm.multiblock.primitive_water_pump.extra2.3"

	@field:Trans(source = "", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "")])
	private const val PRIMITIVE_WATER_PUMP_EXTRA2_4: String = "gtpm.multiblock.primitive_water_pump.extra2.4"

	@field:Trans(
		source = "While raining in the Pump's Biome, the total water production will be increased by 50%%.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "当水泵所处的生物群系下雨时，总产水量将增加50%%。",
			),
		],
	)
	private const val PRIMITIVE_WATER_PUMP_EXTRA2_5: String = "gtpm.multiblock.primitive_water_pump.extra2.5"

	@field:Trans(
		source = "Endervoir at Home",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "末影接口蓄水库-家用款")],
	)
	private const val PRIMITIVE_WATER_PUMP: String = "gtpm.machine.primitive_water_pump.tooltip"

	@field:Trans(
		source = "Making your first Steel",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "为你带来第一块钢")],
	)
	private const val PRIMITIVE_BLAST_FURNACE_BRONZE: String = "gtpm.machine.primitive_blast_furnace.bronze.tooltip"

	@field:Trans(
		source = "Aluminium Ice Box",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "啊哈我的大冰箱！")],
	)
	private const val VACUUM_FREEZER: String = "gtpm.machine.vacuum_freezer.tooltip"

	@field:Trans(
		source = "The only Machine you want to go Boom",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "唯一一台你想要爆一爆的机器")],
	)
	private const val IMPLOSION_COMPRESSOR: String = "gtpm.machine.implosion_compressor.tooltip"

	@field:Trans(source = "Electric Coke Oven", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "电力焦炉")])
	private const val PYROLYSE_OVEN: String = "gtpm.machine.pyrolyse_oven.tooltip"

	@field:Trans(source = "Fluid Refinery", translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "流体精炼厂")])
	private const val DISTILLATION_TOWER: String = "gtpm.machine.distillation_tower.tooltip"

	@field:Trans(
		source = "Just like the Oven at Home",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "就像家里的烤箱一样")],
	)
	private const val MULTI_FURNACE: String = "gtpm.machine.multi_furnace.tooltip"

	@field:Trans(
		source = "Fuel Ignition Chamber",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "燃料点火室")],
	)
	private const val LARGE_COMBUSTION_ENGINE: String = "gtpm.machine.large_combustion_engine.tooltip"

	@field:Trans(
		source = "Extreme Chemical Energy Releaser",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "极限化学能释放者")],
	)
	private const val EXTREME_COMBUSTION_ENGINE: String = "gtpm.machine.extreme_combustion_engine.tooltip"

	@field:Trans(
		source = "Makes Oil useful",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "有它，石油才有用")],
	)
	private const val CRACKER: String = "gtpm.machine.cracker.tooltip"

	@field:Trans(
		source = "Do not put your Head in it",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "别把头伸进去")],
	)
	private const val LARGE_TURBINE_STEAM: String = "gtpm.machine.large_turbine.steam.tooltip"

	@field:Trans(
		source = "Not a Jet Engine",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "并不是喷气发动机")],
	)
	private const val LARGE_TURBINE_GAS: String = "gtpm.machine.large_turbine.gas.tooltip"

	@field:Trans(
		source = "Plasma Energy Siphon",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "等离子能量虹吸器")],
	)
	private const val LARGE_TURBINE_PLASMA: String = "gtpm.machine.large_turbine.plasma.tooltip"

	@field:Trans(
		source = "We need more Steam!",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "再多来点蒸汽！")],
	)
	private const val LARGE_BOILER_BRONZE: String = "gtpm.machine.large_boiler.bronze.tooltip"

	@field:Trans(
		source = "Charcoal Incinerator",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "木炭吞噬者")],
	)
	private const val LARGE_BOILER_STEEL: String = "gtpm.machine.large_boiler.steel.tooltip"

	@field:Trans(
		source = "Where's the Magic Super Fuel?",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "我超级魔法燃料呢？")],
	)
	private const val LARGE_BOILER_TITANIUM: String = "gtpm.machine.large_boiler.titanium.tooltip"

	@field:Trans(
		source = "How do you even fuel this thing?",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "你手上有几座煤矿也不够它吃的吧？")],
	)
	private const val LARGE_BOILER_TUNGSTENSTEEL: String = "gtpm.machine.large_boiler.tungstensteel.tooltip"

	@field:Trans(
		source = "Making better fuels for Steel and Power",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "为炼钢和发电提供更优质的燃料")],
	)
	private const val COKE_OVEN: String = "gtpm.machine.coke_oven.tooltip"

	@field:Trans(
		source = "Not a multiblock Assembling Machine!",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "真不是什么多方块组装机！")],
	)
	private const val ASSEMBLY_LINE: String = "gtpm.machine.assembly_line.tooltip"

	@field:Trans(
		source = "Atomic Alloy Smelter",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "原子级合金熔炼机")],
	)
	private const val FUSION_REACTOR_LUV: String = "gtpm.machine.fusion_reactor.luv.tooltip"

	@field:Trans(
		source = "A SUN DOWN ON EARTH",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "一 轮 红 日 落 大 地")],
	)
	private const val FUSION_REACTOR_ZPM: String = "gtpm.machine.fusion_reactor.zpm.tooltip"

	@field:Trans(
		source = "A WHITE DWARF DOWN ON YOUR BASE",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "化 作 白 矮 星 砸 向 你")],
	)
	private const val FUSION_REACTOR_UV: String = "gtpm.machine.fusion_reactor.uv.tooltip"

	@field:Trans(
		source = "Black Box Reactor",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "黑盒反应器")],
	)
	private const val LARGE_CHEMICAL_REACTOR: String = "gtpm.machine.large_chemical_reactor.tooltip"

	@field:Trans(
		source = "Not to be confused with Multi-Smelter",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "不要与工业熔炉混淆")],
	)
	private const val STEAM_OVEN: String = "gtpm.machine.steam_oven.tooltip"

	@field:Trans(
		source = "A multiblock Macerator without the Byproducts",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "多方块研磨机，但是没有副产物")],
	)
	private const val STEAM_GRINDER: String = "gtpm.machine.steam_grinder.tooltip"

	@field:Trans(
		source = "But can it run Doom?",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "但它能运行《毁灭战士》吗？")],
	)
	private const val CENTRAL_MONITOR: String = "gtpm.machine.central_monitor.tooltip"

	@field:Trans(
		source = "When a few Machines just doesn't cut it",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "当几台机器无法解决问题时")],
	)
	private const val PROCESSING_ARRAY: String = "gtpm.machine.processing_array.tooltip"

	@field:Trans(
		source = "Parallelize the World",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "这个世界需要更多并行")],
	)
	private const val ADVANCED_PROCESSING_ARRAY: String = "gtpm.machine.advanced_processing_array.tooltip"

	@field:Trans(
		source = "Keeping those pesky particles out",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "将那些讨厌的灰尘拒之门外")],
	)
	private const val CLEANROOM: String = "gtpm.machine.cleanroom.tooltip"

	@field:Trans(
		source = "Underground fuel bakery",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "不烤面包烤燃料的地下面包房")],
	)
	private const val CHARCOAL_PILE: String = "gtpm.machine.charcoal_pile.tooltip"

	@field:Trans(
		source = "The Data Bank is a multiblock structure used for sharing Assembly Line Research Data between multiple Assembly Lines. Additionally, it enables Assembly Lines to read more complex research data on Data Modules.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "数据库是一个用于在多个装配线间分享研究数据的多方块结构。此外，它也能让装配线读取数据模块里更复杂的研究数据。",
			),
		],
	)
	private const val DATA_BANK_DESCRIPTION: String = "gtpm.multiblock.data_bank.description"

	@field:Trans(
		source = "The Research Station is a multiblock structure used for researching much more complex Assembly Line Research Data. " +
			"Any Research requiring a Data Orb or Data Module must be scanned in the Research Station. " +
			"Requires Compute Work Units (CWU/t) to research recipes, which is supplied by High Performance Computing Arrays (HPCAs).",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "研究站是个多方块结构，用于研究更复杂的装配线研究数据。任何需要数据球或数据模块的研究必须使用研究站而非扫描仪来扫描。研究站需要计算工作单位（CWU/t）来进行工作，这由高性能计算阵列（HPCA）提供。",
			),
		],
	)
	private const val RESEARCH_STATION_DESCRIPTION: String = "gtpm.multiblock.research_station.description"

	@field:Trans(
		source = "The Network Switch is a multiblock structure used for distributing Computation from many sources to many destinations. " +
			"It can accept any number of Computation Data Reception or Transmission Hatches. " +
			"It is necessary for Research Data which requires much higher Computation, as the Research Station can only accept one Computation Data Reception Hatch. " +
			"HPCAs must have a Bridge Component for the Network Switch to be able to access their Computation.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "网络交换机是个多方块结构，可以接受任意数量的算力数据靶仓输入，并从任意数量的算力数据源仓输出。对于需要更高算力的研究数据配方，网络交换机的存在是必要的，这是因为研究站只接受一个算力数据靶仓。当与HPCA连接时，HPCA必须具有桥接组件才可以令网络交换机接收其算力。",
			),
		],
	)
	private const val NETWORK_SWITCH_DESCRIPTION: String = "gtpm.multiblock.network_switch.description"

	@field:Trans(
		source = "The High Performance Computing Array (HPCA) is a multiblock structure used for creating Compute Work Units (CWU/t) for more complex Assembly Line Research Data. " +
			"The structure has a flexible 3x3 area which can be filled in any way with HPCA components. " +
			"Different components can provide different amounts of Computation, Cooling, as well as Energy Cost, Coolant Cost, and Heat Production. " +
			"When used with a Bridge Component, the HPCA can connect to Network Switches for combining and routing Computation from multiple sources to one or more destinations.",
		translations = [
			Translation(
				locale = MinecraftLocale.ZH_CN,
				text = "高性能计算阵列（HPCA）是个多方块结构，用于为更复杂的装配线研究数据提供计算工作单元（CWU/t）。该结构中有3×3的区域可以以任意方式填充HPCA组件，不同的组件提供不同数量的算力，冷却与能源成本，并且影响热量的产出与冷却液的消耗。当存在桥接组件时，HPCA可以连接入网络交换机，让不同来源的算力整合并输出到一个或多个目的地。",
			),
		],
	)
	private const val HPCA_DESCRIPTION: String = "gtpm.multiblock.hpca.description"

	@field:Trans(
		source = "Specialized Access Bus that only holds valid items",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "仅可容纳有效物品的特型访问总线")],
	)
	private const val MACHINE_HATCH: String = "gtpm.machine.machine_hatch.tooltip"

	@field:Trans(
		source = "§7Produces §f%d L §7of Steam with §f1 Coal",
		translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "§7每块§1煤炭§7可以生产§f%dL§7的蒸汽")],
	)
	private const val LARGE_BOILER_RATE_TOOLTIP: String = "gtpm.multiblock.large_boiler.rate_tooltip"

	private fun TipSpec.Text.localized(source: String, chinese: String, vararg arguments: Any): MutableComponent = line({ it.source(source).translation(MinecraftLocale.ZH_CN, chinese) }, *arguments)

	private fun TipSpec.Text.localizedTemplate(source: String, chinese: String): TipSpec.Template = template { it.source(source).translation(MinecraftLocale.ZH_CN, chinese) }
}
