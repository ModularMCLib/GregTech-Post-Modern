package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart

import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant

@TransVariants(
	keyPrefix = "gtpm.gui",
	value = [
		Variant(
			id = "title.adv_stocking_config.min_item_count",
			source = "Min. Item Count",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "最小物品量")],
		), Variant(
			id = "adv_stocking_config.min_item_count",
			source = "Minimum Item Stack Size for Automated Pulling",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "自动拉取的最小物品量")],
		),
	],
)
class MEStockingBusPartMachine(info: BlockEntityCreationInfo) :
	MEStockingInputPartMachine(info, false, true, MENormalInputPartMachine.Companion.CONFIG_SIZE),
	IMEStockingPart
