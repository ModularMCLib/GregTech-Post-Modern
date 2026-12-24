package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart

class MEStockingTagInputPartMachine(info: BlockEntityCreationInfo, fluid: Boolean) :
	METagInputPartMachine(info, fluid, true),
	IMEStockingPart
