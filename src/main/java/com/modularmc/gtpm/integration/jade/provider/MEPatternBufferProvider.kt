package com.modularmc.gtpm.integration.jade.provider

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.client.util.TooltipHelper
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine
import com.modularmc.gtpm.integration.jade.GTElementHelper
import com.modularmc.gtpm.utils.FormattingUtil

import com.modularmc.mmclutils.utils.NumberUtils
import com.modularmc.registrate.localization.annotation.EnUS
import com.modularmc.registrate.localization.annotation.ZhCN

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntity
import net.neoforged.neoforge.fluids.FluidStack

import snownee.jade.api.BlockAccessor
import snownee.jade.api.ITooltip
import snownee.jade.api.config.IPluginConfig
import snownee.jade.api.fluid.JadeFluidObject
import snownee.jade.api.ui.JadeUI

open class MEPatternBufferProvider : MachineInfoProvider<CompoundTag>(ServerData, CompoundTag::class.java) {
	object ServerData : MachineInfoProvider.Data<MEPatternBufferPartMachine, CompoundTag>(
		GTPM.id("me_pattern_buffer"),
		MEPatternBufferPartMachine::class.java,
	) {
		override fun write(buffer: MEPatternBufferPartMachine): CompoundTag {
			val tag = CompoundTag()
			if (!buffer.isFormed()) {
				tag.putBoolean("formed", false)
				return tag
			}
			tag.putBoolean("formed", true)
			tag.putInt("proxies", buffer.getProxies().size)
			writeBufferTag(tag, buffer)
			return tag
		}

		fun writeBufferTag(compoundTag: CompoundTag, buffer: MEPatternBufferPartMachine) {
			val merged = buffer.mergeInternalSlots()
			val items = merged.items
			val fluids = merged.fluids

			val ops = buffer.getLevel()!!.registryAccess().createSerializationContext(NbtOps.INSTANCE)
			val itemsTag = ListTag()
			for (entry in items.object2LongEntrySet()) {
				val ct = ItemStack.CODEC.encodeStart(ops, entry.key!!).orThrow as CompoundTag
				ct.putLong("real", entry.getLongValue())
				itemsTag.add(ct)
			}
			if (!itemsTag.isEmpty()) compoundTag.put("items", itemsTag)

			val fluidsTag = ListTag()
			for (entry in fluids.object2LongEntrySet()) {
				val ct = FluidStack.CODEC.encodeStart(ops, entry.key!!).orThrow as CompoundTag
				ct.putLong("real", entry.getLongValue())
				fluidsTag.add(ct)
			}
			if (!fluidsTag.isEmpty()) compoundTag.put("fluids", fluidsTag)
		}
	}

	override fun addTooltip(data: CompoundTag, tooltip: ITooltip, player: Player, block: BlockAccessor, blockEntity: BlockEntity, config: IPluginConfig) {
		if (!data.getBooleanOr("formed", false)) return

		tooltip.add(
			Component.translatable(PROXIES_BOUND_KEY, data.getIntOr("proxies", 0))
				.withStyle(TooltipHelper.RAINBOW_HSL_SLOW),
		)
		readBufferTag(tooltip, data)
	}

	companion object {
		@field:EnUS("Buffer Proxies Bound: %s")
		@field:ZhCN("样板总成镜像绑定数量：%s")
		private const val PROXIES_BOUND_KEY = "gtpm.top.proxies_bound"

		@JvmStatic
		fun readBufferTag(tooltip: ITooltip, serverData: CompoundTag) {
			val ops = Minecraft.getInstance().level?.registryAccess()?.createSerializationContext(NbtOps.INSTANCE) ?: return
			val itemsTag = serverData.getListOrEmpty("items")
			for (t in itemsTag) {
				if (t !is CompoundTag) continue
				val stack = ItemStack.CODEC.parse(ops, t).result().orElse(null) ?: continue
				val count = t.getLongOr("real", 0L)
				if (!stack.isEmpty() && count > 0) {
					tooltip.add(JadeUI.smallItem(stack))
					val text: Component = Component.literal(" ")
						.append(
							Component.literal(NumberUtils.formatGrouped(count))
								.withStyle(ChatFormatting.DARK_PURPLE),
						)
						.append(Component.literal("× ").withStyle(ChatFormatting.WHITE))
						.append(stack.getHoverName().copy().withStyle(ChatFormatting.GOLD))
					tooltip.append(text)
				}
			}
			val fluidsTag = serverData.getListOrEmpty("fluids")
			for (t in fluidsTag) {
				if (t !is CompoundTag) continue
				val stack = FluidStack.CODEC.parse(ops, t).result().orElse(null) ?: continue
				val amount = t.getLongOr("real", 0L)
				if (!stack.isEmpty() && amount > 0) {
					tooltip.add(GTElementHelper.smallFluid(JadeFluidObject.of(stack.getFluid())))
					val text: Component = Component.literal(" ")
						.append(Component.literal(FormattingUtil.formatBuckets(amount)))
						.withStyle(ChatFormatting.DARK_PURPLE)
						.append(Component.literal(" ").withStyle(ChatFormatting.WHITE))
						.append(stack.getHoverName().copy().withStyle(ChatFormatting.DARK_AQUA))
					tooltip.append(text)
				}
			}
		}
	}
}
