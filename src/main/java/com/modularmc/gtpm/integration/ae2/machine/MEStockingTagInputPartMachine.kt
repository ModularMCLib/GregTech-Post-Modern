package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.integration.ae2.gui.fancy.METagConfigurator

import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import com.lowdragmc.lowdraglib2.gui.ui.UIElement

/** 从 ME 网络库存自动选择符合标签规则的物品或流体。 */
class MEStockingTagInputPartMachine(info: BlockEntityCreationInfo, fluid: Boolean) : MEStockingInputPartMachine(info, fluid, size = 18) {
	@SaveField
	@SyncToClient
	var allowedTag = ""
		private set

	@SaveField
	@SyncToClient
	var excludedTag = ""
		private set

	override fun allowsManualSelection(): Boolean = false

	@RPCMethod
	fun configureTag(exclude: Boolean, value: String) {
		if (value.length > 256) return
		val tag = value.trim().removePrefix("#")
		val normalized = if (tag.isEmpty()) "" else (ResourceLocation.tryParse(tag) ?: return).toString()
		if (exclude) {
			excludedTag = normalized
		} else {
			allowedTag = normalized
		}
		getSlotList().clearInventory(0)
		if (isFormed) refreshInputs()
	}

	override fun accepts(key: AEKey): Boolean = super.accepts(key) && (excludedTag.isEmpty() || !matches(key, excludedTag)) &&
		(allowedTag.isEmpty() || matches(key, allowedTag))

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement {
		shell.attachCornerConfigurator(this, METagConfigurator(this))
		return super.createUIWidget(shell)
	}

	private companion object {
		fun matches(key: AEKey, tag: String): Boolean {
			val id = ResourceLocation.tryParse(tag) ?: return false
			return when (key) {
				is AEItemKey -> key.isTagged(TagKey.create(Registries.ITEM, id))
				is AEFluidKey -> key.isTagged(TagKey.create(Registries.FLUID, id))
				else -> false
			}
		}
	}
}
