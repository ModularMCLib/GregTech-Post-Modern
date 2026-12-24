package com.modularmc.gtpm.integration.ae2.sync

import net.minecraft.nbt.CompoundTag

import appeng.api.networking.IManagedGridNode
import com.mojang.serialization.Codec

/** AE2 通过 NBT 保存活跃节点。由集成层处理这一存档边界。 */
object GridNodeCodec {
	@JvmStatic
	fun <T : IManagedGridNode> of(node: T): Codec<T> = CompoundTag.CODEC.xmap(
		{ tag -> node.also { it.loadFromNBT(tag) } },
		{ value -> CompoundTag().also(value::saveToNBT) },
	)
}
