package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

@TransPrefix(valuePrefix = "gtpm.gui")
@VariantEnUS("title.adv_stocking_config.min_item_count", "Min. Item Count")
@VariantZhCN("title.adv_stocking_config.min_item_count", "最小物品量")
@VariantEnUS("adv_stocking_config.min_item_count", "Minimum Item Stack Size for Automated Pulling")
@VariantZhCN("adv_stocking_config.min_item_count", "自动拉取的最小物品量")
class MEStockingBusPartMachine(info: BlockEntityCreationInfo) : MEStockingInputPartMachine(info, fluid = false, size = CONFIG_SIZE)
