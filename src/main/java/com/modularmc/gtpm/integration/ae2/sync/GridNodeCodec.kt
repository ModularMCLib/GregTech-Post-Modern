package com.modularmc.gtpm.integration.ae2.sync

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.ProblemReporter
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput

import appeng.api.networking.IManagedGridNode
import com.mojang.serialization.Codec

/** AE2 通过 NBT 保存活跃节点。由集成层处理这一存档边界。 */
object GridNodeCodec {
	@JvmStatic
	fun <T : IManagedGridNode> of(node: T, lookup: HolderLookup.Provider): Codec<T> = CompoundTag.CODEC.xmap(
		{ tag ->
			val problems = ProblemReporter.Collector()
			node.deserialize(TagValueInput.create(problems, lookup, tag))
			check(problems.isEmpty) { problems.report }
			node
		},
		{ value ->
			val problems = ProblemReporter.Collector()
			val output = TagValueOutput.createWithContext(problems, lookup)
			value.serialize(output)
			check(problems.isEmpty) { problems.report }
			output.buildResult()
		},
	)
}
