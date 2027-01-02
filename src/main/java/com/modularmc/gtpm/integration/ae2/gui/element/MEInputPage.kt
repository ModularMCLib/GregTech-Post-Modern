package com.modularmc.gtpm.integration.ae2.gui.element

import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.element.GTLongInputElement
import com.modularmc.gtpm.api.gui.element.GTPhantomItemSlotElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.core.mixins.FluidStackAccessor
import com.modularmc.gtpm.integration.ae2.machine.MENormalInputPartMachine
import com.modularmc.gtpm.integration.ae2.machine.MEStockingTagInputPartMachine
import com.modularmc.gtpm.utils.FormattingUtil

import com.modularmc.mmclutils.utils.MathUtils
import com.modularmc.mmclutils.utils.NumberUtils
import com.modularmc.registrate.localization.annotation.TransPrefix
import com.modularmc.registrate.localization.annotation.VariantEnUS
import com.modularmc.registrate.localization.annotation.VariantZhCN

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidType
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.fluid.FluidUtil

import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import appeng.api.stacks.GenericStack
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import org.lwjgl.glfw.GLFW

/** 上排显示标记，下排显示实际库存。编辑器只操作选中的标记。 */
@TransPrefix(valuePrefix = "gtpm.gui.me_input")
@VariantEnUS("edit_amount", "Middle-click to set the amount")
@VariantZhCN("edit_amount", "中键设置数量")
@VariantEnUS("edit_tag", "Middle-click to choose a tag")
@VariantZhCN("edit_tag", "中键选择标签")
@VariantEnUS("choose_tag", "Click to include, Shift-click to exclude")
@VariantZhCN("choose_tag", "点击允许，Shift + 点击排除")
class MEInputPage(private val machine: MENormalInputPartMachine, private val shell: FancyMachineUIWidget) : UIElement() {
	private val player = shell.openingPlayer
	private val manualBackground = GuiTextures.group(if (machine.isFluid()) GuiTextures.FLUID_SLOT else GuiTextures.SLOT, GuiTextures.CONFIG_ARROW)
	private val autoPullBackground = GuiTextures.group(GuiTextures.SLOT_DARK, GuiTextures.CONFIG_ARROW_DARK)
	private val configBackground get() = if (machine.isAutoPull()) autoPullBackground else manualBackground

	init {
		UITemplate.setBounds(this, 0, 0, machine.getPageWidth(), machine.getPageHeight())
		style { it.backgroundTexture(GuiTextures.BACKGROUND_INVERSE) }
		addChild(object : GTLabelElement(3, 0, 144, 10) {
			override fun screenTick() {
				setValue(Component.translatable(if (machine.isOnline()) "gtpm.gui.me_network.online" else "gtpm.gui.me_network.offline"))
				super.screenTick()
			}
		})
		val columns = machine.size() / 2
		repeat(machine.size()) { index ->
			val x = 3 + index % columns * 18
			val y = 10 + index / columns * 38
			addChild(if (machine.isFluid()) FluidConfigSlot(index, x, y) else ItemConfigSlot(index, x, y))
		}
	}

	private fun editorFor(index: Int, key: AEKey, automatic: Boolean): UIElement = object : UIElement() {
		override fun screenTick() {
			if (machine.isRemoved || machine.isAutoPull() != automatic || machine.slot(index).getConfig()?.what() != key) {
				shell.closeLocalEditor(this)
				return
			}
			super.screenTick()
		}
	}

	private fun edit(index: Int) {
		val config = machine.slot(index).getConfig() ?: return
		if (machine.isStocking() || machine.isAutoPull()) return
		val request = machine.canRequestCrafting()
		val editor = editorFor(index, config.what(), false)
		val title = Component.translatable("gtpm.gui.config_slot.amount")
		if (machine.isFluid()) title.append(" (mB)")
		val width = machine.getPageWidth()
		editor.addChild(
			GTLongInputElement((width - 128) / 2, 4, 128, 17, {
				machine.slot(index).getConfig()?.amount() ?: 1L
			}) { requestAmount(index, config, it) }.setMin(1).useMachineInset().setFieldTooltip(title),
		)
		if (request) {
			editor.addChild(object : GTLabelElement(6, 27, width - 12, 12) {
				override fun screenTick() {
					val slot = machine.slot(index)
					val held = slot.getStock()?.takeIf { it.what() == config.what() }?.amount() ?: 0L
					val need = ((slot.getConfig()?.amount() ?: 0L) - held).coerceAtLeast(0L)
					setValue(
						Component.translatable(
							if (machine.requesting(index)) "gtpm.gui.me_request.crafting" else "gtpm.gui.me_request.remaining",
							held,
							need,
						),
					)
					super.screenTick()
				}
			})
		}
		shell.openLocalEditor(title, width, if (request) 43 else 25, editor)
	}

	private fun tags(key: AEKey) = when (key) {
		is AEItemKey -> BuiltInRegistries.ITEM.wrapAsHolder(key.item).tags().map { it.location() }
		is AEFluidKey -> BuiltInRegistries.FLUID.wrapAsHolder(key.fluid).tags().map { it.location() }
		else -> error("Unexpected ME input key type: ${key.javaClass.name}")
	}

	private fun showTags(index: Int, event: UIEvent) {
		if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || machine !is MEStockingTagInputPartMachine) return
		val key = machine.slot(index).getConfig()?.what() ?: return
		val tags = tags(key).map { it.toString() }.sorted().collect(ObjectArrayList.toList())
		if (tags.isEmpty) return
		val editor = editorFor(index, key, true)
		val width = machine.getPageWidth()
		val visible = minOf(3, tags.size)
		var top = 0
		repeat(visible) { row ->
			editor.addChild(object : GTButtonElement(6, 3 + row * 19, width - 12, 18, GuiTextures.BUTTON, { click ->
				machine.rpcToServer("configureTag", click.isShiftDown, tags[top + row])
				shell.closeLocalEditor(editor)
			}) {
				private var shownIndex = -1

				init {
					refreshTag()
				}

				private fun refreshTag() {
					val selected = top + row
					if (shownIndex != selected) {
						shownIndex = selected
						val tag = Component.literal("#" + tags[selected])
						setText(tag)
						val action = Component.translatable("gtpm.gui.me_input.choose_tag")
						if (tags.size > visible) {
							style.tooltips(tag, action, MEPatternSlotEditor.label("scroll"))
						} else {
							style.tooltips(tag, action)
						}
					}
				}

				override fun screenTick() {
					refreshTag()
					super.screenTick()
				}
			})
		}
		editor.addEventListener(UIEvents.MOUSE_WHEEL, { wheel ->
			top = (top + if (wheel.deltaY > 0) -1 else 1).coerceIn(0, tags.size - visible)
			wheel.consume()
		}, true)
		shell.openLocalEditor(Component.translatable("gtpm.gui.me_tag.filter"), width, visible * 19 + 5, editor)
		event.consume()
	}

	private fun requestAmount(index: Int, config: GenericStack, amount: Long) {
		if (amount < 1 || machine.isStocking() || machine.isAutoPull()) return
		machine.setMEConfigAmount(index, config.what(), amount)
		machine.rpcToServer("setMEConfigAmount", index, config.what(), amount)
	}

	private inline fun configClick(index: Int, event: UIEvent, clear: () -> Unit, mark: () -> Boolean) {
		if (!machine.isRemote) return
		if (machine.isAutoPull()) {
			showTags(index, event)
			return
		}
		when (event.button) {
			GLFW.GLFW_MOUSE_BUTTON_RIGHT -> clear()
			GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> if (machine.isStocking()) return else edit(index)
			GLFW.GLFW_MOUSE_BUTTON_LEFT -> if (!mark()) return
			else -> return
		}
		event.consume()
	}

	private fun configWheel(index: Int, event: UIEvent) {
		if (!machine.isRemote || machine.isStocking() || machine.isAutoPull() || event.deltaY == 0f) return
		val config = machine.slot(index).getConfig() ?: return
		val current = config.amount()
		val amount = when {
			event.deltaY < 0 -> (if (event.isCtrlDown) current / 2 else current - 1).coerceAtLeast(1L)
			event.isCtrlDown -> MathUtils.saturatedMultiplyNonNegative(current, 2L)
			else -> MathUtils.saturatedAddNonNegative(current, 1L)
		}
		if (amount != current) requestAmount(index, config, amount)
		event.consume()
	}

	private fun appendConfigTooltips(index: Int, lines: MutableList<in Component>) {
		lines.add(Component.translatable("gtpm.gui.config_slot"))
		val config = machine.slot(index).getConfig()
		if (machine.isAutoPull()) {
			lines.add(Component.translatable("gtpm.gui.config_slot.auto_pull_managed"))
			if (machine is MEStockingTagInputPartMachine && config != null && tags(config.what()).findAny().isPresent) {
				lines.add(Component.translatable("gtpm.gui.me_input.edit_tag"))
			}
			return
		}
		lines.add(Component.translatable(if (machine.isStocking()) "gtpm.gui.config_slot.set_only" else "gtpm.gui.config_slot.set"))
		if (!machine.isStocking() && config != null) {
			val amount = NumberUtils.formatGrouped(config.amount())
			lines.add(Component.literal(if (machine.isFluid()) "$amount mB" else amount))
			lines.add(Component.translatable("gtpm.gui.me_input.edit_amount"))
			lines.add(Component.translatable("gtpm.gui.config_slot.scroll"))
		}
		lines.add(Component.translatable("gtpm.gui.config_slot.remove"))
	}

	private fun amountLabel(y: Int, text: () -> Component) = object : GTLabelElement(1, y, 16, 10, text()) {
		override fun screenTick() {
			setValue(text())
			super.screenTick()
		}
	}.apply {
		setTextColor(-1).setTextShadow(true).setTextAlignHorizontal(Horizontal.RIGHT).setTextAlignVertical(Vertical.BOTTOM).setFontSize(4.5f)
		setAllowHitTest(false)
	}

	// AE amounts are long. The native stacks below are only used for the slot icons.
	private fun UIElement.addAmounts(index: Int) {
		val kind = if (machine.isFluid()) "fluid" else "item"
		fun formatted(stack: GenericStack?): Component {
			val amount = stack?.amount() ?: return Component.empty()
			val text = if (machine.isFluid()) {
				FormattingUtil.formatNumberReadable(amount.toDouble(), true, FormattingUtil.DECIMAL_FORMAT_0F, "B")
			} else {
				FormattingUtil.formatNumberReadable(amount)
			}
			return Component.literal(text)
		}
		addChildren(
			amountLabel(7) { formatted(machine.slot(index).getConfig()) }.apply {
				setId("me_${kind}_config_amount_$index")
				setVisible(!machine.isStocking())
			},
			amountLabel(25) { formatted(machine.slot(index).getStock()) }.setId("me_${kind}_stock_amount_$index"),
		)
	}

	inner class ItemConfigSlot(val index: Int, x: Int, y: Int) : UIElement() {
		private val configElement = ConfigItemElement()
		private val stockElement = StockItemElement()

		init {
			UITemplate.setBounds(this, x, y, 18, 36)
			place(configElement, 0, 0, 18, 18) { setId("me_item_config_$index") }
			place(stockElement, 0, 18, 18, 18) { setId("me_item_stock_$index") }
			addAmounts(index)
		}

		fun getConfigElement(): GTPhantomItemSlotElement = configElement

		fun getStockElement(): GTItemSlotElement = stockElement

		private fun displayItem(stack: GenericStack?): ItemStack = stack?.let { (it.what() as AEItemKey).toStack(1) } ?: ItemStack.EMPTY

		private fun sendSetConfig(item: ItemStack) {
			if (!machine.isRemote || machine.isAutoPull()) return
			machine.slot(index).setConfig(if (item.isEmpty) null else GenericStack(AEItemKey.of(item), item.count.toLong()))
			machine.rpcToServer("setMEItemConfig", index, item)
		}

		private inner class ConfigItemElement : GTPhantomItemSlotElement() {
			init {
				setItemSupplier { displayItem(machine.slot(index).getConfig()) }
				setItemConsumer(::sendSetConfig)
				setMaxStackSizeSupplier { Int.MAX_VALUE }
				setCanPutItems(false).setCanTakeItems(false)
				setOnAddedTooltips { _, lines -> appendConfigTooltips(index, lines) }
				addEventListener(UIEvents.MOUSE_DOWN) { event ->
					configClick(index, event, { sendSetConfig(ItemStack.EMPTY) }) {
						val carried = player.containerMenu.carried
						if (carried.isEmpty) {
							false
						} else {
							sendSetConfig(carried)
							true
						}
					}
				}
				addEventListener(UIEvents.MOUSE_WHEEL) { configWheel(index, it) }
				refresh()
			}

			override fun canAcceptGhostItem(stack: ItemStack): Boolean = !machine.isAutoPull() && super.canAcceptGhostItem(stack)

			private fun refresh() {
				setBackgroundTexture(configBackground)
				setItem(displayItem(machine.slot(index).getConfig()), false)
			}

			override fun screenTick() {
				refresh()
				super.screenTick()
			}

			override fun onHoverTooltips(event: UIEvent) {
				if (value.isEmpty) {
					val lines = ObjectArrayList<Any>(5)
					appendConfigTooltips(index, lines)
					event.hoverTooltips = HoverTooltips(lines, null, null, null, null)
				} else {
					super.onHoverTooltips(event)
				}
			}
		}

		private inner class StockItemElement : GTItemSlotElement() {
			init {
				setBackgroundTexture(GuiTextures.SLOT_DARK).setCanPutItems(false).setCanTakeItems(false)
				setOnAddedTooltips { _, lines ->
					machine.slot(index).getStock()?.let { lines.add(Component.literal(NumberUtils.formatGrouped(it.amount()))) }
				}
				addEventListener(UIEvents.MOUSE_DOWN) { event ->
					val stock = machine.slot(index).getStock()
					if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT && stock != null && machine.isRemote &&
						!machine.isStocking() && player.containerMenu.carried.isEmpty
					) {
						machine.rpcToServer("pickupMEItemConfigStock", index, (stock.what() as AEItemKey).toStack(1))
						event.consume()
					}
				}
				setItem(displayItem(machine.slot(index).getStock()), false)
			}

			override fun screenTick() {
				setItem(displayItem(machine.slot(index).getStock()), false)
				super.screenTick()
			}
		}
	}

	inner class FluidConfigSlot(val index: Int, x: Int, y: Int) : UIElement() {
		private val configElement = ConfigFluidElement()
		private val stockElement = StockFluidElement()

		init {
			UITemplate.setBounds(this, x, y, 18, 36)
			place(configElement, 0, 0, 18, 18) { setId("me_fluid_config_$index") }
			place(stockElement, 0, 18, 18, 18) { setId("me_fluid_stock_$index") }
			addAmounts(index)
		}

		fun getConfigElement(): GTFluidSlotElement = configElement

		fun getStockElement(): GTFluidSlotElement = stockElement

		private fun displayFluid(stack: GenericStack?): FluidStack = stack?.let { (it.what() as AEFluidKey).toStack(FluidType.BUCKET_VOLUME) } ?: FluidStack.EMPTY

		private fun sendSetConfig(fluid: FluidStack) {
			if (!machine.isRemote || machine.isAutoPull()) return
			val value = normalizeGhostFluid(fluid)
			machine.slot(index).setConfig(if (value.isEmpty) null else GenericStack(AEFluidKey.of(value), value.amount.toLong()))
			machine.rpcToServer("setMEFluidConfig", index, value)
		}

		private fun normalizeGhostFluid(fluid: FluidStack): FluidStack {
			if (fluid === FluidStack.EMPTY) return FluidStack.EMPTY
			val withAccessor: Any = fluid
			val rawFluid = (withAccessor as FluidStackAccessor).rawFluid?.value() ?: return FluidStack.EMPTY
			if (rawFluid === Fluids.EMPTY) return FluidStack.EMPTY
			if (fluid.amount > 0) return fluid.copy()
			return FluidStack(rawFluid, FluidType.BUCKET_VOLUME).apply { applyComponents(fluid.components) }
		}

		private inner class ConfigFluidElement : GTFluidSlotElement() {
			init {
				setAllowClickFilled(false).setAllowClickDrained(false)
				setOnAddedTooltips { _, lines -> appendConfigTooltips(index, lines) }
				addEventListener(UIEvents.MOUSE_DOWN) { event ->
					configClick(index, event, { sendSetConfig(FluidStack.EMPTY) }) {
						val fluid = FluidUtil.getFirstStackContained(player.containerMenu.carried)
						if (fluid.isEmpty) {
							false
						} else {
							sendSetConfig(fluid)
							true
						}
					}
				}
				addEventListener(UIEvents.MOUSE_WHEEL) { configWheel(index, it) }
				xeiPhantom()
				refresh()
			}

			override fun canAcceptGhostFluid(fluid: FluidStack): Boolean = !machine.isAutoPull() && super.canAcceptGhostFluid(fluid)

			override fun setFluid(fluid: FluidStack): ConfigFluidElement = apply { sendSetConfig(fluid) }

			private fun refresh() {
				setBackgroundTexture(configBackground)
				super.setFluid(displayFluid(machine.slot(index).getConfig()))
			}

			override fun screenTick() {
				refresh()
				super.screenTick()
			}
		}

		private inner class StockFluidElement : GTFluidSlotElement() {
			init {
				setBackgroundTexture(GuiTextures.SLOT_DARK).setAllowClickFilled(false).setAllowClickDrained(false)
				setOnAddedTooltips { _, lines ->
					machine.slot(index).getStock()?.let { lines.add(Component.literal(NumberUtils.formatGrouped(it.amount()) + " mB")) }
				}
				addEventListener(UIEvents.MOUSE_DOWN) { event ->
					if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !machine.isStocking() && machine.isRemote &&
						machine.slot(index).getStock() != null && ItemAccess.forPlayerCursor(player, player.containerMenu).getCapability(Capabilities.Fluid.ITEM) != null
					) {
						machine.rpcToServer("clickFluidHatchSlot", index, event.isShiftDown)
						event.consume()
					}
				}
				fluid = displayFluid(machine.slot(index).getStock())
			}

			override fun screenTick() {
				fluid = displayFluid(machine.slot(index).getStock())
				super.screenTick()
			}
		}
	}
}
