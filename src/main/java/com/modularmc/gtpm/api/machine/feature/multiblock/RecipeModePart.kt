package com.modularmc.gtpm.api.machine.feature.multiblock

import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine
import com.modularmc.gtpm.api.recipe.GTRecipeType
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod

/**
 * 支持独立配方类型的多方块输入。即使多个入口共享同一个库存，各入口仍各自保存并同步 [recipeMode]。
 * 空 ID 由输入端或控制器决定配方类型。只在所属世界的线程读取已连接的控制器。
 */
interface RecipeModePart : IMultiPart {
	/** 返回已保存的注册表 ID。空字符串表示自动选择。*/
	val recipeMode: String

	/** 在服务端保存已校验的 ID，并刷新当前部件的配方来源。*/
	fun applyRecipeMode(id: String)

	/** 读取主控制器提供的类型。未接入多方块时返回空数组。*/
	fun availableModes(): Array<GTRecipeType> {
		for (controller in getControllers()) {
			if (controller is IRecipeLogicMachine) return controller.getRecipeTypes()
		}
		return NO_MODES
	}

	/** 从当前可用类型中解析已选项。自动模式或类型不可用时返回 `null`。*/
	fun selectedMode(): GTRecipeType? {
		val id = this.recipeMode
		return if (id.isEmpty()) null else resolveMode(id)
	}

	private fun resolveMode(id: String): GTRecipeType? {
		for (type in availableModes()) {
			if (type.registryName.toString() == id) return type
		}
		return null
	}

	/** 控制器列表变化后重新校验。区块卸载时保留已保存的选择。*/
	fun validateRecipeMode() {
		if (recipeMode.isNotEmpty() && selectedMode() == null) selectRecipeMode("")
	}

	/** 为单库存部件创建独立输入端口。按槽划分的部件自行提供端口。*/
	fun createModeInput(io: IO, handlers: Iterable<IRecipeHandler<*>>): RecipeHandlerList = object : RecipeHandlerList(io) {
		override fun recipeType(): GTRecipeType? = selectedMode()
		override fun isDistinct(): Boolean = true
	}.apply { addHandlers(handlers) }

	/** 服务端接受可用的类型 ID 和空 ID。忽略无效或已失效的选择。*/
	@RPCMethod
	fun selectRecipeMode(id: String) {
		if (self().isRemote() || id.length > 256 || id == this.recipeMode) return
		if (!id.isEmpty() && resolveMode(id) == null) return
		applyRecipeMode(id)
		invalidateMatches()
	}

	/** 通知各控制器重新搜索配方，保留其当前类型及已扣料的运行任务。*/
	fun invalidateMatches() {
		for (controller in getControllers()) {
			if (controller is IRecipeLogicMachine) {
				val logic = controller.getRecipeLogic()
				logic.markLastRecipeDirty()
				logic.requestRecipeSearch()
			}
		}
	}

	companion object {
		/** 未接入多方块时共用的空数组。*/
		@JvmField
		val NO_MODES: Array<GTRecipeType> = emptyArray()
	}
}
