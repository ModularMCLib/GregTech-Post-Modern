package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.api.machine.trait.MachineTrait
import com.modularmc.gtpm.api.machine.trait.MachineTraitType
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.FieldCodecs.registerContextual
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.config.GTPMConfigHolder
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine
import com.modularmc.gtpm.integration.ae2.sync.GridNodeCodec.of

import net.minecraft.core.Direction

import appeng.api.networking.GridFlags
import appeng.api.networking.IInWorldGridNodeHost
import appeng.me.ManagedGridNode
import appeng.me.helpers.BlockEntityNodeListener
import com.mojang.serialization.Codec

import java.util.*

/**
 * 持有并维护 ME 网络节点的机器组件。
 * [IGridConnectedMachine] 已实现 [IInWorldGridNodeHost]，因此由机器本身对外提供节点能力。
 *
 * @see IInWorldGridNodeHost
 *
 * @see IGridConnectedMachine
 */
open class GridNodeHolder(machine: IGridConnectedMachine) : MachineTrait() {
	override fun getTraitType(): MachineTraitType<GridNodeHolder> = TYPE

	@SaveField
	@JvmField
	protected var mainNode: ManagedGridNode?
	private var mainNodeCreationScheduled = false

	init {
		this.mainNode = createManagedNode(machine)
	}

	fun getMainNode(): ManagedGridNode = mainNode ?: createManagedNode(getMachine() as IGridConnectedMachine).also { mainNode = it }

	protected open fun createManagedNode(machine: IGridConnectedMachine): ManagedGridNode = ManagedGridNode(
		machine,
		BlockEntityNodeListener.INSTANCE,
	)
		.setFlags(GridFlags.REQUIRE_CHANNEL)
		.setVisualRepresentation(machine.self().getDefinition().getItem())
		.setIdlePowerUsage(GTPMConfigHolder.INSTANCE.compat.ae2.meHatchEnergyUsage)
		.setInWorldNode(true)
		.setExposedOnSides(
			if (machine.self().hasFrontFacing()) {
				EnumSet.of<Direction>(
					machine.self().getFrontFacing(),
				)
			} else {
				EnumSet.allOf<Direction>(Direction::class.java)
			},
		)
		.setTagName("proxy") as ManagedGridNode

	protected open fun createMainNode() {
		mainNodeCreationScheduled = false
		if (!getMainNode().isReady()) {
			getMainNode().create(checkNotNull(getLevel()), getBlockPos())
		}
	}

	override fun onMachineLoad() {
		super.onMachineLoad()
		if (!mainNodeCreationScheduled && !getMainNode().isReady()) {
			mainNodeCreationScheduled = true
			getMachine().scheduleForNextServerTick(Runnable { this.createMainNode() })
		}
	}

	override fun onMachineUnload() {
		super.onMachineUnload()
		mainNode?.destroy()
		mainNode = null
		mainNodeCreationScheduled = false
	}

	companion object {
		init {
			registerContextual(
				ManagedGridNode::class.java,
				object : ContextualFieldCodec<ManagedGridNode> {
					override fun codec(context: ContextualFieldCodec.Context<ManagedGridNode>): Codec<ManagedGridNode> {
						val node = context.currentValue
						return of<ManagedGridNode>(if (node == null) (context.holder as GridNodeHolder).getMainNode() else node)
					}
				},
			)
		}

		@JvmField
		val TYPE: MachineTraitType<GridNodeHolder> = MachineTraitType<GridNodeHolder>(GridNodeHolder::class.java)
	}
}
