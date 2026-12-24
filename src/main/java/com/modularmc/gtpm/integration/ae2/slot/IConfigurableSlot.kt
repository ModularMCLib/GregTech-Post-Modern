package com.modularmc.gtpm.integration.ae2.slot

import appeng.api.stacks.GenericStack

/**
 * A slot that can be set to keep requesting.
 */
interface IConfigurableSlot {
	fun getConfig(): GenericStack?

	fun setConfig(value: GenericStack?)

	fun getStock(): GenericStack?

	fun setStock(value: GenericStack?)

	fun copy(): IConfigurableSlot
}
