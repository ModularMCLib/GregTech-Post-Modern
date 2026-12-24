package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.fancy.TabsWidget
import com.modularmc.gtpm.api.machine.TickableSubscription
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator
import com.modularmc.gtpm.api.machine.multiblock.part.TieredIOPartMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine
import com.modularmc.gtpm.integration.ae2.machine.trait.GridNodeHolder

import net.minecraft.core.Direction

import appeng.api.networking.IManagedGridNode
import appeng.api.networking.security.IActionSource

import java.util.EnumSet

/** 管理固定连接方向的 ME 舱室生命周期。镜像仓不创建或对外提供 AE 节点。*/
abstract class MEPartMachine protected constructor(info: BlockEntityCreationInfo, io: IO) : TieredIOPartMachine(info, io) {
	@SaveField
	private val nodeHolder = (this as? IGridConnectedMachine)?.let { attachTrait(GridNodeHolder(it)) }

	@JvmField
	@SyncToClient
	protected var isOnline: Boolean = false

	@JvmField
	protected val actionSource: IActionSource = IActionSource.ofMachine { getMainNode().node }
	private var networkTick: TickableSubscription? = null

	fun getMainNode(): IManagedGridNode = checkNotNull(nodeHolder) { "A pattern proxy has no network node" }.getMainNode()

	open fun isOnline(): Boolean = isOnline

	open fun setOnline(online: Boolean) {
		if (isOnline == online) return
		isOnline = online
		updateInventorySubscription()
	}

	override fun onLoad() {
		super.onLoad()
		updatePortColors(getPaintingColor(), false)
		if (nodeHolder != null) scheduleForNextServerTick(::updateInventorySubscription)
	}

	final override fun onPaintingColorChanged(color: Int) {
		updatePortColors(color, true)
	}

	protected open fun updatePortColors(color: Int, notify: Boolean) {
		for (port in getRecipeHandlers()) port.setColor(color, notify)
	}

	override fun attachConfigurators(panel: ConfiguratorPanel) {
		panel.attachConfigurators(WorkingEnabledConfigurator(this))
	}

	protected fun createCircuitSlot(dropOnBreak: Boolean): NotifiableItemStackHandler = attachTrait<NotifiableItemStackHandler>(NotifiableItemStackHandler(1, IO.IN, IO.NONE))
		.setFilter(IntCircuitBehaviour::isIntegratedCircuit)
		.shouldSearchContent(false)
		.shouldDropInventoryInWorld(dropOnBreak)

	override fun onUnload() {
		unsubscribe(networkTick)
		networkTick = null
		isOnline = false
		super.onUnload()
	}

	override fun onRotated(oldFacing: Direction, newFacing: Direction) {
		super.onRotated(oldFacing, newFacing)
		if (nodeHolder != null) getMainNode().setExposedOnSides(EnumSet.of(newFacing))
	}

	override fun onWorkingEnabledChanged() {
		super.onWorkingEnabledChanged()
		updateInventorySubscription()
	}

	protected open fun shouldSubscribe(): Boolean = isWorkingEnabled() && isOnline()

	protected fun updateInventorySubscription() {
		if (this !is IGridConnectedMachine || isRemote()) return
		if (shouldSubscribe()) {
			networkTick = subscribeServerTick(networkTick, this::autoIO)
		} else {
			unsubscribe(networkTick)
			networkTick = null
		}
	}

	/** ME 连接方向固定，因此不提供面配置页。*/
	override fun attachSideTabs(tabs: TabsWidget) {
		attachMachineModeTab(tabs)
	}

	override fun tintColor(index: Int): Int = if (index == 9) getRealColor() else -1
}
