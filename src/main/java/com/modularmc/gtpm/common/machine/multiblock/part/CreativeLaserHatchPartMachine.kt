package com.modularmc.gtpm.common.machine.multiblock.part

import com.modularmc.gtpm.api.GTValues
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.IO
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.machine.feature.IDataInfoProvider
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.machine.multiblock.part.TieredIOPartMachine
import com.modularmc.gtpm.api.machine.trait.NotifiableLaserContainer
import com.modularmc.gtpm.api.recipe.GTRecipe
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.common.gui.creative.CreativeEnergyPage
import com.modularmc.gtpm.common.item.behavior.PortableScannerBehavior
import com.modularmc.gtpm.utils.GTUtil

import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel

import com.lowdragmc.lowdraglib2.gui.ui.UIElement

class CreativeLaserHatchPartMachine(info: BlockEntityCreationInfo) :
	TieredIOPartMachine(info, IO.IN),
	IDataInfoProvider {
	@SaveField
	@SyncToClient
	private var setTier: Int = GTValues.MAX_TRUE

	@SaveField
	@SyncToClient
	private var voltage: Long = GTValues.VEX[setTier]

	@SaveField
	@SyncToClient
	var amps: Int = 1
		private set

	@SaveField
	private var maxEnergy: Long = safeMultiply(voltage, amps)

	@SaveField
	private val buffer: NotifiableLaserContainer = attachTrait(
		InfinityLaserContainer(maxEnergy, voltage, amps.toLong(), 0L, 0L),
	).apply {
		setEnergyStored(maxEnergy)
	}

	override fun onLoad() {
		super.onLoad()
		updateEnergyContainer()
	}

	override fun canShared(controller: MultiblockControllerMachine, structureName: String): Boolean = false

	@RPCMethod
	fun setCreativeLaserVoltage(voltage: Long) {
		this.voltage = maxOf(MIN_VOLTAGE, voltage)
		setTier = maxOf(MIN_TIER, GTUtil.getFloorTierByVoltage(this.voltage).toInt())
		maxEnergy = safeMultiply(this.voltage, amps)
		syncDataHolder.markClientSyncFieldDirty("voltage")
		syncDataHolder.markClientSyncFieldDirty("setTier")
		updateMachine()
	}

	@RPCMethod
	fun setCreativeLaserTier(tier: Int) {
		setTier = tier.coerceIn(MIN_TIER, GTValues.MAX_TRUE)
		voltage = GTValues.VEX[setTier]
		maxEnergy = safeMultiply(voltage, amps)
		syncDataHolder.markClientSyncFieldDirty("setTier")
		syncDataHolder.markClientSyncFieldDirty("voltage")
		updateMachine()
	}

	@RPCMethod
	fun setCreativeLaserAmps(amps: Int) {
		this.amps = amps.coerceIn(1, MAX_AMPS)
		maxEnergy = safeMultiply(voltage, this.amps)
		syncDataHolder.markClientSyncFieldDirty("amps")
		updateMachine()
	}

	private fun updateEnergyContainer() {
		maxEnergy = safeMultiply(voltage, amps)
		buffer.resetBasicInfo(maxEnergy, voltage, amps.toLong(), 0L, 0L)
		buffer.setEnergyStored(maxEnergy)
	}

	private fun updateMachine() {
		updateEnergyContainer()
		if (level is ServerLevel) {
			for (controller in controllers.toList()) {
				if (controller.isFormed) {
					controller.invalidateStructure(getSubstructureName(controller) ?: MultiblockControllerMachine.DEFAULT_STRUCTURE)
				}
			}
		}
	}

	override fun createUIWidget(shell: FancyMachineUIWidget): UIElement {
		val page = CreativeEnergyPage.hatch()
		page.voltage({ voltage }) { value ->
			setCreativeLaserVoltage(value)
			if (isRemote) {
				rpcToServer("setCreativeLaserVoltage", value)
			}
		}.setMin(MIN_VOLTAGE).setMax(Long.MAX_VALUE)
		page.tiers(shell, MIN_TIER, { setTier }) { tier ->
			setCreativeLaserTier(tier)
			if (isRemote) {
				rpcToServer("setCreativeLaserTier", tier)
			}
		}
		page.amperage({ amps }) { value ->
			setCreativeLaserAmps(value)
			if (isRemote) {
				rpcToServer("setCreativeLaserAmps", value)
			}
		}.setMin(1).setMax(MAX_AMPS)
		return page
	}

	override fun getPageWidth(): Int = CreativeEnergyPage.LONG_WIDTH

	override fun getPageHeight(): Int = CreativeEnergyPage.HATCH_HEIGHT

	override fun hasPlayerInventory(): Boolean = false

	override fun tintColor(index: Int): Int = if (index == 2) GTValues.VC[tier] else super.tintColor(index)

	override fun getDataInfo(mode: PortableScannerBehavior.DisplayMode): MutableList<Component> {
		if (mode == PortableScannerBehavior.DisplayMode.SHOW_ALL ||
			mode == PortableScannerBehavior.DisplayMode.SHOW_ELECTRICAL_INFO
		) {
			return mutableListOf(
				Component.literal("${buffer.energyStored}/${buffer.energyCapacity} EU"),
			)
		}
		return mutableListOf()
	}

	private class InfinityLaserContainer(maxCapacity: Long, maxInputVoltage: Long, maxInputAmperage: Long, maxOutputVoltage: Long, maxOutputAmperage: Long) : NotifiableLaserContainer(maxCapacity, maxInputVoltage, maxInputAmperage, maxOutputVoltage, maxOutputAmperage) {
		override fun handleRecipeInner(io: IO, recipe: GTRecipe, left: MutableList<Long>, simulate: Boolean): MutableList<Long> = super.handleRecipeInner(io, recipe, left, true)

		override fun changeEnergy(energyToAdd: Long): Long {
			val oldEnergyStored = energyStored
			val newEnergyStored = (if (energyCapacity - oldEnergyStored < energyToAdd) energyCapacity else oldEnergyStored + energyToAdd).coerceAtLeast(0L)
			return newEnergyStored - oldEnergyStored
		}

		override fun checkOutputSubscription() {}

		override fun serverTick() {}

		override fun acceptEnergyFromNetwork(side: Direction, voltage: Long, amperage: Long): Long = 0L

		override fun outputsEnergy(side: Direction): Boolean = false

		override fun inputsEnergy(side: Direction): Boolean = false
	}

	companion object {
		private const val MIN_TIER = GTValues.IV
		private val MIN_VOLTAGE = GTValues.V[MIN_TIER]
		private const val MAX_AMPS = 67_108_864

		private fun safeMultiply(voltage: Long, amps: Int): Long {
			if (voltage <= 0L || amps <= 0) return 0L
			return if (voltage > Long.MAX_VALUE / amps) Long.MAX_VALUE else voltage * amps
		}
	}
}
