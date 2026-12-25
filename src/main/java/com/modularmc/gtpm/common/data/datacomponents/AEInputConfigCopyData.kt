package com.modularmc.gtpm.common.data.datacomponents

import com.modularmc.gtpm.api.sync_system.FieldCodecs

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

import appeng.api.stacks.GenericStack
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import it.unimi.dsi.fastutil.objects.ObjectArrayList

import java.util.Collections
import java.util.Optional

/** 闪存保存的输入配置快照。空值保留未配置槽位的下标。 */
class AEInputConfigCopyData(stacks: List<GenericStack?>, @get:JvmName("ghostCircuit") val ghostCircuit: Byte, @get:JvmName("distinctBuses") val distinctBuses: Boolean, @get:JvmName("autoPull") val autoPull: Boolean) {
	@get:JvmName("stacks")
	val stacks: List<GenericStack?> = Collections.unmodifiableList(ObjectArrayList(stacks))

	override fun equals(other: Any?): Boolean = this === other ||
		(
			other is AEInputConfigCopyData && stacks == other.stacks && ghostCircuit == other.ghostCircuit &&
				distinctBuses == other.distinctBuses && autoPull == other.autoPull
			)

	override fun hashCode(): Int {
		var result = stacks.hashCode()
		result = 31 * result + ghostCircuit.hashCode()
		result = 31 * result + distinctBuses.hashCode()
		return 31 * result + autoPull.hashCode()
	}

	override fun toString(): String = "AEInputConfigCopyData[stacks=$stacks, ghostCircuit=$ghostCircuit, distinctBuses=$distinctBuses, autoPull=$autoPull]"

	companion object {
		private val NULLABLE_STACK_STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, GenericStack?> =
			ByteBufCodecs.optional(GenericStack.STREAM_CODEC).map({ it.orElse(null) }, { Optional.ofNullable(it) })

		@JvmField
		val CODEC: Codec<AEInputConfigCopyData> = RecordCodecBuilder.create { instance ->
			instance.group(
				GenericStack.FAULT_TOLERANT_NULLABLE_LIST_CODEC.fieldOf("stacks").forGetter(AEInputConfigCopyData::stacks),
				Codec.BYTE.fieldOf("ghost_circuit").forGetter(AEInputConfigCopyData::ghostCircuit),
				Codec.BOOL.fieldOf("distinct_buses").forGetter(AEInputConfigCopyData::distinctBuses),
				Codec.BOOL.fieldOf("auto_pull").forGetter(AEInputConfigCopyData::autoPull),
			).apply(instance, ::AEInputConfigCopyData)
		}

		@JvmField
		val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, AEInputConfigCopyData> = StreamCodec.composite(
			NULLABLE_STACK_STREAM_CODEC.apply(ByteBufCodecs.list()), AEInputConfigCopyData::stacks,
			ByteBufCodecs.BYTE, AEInputConfigCopyData::ghostCircuit,
			ByteBufCodecs.BOOL, AEInputConfigCopyData::distinctBuses,
			ByteBufCodecs.BOOL, AEInputConfigCopyData::autoPull,
			::AEInputConfigCopyData,
		)

		init {
			FieldCodecs.register(AEInputConfigCopyData::class.java, CODEC, STREAM_CODEC)
		}
	}
}
