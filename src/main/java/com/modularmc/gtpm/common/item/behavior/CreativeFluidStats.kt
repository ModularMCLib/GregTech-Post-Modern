package com.modularmc.gtpm.common.item.behavior

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLongInputElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTPhantomFluidSlotElement
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolder
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.api.item.component.IAddInformation
import com.modularmc.gtpm.api.item.component.IComponentCapability
import com.modularmc.gtpm.api.item.component.IItemComponent
import com.modularmc.gtpm.api.item.component.IItemUIFactory
import com.modularmc.gtpm.api.misc.forge.CreativeFluidHandlerItemStack
import com.modularmc.gtpm.api.misc.forge.VoidFluidHandlerItemStack
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder
import com.modularmc.gtpm.api.sync_system.managed.SyncItem
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod
import com.modularmc.gtpm.common.data.GTDataComponents

import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidType
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.transfer.fluid.FluidResource

import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical

@TransPrefix(valuePrefix = "item.gtpm.creative_fluid_cell")
class CreativeFluidStats private constructor(stack: ItemStack, registries: RegistryAccess) :
	ItemSyncHolder(stack, registries),
	IItemComponent,
	IComponentCapability,
	IAddInformation,
	IItemUIFactory,
	SyncItem {
	@field:VariantEnUS("tooltip.3", "Enabled Accurate output(%1\$d mB)")
	@field:VariantZhCN("tooltip.3", "已启用精确输出(%1\$d mB)")
	@field:VariantEnUS("gui.button.1", "Enable Accurate output")
	@field:VariantZhCN("gui.button.1", "启用精确输出")
	@field:VariantEnUS("gui.button.2", "Disable Accurate output")
	@field:VariantZhCN("gui.button.2", "禁用精确输出")
	@field:VariantEnUS("gui.accurate", "Accurate Output")
	@field:VariantZhCN("gui.accurate", "精确输出")
	@SaveField
	@SyncBoth
	private var accurate = false

	@field:VariantEnUS("gui.capacity", "Output Amount (mB)")
	@field:VariantZhCN("gui.capacity", "精确输出量（mB）")
	@SaveField
	@SyncBoth
	private var capacity = FluidType.BUCKET_VOLUME.toLong()

	@field:VariantEnUS("tooltip.1", "§2Fluid Stored: §f%s")
	@field:VariantZhCN("tooltip.1", "§2内部流体：§f%1\$s")
	@field:VariantEnUS("tooltip.2", "Right click to open GUI to set fluid.")
	@field:VariantZhCN("tooltip.2", "右键打开设置窗口来指定流体。")
	@SyncToClient
	private var fluid: FluidStack = getStored(stack)

	constructor() : this(ItemStack.EMPTY, RegistryAccess.EMPTY)

	override fun createSyncHolder(stack: ItemStack, registries: RegistryAccess): ItemSyncHolder = CreativeFluidStats(stack, registries)

	@ServerFieldNormalizer(fieldName = ["capacity"])
	private fun normalizeCapacity(value: Long): Long = maxOf(1L, value)

	@RPCMethod
	fun setCreativeCellFluid(fluid: FluidStack) {
		val normalized = if (fluid.isEmpty) FluidStack.EMPTY else fluid.copyWithAmount(FluidType.BUCKET_VOLUME)
		this.fluid = normalized
		if (normalized.isEmpty) {
			stack.remove(GTDataComponents.FLUID_CONTENT)
			accurate = false
		} else {
			stack.set(GTDataComponents.FLUID_CONTENT, SimpleFluidContent.copyOf(normalized))
		}
		getSyncDataHolder().markClientSyncFieldDirty("fluid")
		saveToStack()
	}

	override fun attachCapabilities(event: RegisterCapabilitiesEvent, item: Item) {
		event.registerItem(Capabilities.Fluid.ITEM, { stack, _ ->
			val state = readState(stack, RegistryAccess.EMPTY)
			val cap = if (state.accurate) state.capacity else Long.MAX_VALUE
			val stored = getStored(stack)
			if (stored.isEmpty) {
				VoidFluidHandlerItemStack(cap)
			} else {
				CreativeFluidHandlerItemStack(FluidResource.of(stored), cap)
			}
		}, item)
	}

	override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, tooltipComponents: MutableList<Component>, isAdvanced: TooltipFlag) {
		val stored = getStored(stack)
		if (!stored.isEmpty) {
			tooltipComponents.add(Component.translatable(TOOLTIP_FLUID_STORED, stored.hoverName))
			val registries = context.registries() as? RegistryAccess ?: RegistryAccess.EMPTY
			val state = readState(stack, registries)
			if (state.accurate) {
				tooltipComponents.add(Component.translatable(TOOLTIP_ACCURATE_OUTPUT, state.capacity))
			}
		} else {
			tooltipComponents.add(Component.translatable(TOOLTIP_SET_FLUID))
		}
	}

	override fun canCreateUI(holder: HeldItemUIHolder, entityPlayer: Player): Boolean = !entityPlayer.isSpectator && holder.syncHolder === this

	override fun isUIStillValid(holder: HeldItemUIHolder, entityPlayer: Player): Boolean = !entityPlayer.isSpectator && holder.isHoldingOpenedStack

	override fun createUI(holder: HeldItemUIHolder, entityPlayer: Player): UI {
		val root = UIElement()
		UITemplate.setBounds(root, 0, 0, 176, 148)
		root.style { it.backgroundTexture(GuiTextures.BACKGROUND) }

		val fluidSlot = object : GTPhantomFluidSlotElement(
			{ fluid },
			{ selected ->
				val normalized = if (selected.isEmpty) FluidStack.EMPTY else selected.copyWithAmount(FluidType.BUCKET_VOLUME)
				setCreativeCellFluid(normalized)
				if (entityPlayer.level().isClientSide) {
					rpcToServer("setCreativeCellFluid", normalized)
				}
			},
			{ FluidType.BUCKET_VOLUME },
		) {
			override fun screenTick() {
				refreshFromSupplier()
				setShowAmount(false)
				super.screenTick()
			}
		}.enableCursorInput()
		fluidSlot.setBackgroundTexture(GuiTextures.FLUID_SLOT)
		fluidSlot.setShowAmount(false)
		UITemplate.setBounds(fluidSlot, 7, 7, 18, 18)
		root.addChild(fluidSlot)

		val fluidLabel = GTLabelElement(29, 7, 46, 18, "gtpm.creative.tank.fluid", true)
			.usePaletteTextColor()
			.setTextShadow(false)
			.setTextAlignHorizontal(Horizontal.LEFT)
			.setTextAlignVertical(Vertical.CENTER)
		root.addChild(fluidLabel)

		val accurateButton = object : GTButtonElement(79, 7, 90, 18) {
			private var shown = accurate

			private fun refreshVisual() {
				setButtonIcon(IGuiTexture.EMPTY, shown)
				setText(Component.translatable(GUI_ACCURATE_LABEL))
				style.tooltips(Component.translatable(if (shown) GUI_DISABLE_ACCURATE else GUI_ENABLE_ACCURATE))
			}

			override fun screenTick() {
				if (shown != accurate) {
					shown = accurate
					refreshVisual()
				}
				super.screenTick()
			}
		}
		accurateButton.layout.paddingAll(0f)
		accurateButton.setButtonIcon(IGuiTexture.EMPTY, accurate)
		accurateButton.setText(Component.translatable(GUI_ACCURATE_LABEL))
		accurateButton.style.tooltips(Component.translatable(if (accurate) GUI_DISABLE_ACCURATE else GUI_ENABLE_ACCURATE))
		accurateButton.setOnClick { accurate = !accurate }
		root.addChild(accurateButton)

		val capacityLabel = GTLabelElement(7, 30, 162, 10, GUI_CAPACITY_LABEL, true)
			.usePaletteTextColor()
			.setTextShadow(false)
			.setTextAlignHorizontal(Horizontal.LEFT)
			.setTextAlignVertical(Vertical.CENTER)
		root.addChild(capacityLabel)

		val capacityInput = GTLongInputElement(7, 42, 162, 18, { capacity }, { capacity = it })
			.setMin(1L)
		root.addChild(capacityInput)

		root.addChild(UITemplate.bindPlayerInventory(entityPlayer.inventory, GuiTextures.SLOT, 7, 66, true))
		return UI.of(root)
	}

	companion object {
		private const val PREFIX = "item.gtpm.creative_fluid_cell"
		const val TOOLTIP_FLUID_STORED = "$PREFIX.tooltip.1"
		const val TOOLTIP_SET_FLUID = "$PREFIX.tooltip.2"
		const val TOOLTIP_ACCURATE_OUTPUT = "$PREFIX.tooltip.3"
		const val GUI_ENABLE_ACCURATE = "$PREFIX.gui.button.1"
		const val GUI_DISABLE_ACCURATE = "$PREFIX.gui.button.2"
		const val GUI_ACCURATE_LABEL = "$PREFIX.gui.accurate"
		const val GUI_CAPACITY_LABEL = "$PREFIX.gui.capacity"

		private fun readState(stack: ItemStack, registries: RegistryAccess): CreativeFluidStats = CreativeFluidStats(stack, registries).apply { loadFromStack() }

		private fun getStored(stack: ItemStack): FluidStack = if (stack.isEmpty) FluidStack.EMPTY else stack.get(GTDataComponents.FLUID_CONTENT)?.copy() ?: FluidStack.EMPTY
	}
}
