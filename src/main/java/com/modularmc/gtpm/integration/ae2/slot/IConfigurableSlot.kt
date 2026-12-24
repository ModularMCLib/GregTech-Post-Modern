package com.modularmc.gtpm.integration.ae2.slot

import appeng.api.stacks.GenericStack

/**
 * 可持续请求已配置资源的槽位。
 */
interface IConfigurableSlot {
	fun getConfig(): GenericStack?

	fun setConfig(value: GenericStack?)

	fun getStock(): GenericStack?

	fun setStock(value: GenericStack?)

	fun copy(): IConfigurableSlot
}
