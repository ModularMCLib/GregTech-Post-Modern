package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo

class MEInputBusPartMachine @JvmOverloads constructor(info: BlockEntityCreationInfo, requestCrafting: Boolean = false) : MENormalInputPartMachine(info, false, false, MENormalInputPartMachine.Companion.CONFIG_SIZE, requestCrafting)
