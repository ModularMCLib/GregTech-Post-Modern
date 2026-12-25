package com.modularmc.gtpm.integration.ae2.machine.feature.multiblock

import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart
import com.modularmc.gtpm.integration.ae2.slot.IConfigurableSlotList

import appeng.api.stacks.GenericStack

/**
 * 直接取用 ME 网络库存的输入部件，在控制器成型后自动选择可用资源。
 * 重复配置检查在服务端线程运行，跳过拥有本地缓存的输入部件和路由已隔离的入口。
 */
interface IMEStockingPart :
	IMultiPart,
	AutoStockingPart {
	/** 返回当前部件的网络库存视图，有效期与机器一致。*/
	fun getSlotList(): IConfigurableSlotList

	/**
	 * @return 同一多方块内可共享配方路由的其他库存输入已配置此资源时返回 `true`。
	 */
	fun testConfiguredInOtherPart(config: GenericStack?): Boolean

	/**
	 * 移除会在同一条配方路由中重复暴露一份网络库存的配置。
	 */
	fun validateConfig() {
		val slots = getSlotList()
		for (i in 0..<slots.getConfigurableSlots()) {
			val slot = slots.getConfigurableSlot(i)
			if (slot.getConfig() != null) {
				val configuredStack = slot.getConfig()
				if (testConfiguredInOtherPart(configuredStack)) {
					slot.setConfig(null)
					slot.setStock(null)
				}
			}
		}
	}
}
