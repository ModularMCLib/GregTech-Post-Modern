package com.modularmc.gtpm.integration.ae2.machine.trait

import com.modularmc.gtpm.api.machine.MetaMachine
import com.modularmc.gtpm.api.machine.trait.MachineTrait
import com.modularmc.gtpm.api.machine.trait.MachineTraitType
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.FieldCodecs.registerContextual
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.integration.ae2.sync.GridNodeCodec.of

import net.minecraft.core.Direction

import appeng.api.networking.GridHelper
import appeng.api.networking.IManagedGridNode
import appeng.api.util.AECableType
import appeng.me.helpers.BlockEntityNodeListener
import appeng.me.helpers.IGridConnectedBlockEntity
import com.mojang.serialization.Codec

open class GridNodeHostTrait(machine: MetaMachine) :
	MachineTrait(),
	IGridConnectedBlockEntity {
	override fun getTraitType(): MachineTraitType<GridNodeHostTrait> = TYPE

	@SaveField
	private val proxy =
        GridHelper.createManagedNode(this, BlockEntityNodeListener.INSTANCE)
            .setInWorldNode(true)
            .setVisualRepresentation(machine.getDefinition().getItem())

    fun init() {
		proxy.create(checkNotNull(getLevel()), getBlockPos())
	}

	override fun getMainNode(): IManagedGridNode = proxy

	override fun saveChanges() {}

	override fun getCableConnectionType(dir: Direction): AECableType = AECableType.SMART

	companion object {
		init {
			registerContextual(
				IManagedGridNode::class.java,
				object : ContextualFieldCodec<IManagedGridNode> {
					override fun codec(context: ContextualFieldCodec.Context<IManagedGridNode>): Codec<IManagedGridNode> {
						val node = context.currentValue
						return of<IManagedGridNode>(if (node == null) (context.holder as GridNodeHostTrait).getMainNode() else node)
					}
				},
			)
		}

		@JvmField
		val TYPE: MachineTraitType<GridNodeHostTrait> =
			MachineTraitType<GridNodeHostTrait>(GridNodeHostTrait::class.java)
	}
}
