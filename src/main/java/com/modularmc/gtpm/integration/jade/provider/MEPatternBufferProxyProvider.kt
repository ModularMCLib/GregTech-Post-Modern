package com.modularmc.gtpm.integration.jade.provider

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.client.util.TooltipHelper
import com.modularmc.gtpm.integration.ae2.machine.MEPatternBufferProxyPartMachine

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.ChatFormatting
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.entity.BlockEntity

import snownee.jade.api.BlockAccessor
import snownee.jade.api.ITooltip
import snownee.jade.api.config.IPluginConfig

@TransPrefix(valuePrefix = "gtpm.top")
@VariantEnUS("buffer_bound_pos", "Bound To - X: %s, Y: %s, Z: %s")
@VariantZhCN("buffer_bound_pos", "已绑定至 - X：%s；Y：%s；Z：%s")
@VariantEnUS("buffer_not_bound", "Buffer Not Currently Bound")
@VariantZhCN("buffer_not_bound", "尚未绑定总成")
open class MEPatternBufferProxyProvider : MachineInfoProvider<CompoundTag>(ServerData, CompoundTag::class.java) {
	object ServerData : MachineInfoProvider.Data<MEPatternBufferProxyPartMachine, CompoundTag>(
		GTPM.id("me_pattern_buffer_proxy"),
		MEPatternBufferProxyPartMachine::class.java,
	) {
		override fun write(proxy: MEPatternBufferProxyPartMachine): CompoundTag {
			val data = CompoundTag()
			if (!proxy.isFormed()) {
				data.putBoolean("formed", false)
				return data
			}
			data.putBoolean("formed", true)
			val buffer = proxy.buffer
			if (buffer == null) {
				data.putBoolean("bound", false)
				return data
			}
			data.putBoolean("bound", true)

			val pos = buffer.getBlockPos()
			data.putIntArray("pos", intArrayOf(pos.getX(), pos.getY(), pos.getZ()))
			MEPatternBufferProvider.ServerData.writeBufferTag(data, buffer)
			return data
		}
	}

	override fun addTooltip(data: CompoundTag, tooltip: ITooltip, player: Player, block: BlockAccessor, blockEntity: BlockEntity, config: IPluginConfig) {
		if (!data.getBooleanOr("formed", false)) return
		if (!data.getBooleanOr("bound", false)) {
			tooltip.add(Component.translatable("gtpm.top.buffer_not_bound").withStyle(ChatFormatting.RED))
			return
		}

		val pos = data.getIntArray("pos").orElse(null) ?: return
		if (pos.size != 3) return
		tooltip.add(
			Component.translatable("gtpm.top.buffer_bound_pos", pos[0], pos[1], pos[2])
				.withStyle(TooltipHelper.RAINBOW_HSL_SLOW),
		)

		MEPatternBufferProvider.readBufferTag(tooltip, data)
	}
}
