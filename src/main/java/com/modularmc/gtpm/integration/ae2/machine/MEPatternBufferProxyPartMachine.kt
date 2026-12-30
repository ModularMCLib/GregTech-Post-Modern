package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder
import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.TickableSubscription
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.team.MachineAction
import com.modularmc.gtpm.common.data.GTDataComponents
import com.modularmc.gtpm.common.team.MachineAssets
import com.modularmc.gtpm.common.team.machine.allowed

import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

import it.unimi.dsi.fastutil.objects.ObjectList

open class MEPatternBufferProxyPartMachine(info: BlockEntityCreationInfo) :
	MEPatternPartMachine(info),
	IDataStickInteractable {
	private var ports: ObjectList<RecipeHandlerList> = ObjectList.of()
	private var resolveSubscription: TickableSubscription? = null

	@SaveField
	@SyncToClient
	var bufferPos: BlockPos? = null
		private set

	private var linkedBuffer: MEPatternBufferPartMachine? = null

	override val buffer: MEPatternBufferPartMachine?
		get() {
			val resolved = resolveBuffer()
			if (resolved !== linkedBuffer) replaceResolvedBuffer(resolved)
			return linkedBuffer
		}

	public override fun onLoad() {
		super.onLoad()
		if (!isRemote()) replaceResolvedBuffer(resolveBuffer())
	}

	public override fun onUnload() {
		super.onUnload()
		unsubscribe(resolveSubscription)
		resolveSubscription = null
		linkedBuffer?.removeProxy(this)
		ports = ObjectList.of()
		linkedBuffer = null
	}

	override fun getRecipeHandlers(): ObjectList<RecipeHandlerList> = ports

	fun setBuffer(pos: BlockPos?) {
		bufferPos = pos?.immutable()
		replaceResolvedBuffer(resolveBuffer())
	}

	fun isLinkedTo(source: MEPatternBufferPartMachine): Boolean = linkedBuffer === source

	internal fun bufferUnloaded(source: MEPatternBufferPartMachine) {
		if (linkedBuffer === source) replaceResolvedBuffer(null)
	}

	private fun resolveBuffer(): MEPatternBufferPartMachine? {
		val level = level ?: return null
		val pos = bufferPos ?: return null
		if (!level.isLoaded(pos)) return null
		val machine = MetaMachine.getMachine(level, pos) as? MEPatternBufferPartMachine ?: return null
		if (machine.isRemoved) return null
		if (!isRemote() && (ownerRef == null || machine.ownerRef != ownerRef || !MachineAssets.canStart(machine))) return null
		return machine
	}

	override fun onTeamAssetRefreshed() {
		buffer
	}

	private fun replaceResolvedBuffer(resolved: MEPatternBufferPartMachine?) {
		if (linkedBuffer !== resolved) {
			linkedBuffer?.removeProxy(this)
			linkedBuffer = resolved
			resolved?.addProxy(this)
			if (!isRemote()) {
				ports = resolved?.getInternalRecipeHandler()?.forProxy(this) ?: ObjectList.of()
				refreshRecipePorts()
			}
		}
		// 真实总成可能比镜像晚加载。只在区块已经加载时解析绑定。
		if (!isRemote() && bufferPos != null && resolved == null && !isRemoved()) {
			if (resolveSubscription == null) resolveSubscription = subscribeServerTick(::retryLink)
		} else {
			unsubscribe(resolveSubscription)
			resolveSubscription = null
		}
	}

	private fun retryLink() {
		if (offsetTimer % 20 == 0L) buffer
	}

	override fun canCreateUI(player: Player, holder: MachineUIHolder): Boolean {
		val resolved = buffer ?: return false
		return allowed(player, resolved, MachineAction.VIEW)
	}

	override fun onMachineDestroyed() {
		super.onMachineDestroyed()
		setBuffer(null)
	}

	override fun onDataStickUse(player: Player, dataStick: ItemStack): InteractionResult {
		val bufferPos = dataStick.get(GTDataComponents.DATA_COPY_POS)
		if (bufferPos != null) {
			setBuffer(bufferPos)
			return InteractionResult.SUCCESS
		}
		return InteractionResult.PASS
	}
}
