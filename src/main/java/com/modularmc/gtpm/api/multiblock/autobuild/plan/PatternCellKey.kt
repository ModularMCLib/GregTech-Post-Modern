package com.modularmc.gtpm.api.multiblock.autobuild.plan

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec

/** Stable address in the expanded pattern, independent of controller position, rotation and mirroring. */
@JvmRecord
data class PatternCellKey(val unitIndex: Int, val repetition: Int, val innerSlice: Int, val row: Int, val column: Int) {
	init {
		require(unitIndex >= 0 && repetition >= 0 && innerSlice >= 0 && row >= 0 && column >= 0) {
			"Pattern cell indexes must be non-negative"
		}
	}

	constructor(cell: PatternLayoutCell) : this(cell.unit, cell.repetition, cell.inner, cell.row, cell.column)

	fun address(structure: String): String = "$structure/$unitIndex/$repetition/$innerSlice/$row/$column"

	companion object {
		@JvmField
		val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, PatternCellKey> = object : StreamCodec<RegistryFriendlyByteBuf, PatternCellKey> {
			override fun decode(buffer: RegistryFriendlyByteBuf) = PatternCellKey(
				buffer.readVarInt(),
				buffer.readVarInt(),
				buffer.readVarInt(),
				buffer.readVarInt(),
				buffer.readVarInt(),
			)

			override fun encode(buffer: RegistryFriendlyByteBuf, value: PatternCellKey) {
				buffer.writeVarInt(value.unitIndex)
				buffer.writeVarInt(value.repetition)
				buffer.writeVarInt(value.innerSlice)
				buffer.writeVarInt(value.row)
				buffer.writeVarInt(value.column)
			}
		}
	}
}
