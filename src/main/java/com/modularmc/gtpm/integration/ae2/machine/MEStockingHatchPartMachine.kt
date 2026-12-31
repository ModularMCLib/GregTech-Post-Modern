package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

@TransPrefix(valuePrefix = "gtpm.gui")
@VariantEnUS("title.adv_stocking_config.min_fluid_count", "Min. Fluid Count")
@VariantZhCN("title.adv_stocking_config.min_fluid_count", "最小流体量")
@VariantEnUS("adv_stocking_config.min_fluid_count", "Minimum Fluid Stack Size for Automated Pulling")
@VariantZhCN("adv_stocking_config.min_fluid_count", "自动拉取的最小流体量")
class MEStockingHatchPartMachine(info: BlockEntityCreationInfo) : MEStockingInputPartMachine(info, fluid = true, size = CONFIG_SIZE)
