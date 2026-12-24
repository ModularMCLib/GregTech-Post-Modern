package com.modularmc.gtpm.integration.ae2.machine.feature.multiblock

/**
 * 自动库存输入的设置接口，供界面和其他库存部件读写阈值与刷新周期。
 * [IMEStockingPart] 另负责控制器生命周期和库存校验。修改运行中的设置应在所属服务端线程执行。
 */
interface AutoStockingPart {
	/**
	 * 供自动库存界面选择对应提示文案的存储类型。
	 */
	enum class StockingTarget {
		/**
		 * 物品库存输入。
		 */
		ITEM,

		/**
		 * 流体库存输入。
		 */
		FLUID,
	}

	/** 返回已配置资源对配方可见所需的最低库存。 */
	fun getMinStackSize(): Int

	/** 设置已配置资源对配方可见所需的最低库存。 */
	fun setMinStackSize(minStackSize: Int)

	/** 返回两次自动库存刷新之间的游戏刻数。 */
	fun getTicksPerCycle(): Int

	/** 设置两次自动库存刷新之间的游戏刻数。 */
	fun setTicksPerCycle(ticksPerCycle: Int)

	/**
	 * 返回此库存输入使用的是物品还是流体存储。
	 */
	fun getStockingTarget(): StockingTarget
}
