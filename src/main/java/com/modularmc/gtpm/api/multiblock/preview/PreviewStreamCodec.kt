package com.modularmc.gtpm.api.multiblock.preview

import com.modularmc.gtpm.api.multiblock.autobuild.plan.CellAction
import com.modularmc.gtpm.api.multiblock.autobuild.plan.PatternCellKey
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Cell
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Contribution
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Material
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Mode
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.RenderInfo
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.Structure
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview.StructureAmount

import net.minecraft.core.Direction
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

/** Registry-aware menu payload. The render state and position of each contribution follow its owning cell. */
internal object PreviewStreamCodec : StreamCodec<RegistryFriendlyByteBuf, StructurePreview> {
	override fun decode(buffer: RegistryFriendlyByteBuf): StructurePreview = with(buffer) {
		val id = readResourceLocation()
		val fingerprint = readUtf()
		val known = readBoolean()
		val structures = entries { Structure(readUtf(), readEnum(Mode::class.java)) }
		val cells = entries {
			val relative = readBlockPos()
			val world = if (readBoolean()) readBlockPos() else null
			val parts = entries {
				val name = readUtf()
				val key = PatternCellKey.STREAM_CODEC.decode(buffer)
				val target = state()
				val action = readEnum(CellAction::class.java)
				val direction = if (readBoolean()) readEnum(Direction::class.java) else null
				val info = RenderInfo(target, readBoolean(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer))
				val hatch = readBoolean()
				val installed = if (readBoolean()) state() else null
				Contribution(name, key, relative, target, action, direction, info, hatch, installed)
			}
			require(parts.isNotEmpty()) { "Preview cell has no contributions" }
			Cell(relative, world, parts, readBoolean())
		}
		val materials = entries {
			val candidates = entries { ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer) }
			require(candidates.isNotEmpty()) { "Preview material has no candidates" }
			val required = readVarLong()
			val available = readVarLong()
			val missing = readVarLong()
			val unlimited = readBoolean()
			val amounts = entries { StructureAmount(readUtf(), readVarLong()) }
			Material(candidates, required, available, missing, unlimited, amounts)
		}
		StructurePreview(id, fingerprint, known, structures, cells, materials)
	}

	override fun encode(buffer: RegistryFriendlyByteBuf, value: StructurePreview) {
		with(buffer) {
			writeResourceLocation(value.definitionId)
			writeUtf(value.fingerprint)
			writeBoolean(value.availabilityKnown)
			entries(value.structures) {
				writeUtf(it.name)
				writeEnum(it.mode)
			}
			entries(value.cells) { cell ->
				writeBlockPos(cell.relativePos)
				writeBoolean(cell.worldPos != null)
				cell.worldPos?.let(::writeBlockPos)
				entries(cell.contributions) { part ->
					writeUtf(part.structureName)
					PatternCellKey.STREAM_CODEC.encode(buffer, part.cellKey)
					writeById(Block.BLOCK_STATE_REGISTRY::getId, part.targetState)
					writeEnum(part.action)
					writeBoolean(part.requiredDirection != null)
					part.requiredDirection?.let(::writeEnum)
					writeBoolean(part.renderInfo.hasBlockEntity)
					ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, part.renderInfo.itemStack())
					writeBoolean(part.hatchReplaceable)
					writeBoolean(part.installed != null)
					part.installed?.let { writeById(Block.BLOCK_STATE_REGISTRY::getId, it) }
				}
				writeBoolean(cell.conflict)
			}
			entries(value.materials) { material ->
				entries(material.candidates()) { ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, it) }
				writeVarLong(material.required)
				writeVarLong(material.available)
				writeVarLong(material.missing)
				writeBoolean(material.unlimited)
				entries(material.structures) {
					writeUtf(it.structureName)
					writeVarLong(it.required)
				}
			}
		}
	}

	private fun RegistryFriendlyByteBuf.state(): BlockState =
		requireNotNull(Block.BLOCK_STATE_REGISTRY.byId(readVarInt())) { "Unknown preview block state" }

	private inline fun <T> RegistryFriendlyByteBuf.entries(read: () -> T): ObjectList<T> {
		val count = readVarInt()
		require(count in 0..readableBytes()) { "Invalid preview list size $count" }
		val result = ObjectArrayList<T>(count)
		repeat(count) { result.add(read()) }
		return ObjectImmutableList(result)
	}

	private inline fun <T> RegistryFriendlyByteBuf.entries(values: ObjectList<T>, write: (T) -> Unit) {
		writeVarInt(values.size)
		for (value in values) write(value)
	}
}
