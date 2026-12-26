package com.modularmc.gtpm.integration.jade.provider

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.client.util.TooltipHelper
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferPartMachine
import com.modularmc.gtpm.integration.jade.GTElementHelper
import com.modularmc.gtpm.utils.FormattingUtil

import com.modularmc.mmclutils.utils.NumberUtils
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntity
import net.neoforged.neoforge.fluids.FluidStack

import snownee.jade.api.BlockAccessor
import snownee.jade.api.ITooltip
import snownee.jade.api.config.IPluginConfig
import snownee.jade.api.fluid.JadeFluidObject
import snownee.jade.api.ui.IElementHelper

open class MEPatternBufferProvider :
	MachineInfoProvider<MEPatternBufferPartMachine, CompoundTag>(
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

	override fun addTooltip(data: CompoundTag, tooltip: ITooltip, player: Player, block: BlockAccessor, blockEntity: BlockEntity, config: IPluginConfig) {
		if (!data.getBoolean("formed")) return

		tooltip.add(
			Component.translatable(PROXIES_BOUND_KEY, data.getInt("proxies"))
				.withStyle(TooltipHelper.RAINBOW_HSL_SLOW),
		)
		readBufferTag(tooltip, data)
	}

	companion object {
		@field:Trans(
			source = "Buffer Proxies Bound: %s",
			translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "样板总成镜像绑定数量：%s")],
		)
		private const val PROXIES_BOUND_KEY = "gtpm.top.proxies_bound"

		@JvmStatic
		fun writeBufferTag(compoundTag: CompoundTag, buffer: MEPatternBufferPartMachine) {
			val merged = buffer.mergeInternalSlots()
			val items = merged.items
			val fluids = merged.fluids

			val provider: HolderLookup.Provider = buffer.getLevel()!!.registryAccess()
			val itemsTag = ListTag()
			for (entry in items.object2LongEntrySet()) {
				val ct = entry.key!!.save(provider) as CompoundTag
				ct.putLong("real", entry.getLongValue())
				itemsTag.add(ct)
			}
			if (!itemsTag.isEmpty()) compoundTag.put("items", itemsTag)

			val fluidsTag = ListTag()
			for (entry in fluids.object2LongEntrySet()) {
				val ct = entry.key!!.save(provider) as CompoundTag
				ct.putLong("real", entry.getLongValue())
				fluidsTag.add(ct)
			}
			if (!fluidsTag.isEmpty()) compoundTag.put("fluids", fluidsTag)
		}

		@JvmStatic
		fun readBufferTag(tooltip: ITooltip, serverData: CompoundTag) {
			val helper = IElementHelper.get()

			val provider: HolderLookup.Provider = Minecraft.getInstance().level!!.registryAccess()
			val itemsTag = serverData.getList("items", Tag.TAG_COMPOUND.toInt())
			for (t in itemsTag) {
				if (t !is CompoundTag) continue
				val stack = ItemStack.parse(provider, t)
				val count = t.getLong("real")
				if (stack.isPresent() && !stack.get().isEmpty() && count > 0) {
					tooltip.add(helper.smallItem(stack.get()))
					val text: Component = Component.literal(" ")
						.append(
							Component.literal(NumberUtils.formatGrouped(count))
								.withStyle(ChatFormatting.DARK_PURPLE),
						)
						.append(Component.literal("× ").withStyle(ChatFormatting.WHITE))
						.append(stack.get().getHoverName().copy().withStyle(ChatFormatting.GOLD))
					tooltip.append(text)
				}
			}
			val fluidsTag = serverData.getList("fluids", Tag.TAG_COMPOUND.toInt())
			for (t in fluidsTag) {
				if (t !is CompoundTag) continue
				val stack = FluidStack.parse(provider, t)
				val amount = t.getLong("real")
				if (stack.isPresent() && !stack.get().isEmpty() && amount > 0) {
					tooltip.add(GTElementHelper.smallFluid(JadeFluidObject.of(stack.get().getFluid())))
					val text: Component = Component.literal(" ")
						.append(Component.literal(FormattingUtil.formatBuckets(amount)))
						.withStyle(ChatFormatting.DARK_PURPLE)
						.append(Component.literal(" ").withStyle(ChatFormatting.WHITE))
						.append(stack.get().getHoverName().copy().withStyle(ChatFormatting.DARK_AQUA))
					tooltip.append(text)
				}
			}
		}
	}
}
