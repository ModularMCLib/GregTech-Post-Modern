package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart
import com.modularmc.gtpm.api.machine.feature.multiblock.RecipeModePart
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.integration.ae2.gui.element.MEPatternBufferPageElement
import com.modularmc.gtpm.integration.ae2.gui.element.MEPatternBufferPageElement.Companion.height

import com.lowdragmc.lowdraglib2.gui.ui.UIElement

import kotlin.math.max

/** 样板总成和镜像仓共用隔离输入，各入口使用自己的颜色。*/
abstract class MEPatternPartMachine protected constructor(info: BlockEntityCreationInfo) :
	MEPartMachine(info, IO.IN),
	IDistinctPart,
	RecipeModePart {
	// 每个实际入口单独保存配方类型。修改镜像仓的选择不会覆盖总成的选择。
	@SaveField
	@SyncToClient
	final override var recipeMode = ""
		private set

	/** 共享的是库存，路由和配方类型仍由各入口独立管理。*/
	abstract val buffer: MEPatternBufferPartMachine?

	override fun applyRecipeMode(id: String) {
		recipeMode = id
		refreshPatterns()
	}

	override fun addedToController(controller: MultiblockControllerMachine, structureName: String) {
		super.addedToController(controller, structureName)
		if (!isRemote()) refreshPatterns()
	}

	override fun removedFromController(controller: MultiblockControllerMachine, structureName: String) {
		super.removedFromController(controller, structureName)
		if (!isRemote() && !isRemoved()) refreshPatterns()
	}

	private fun refreshPatterns() {
		val buffer = this.buffer
		buffer?.requestPatternRefresh()
	}

	override fun getPageWidth(): Int = MEPatternBufferPageElement.WIDTH

	override fun getPageHeight(): Int {
		val buffer = this.buffer
		return if (buffer == null) 70 else max(70, height(buffer.patternInventory.slots))
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement {
		val buffer = this.buffer
		if (buffer == null) return UIElement()
		shell.getHolder(buffer)
		return MEPatternBufferPageElement(buffer, this, shell)
	}

	override fun attachConfigurators(panel: ConfiguratorPanel) {
		val buffer = this.buffer
		if (buffer != null) buffer.attachBufferConfigurators(panel)
	}

	override fun isDistinct(): Boolean = true

	override fun setDistinct(distinct: Boolean) {
		// 样板路由始终保持独立，控制器切换普通总线的隔离状态时也不受影响。
	}

	override fun updatePortColors(color: Int, notify: Boolean) {
		// 样板端口直接读取自身入口的颜色，绑定远端总成的镜像端口同样如此。
		if (notify) refreshRecipePorts()
	}

	protected fun refreshRecipePorts() {
		for (controller in getControllers()) {
			if (controller is WorkableMultiblockMachine) controller.refreshRecipePorts()
		}
	}
}
