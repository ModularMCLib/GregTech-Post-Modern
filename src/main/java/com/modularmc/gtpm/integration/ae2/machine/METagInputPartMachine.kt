package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.integration.ae2.gui.fancy.METagConfigurator

import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.level.material.Fluid

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import com.lowdragmc.lowdraglib2.gui.ui.UIElement

import kotlin.math.max

/** 拥有本地缓存和直接取用网络的两种输入共用标签筛选规则。*/
abstract class METagInputPartMachine protected constructor(info: BlockEntityCreationInfo, fluid: Boolean, stocking: Boolean) : MEStockingInputPartMachine(info, fluid, stocking, 18) {
	@SaveField
	@SyncToClient
	var allowedTag = ""
		private set

	@SaveField
	@SyncToClient
	var excludedTag = ""
		private set

	@SaveField
	@SyncBoth
	private var target = if (fluid) 64000 else 64

	fun getTarget(): Int = target

	override fun allowsManualSelection(): Boolean = false

	override fun targetAmount(): Long = (if (stocking) 1 else max(1, target)).toLong()

	@ServerFieldNormalizer(fieldName = ["target"])
	private fun normalizeTarget(amount: Int): Int = max(1, amount)

	fun setTarget(value: Int) {
		target = max(1, value)
	}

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
		if (stocking) getSlotList().clearInventory(0)
		if (isFormed()) refreshInputs()
	}

	override fun accepts(key: AEKey): Boolean = super.accepts(key) && (excludedTag.isEmpty() || !matches(key, excludedTag)) &&
		(allowedTag.isEmpty() || matches(key, allowedTag))

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement {
		shell.attachCornerConfigurator(this, METagConfigurator(this))
		return super.createUIWidget(shell)
	}

	companion object {
		private fun matches(key: AEKey, tag: String): Boolean {
			val id = ResourceLocation.tryParse(tag) ?: return false
			if (key is AEItemKey) {
				return key.getItem().builtInRegistryHolder()
					.`is`(TagKey.create<Item>(Registries.ITEM, id))
			}
			return key is AEFluidKey &&
				key.getFluid().builtInRegistryHolder().`is`(TagKey.create<Fluid>(Registries.FLUID, id))
		}
	}
}
