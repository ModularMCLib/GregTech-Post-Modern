package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo

class MEInputHatchPartMachine @JvmOverloads constructor(info: BlockEntityCreationInfo, requestCrafting: Boolean = false) : MENormalInputPartMachine(info, true, false, MENormalInputPartMachine.Companion.CONFIG_SIZE, requestCrafting)
