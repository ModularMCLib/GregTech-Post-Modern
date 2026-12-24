package com.modularmc.gtpm.integration.xei

import net.minecraft.resources.ResourceLocation

import com.lowdragmc.lowdraglib2.gui.ui.UIElement

/**
 * 客户端配方编辑器。接收 JEI 或 EMI 提供的配方 ID，保持原输入材料不变。
 * 每次操作时从当前菜单查找编辑器。隐藏、已替换和已脱离菜单的编辑器均无效。
 */
interface RecipeIdTransferTarget {
	/** 检查当前选择，保持界面状态不变且不发送数据包。*/
	fun acceptsTransfer(): Boolean

	/** 请求服务端更新已选槽位。槽位不可编辑时返回 `false`。*/
	fun transfer(id: ResourceLocation): Boolean

	companion object {
		/** 在当前菜单的根节点下查找最前方的可见编辑器。没有时返回 `null`。*/
		@JvmStatic
		fun find(element: UIElement): RecipeIdTransferTarget? {
			if (!element.isVisible() || !element.isActive() || !element.isDisplayed()) return null
			if (element is RecipeIdTransferTarget) return element
			val children = element.getChildren()
			for (i in children.indices.reversed()) {
				find(children[i])?.let { return it }
			}
			return null
		}
	}
}
