package com.modularmc.gtpm.integration.ae2.machine.feature

import com.modularmc.gtpm.api.machine.feature.IMachineFeature
import com.modularmc.gtpm.config.GTPMConfigHolder

import net.minecraft.core.Direction

import appeng.api.networking.IGridNodeListener
import appeng.api.util.AECableType
import appeng.me.helpers.IGridConnectedBlockEntity

/**
 * 可接入 ME 网络的机器。节点创建和卸载由机器的节点组件负责。
 */
interface IGridConnectedMachine :
	IMachineFeature,
	IGridConnectedBlockEntity {
	/**
	 * @return 当前机器接入可用的 ME 网络时返回 `true`。
	 */
	fun isOnline(): Boolean

	fun setOnline(online: Boolean)

	/** 在已供电的节点存在待处理工作时由服务端调用。*/
	fun autoIO()

	/**
	 * @return 当前周期需要与 ME 网络交互时返回 `true`。
	 */
	fun shouldSyncME(): Boolean = self().getOffsetTimer() % ME_UPDATE_INTERVAL == 0L

	override fun getCableConnectionType(dir: Direction?): AECableType = AECableType.SMART

	/**
	 * 刷新 ME 网络连接状态。状态变化时通知机器。
	 *
	 * @return 刷新后的在线状态。
	 */
	fun updateMEStatus(): Boolean {
		val proxy = getMainNode()
		val online = proxy.isOnline && proxy.isPowered
		setOnline(online)
		return online
	}

	override fun saveChanges() {}

	override fun onMainNodeStateChanged(reason: IGridNodeListener.State?) {
		this.updateMEStatus()
	}

	companion object {
		@JvmField
		val ME_UPDATE_INTERVAL: Int = GTPMConfigHolder.INSTANCE.compat.ae2.updateIntervals
	}
}
