package com.modularmc.gtpm.integration.ae2.gui.element

import appeng.api.crafting.PatternDetailsHelper
import appeng.api.stacks.GenericStack
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTIntInputElement
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget
import com.modularmc.gtpm.api.gui.texture.IGuiTexture
import com.modularmc.gtpm.integration.ae2.machine.MEPatternConfigInputPartMachine
import com.modularmc.mmclutils.utils.MathUtils
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import org.lwjgl.glfw.GLFW

@TransVariants(
    keyPrefix = "gtpm.gui.me_supply",
    value = [Variant(
        id = "batch",
        source = "Batches",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "备料份数")]
    ), Variant(
        id = "gate",
        source = "Condition",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "备料条件")]
    ), Variant(
        id = "gate_0",
        source = "Always",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "持续备料")]
    ), Variant(
        id = "gate_1",
        source = "Below",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "低于目标")]
    ), Variant(
        id = "gate_2",
        source = "On request",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "按请求")]
    ), Variant(
        id = "craft",
        source = "Craft",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "请求合成")]
    ), Variant(
        id = "inputs",
        source = "Inputs",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "所需原料")]
    ), Variant(
        id = "batch_hint",
        source = "Number of recipe batches to keep supplied",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "按此份数准备样板原料")]
    ), Variant(
        id = "gate_0_hint",
        source = "Always supply the inputs. Click to change the condition.",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "持续备料。点击切换条件。")]
    ), Variant(
        id = "gate_1_hint",
        source = "Supply when the primary output is below the threshold. Click to change the condition.",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "主产物库存低于阈值时备料。点击切换条件。")]
    ), Variant(
        id = "gate_2_hint",
        source = "Supply while the ME network requests the primary output. Click to change the condition.",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "ME 网络请求主产物时备料。点击切换条件。")]
    ), Variant(
        id = "threshold_hint",
        source = "Primary output stock threshold in the ME network",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "ME 网络中的主产物库存阈值")]
    ), Variant(
        id = "request_on",
        source = "Request missing inputs: enabled",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "缺料时请求合成：已开启")]
    ), Variant(
        id = "request_off",
        source = "Request missing inputs: disabled",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "缺料时请求合成：已关闭")]
    )]
)
class MEPatternSupplyPage(
	private val machine: MEPatternConfigInputPartMachine,
	private val shell: FancyMachineUIWidget,
) : UIElement() {
	init {
		addChild(object : GTLabelElement(8, 14, 150, 10) {
			override fun screenTick() {
				setValue(Component.translatable(if (machine.isOnline()) "gtpm.gui.me_network.online" else "gtpm.gui.me_network.offline"))
				super.screenTick()
			}
		})
		repeat(MEPatternConfigInputPartMachine.GROUPS) { index ->
			val slot = AEPatternViewSlotElement(machine.getPatterns(), index, shell.getOpeningPlayer().level(), machine::patternChanged)
			place(slot, 8 + index * 18, 28, 18, 18) {
				getStyle().tooltips(MEPatternSlotEditor.label("edit"))
				addEventListener(UIEvents.MOUSE_DOWN, { event ->
					if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !machine.isRemote()) return@addEventListener
					shell.openLocalSubPage(Component.translatable("gtpm.gui.me_pattern.slot", index + 1), machine.getPageWidth(), 110, Group(index))
					event.consume()
				}, true)
			}
		}
	}

	private inner class Group(private val index: Int) : UIElement() {
		private val pattern = machine.getPatterns().getStackInSlot(index).copy()
		private var copies = machine.getBatches()[index]
		private var gate = machine.getGates()[index]
		private var threshold = machine.getThresholds()[index]
		private var request = machine.requestsCrafting(index)
		private val craftButton = GTButtonElement(124, 2, 48, 17, GuiTextures.BUTTON) {
			request = !request
			save()
		}.setText(label("craft"))
		private val gateButton = GTButtonElement(57, 23, 56, 17, GuiTextures.BUTTON) {
			gate = (gate + 1) % 3
			save()
		}
		private val limit = GTIntInputElement(115, 23, 57, 17, { threshold }) {
			threshold = it
			save()
		}.setMin(1).useMachineInset().setFieldTooltip(label("threshold_hint"))

		init {
			val batchHint = label("batch_hint")
			addChildren(
				craftButton,
				GTLabelElement(6, 6, 49, 10, label("batch")).apply { getStyle().tooltips(batchHint) },
				GTIntInputElement(57, 2, 65, 17, { copies }) { copies = it; save() }
					.setMin(1).useMachineInset().setFieldTooltip(batchHint),
				GTLabelElement(6, 27, 49, 10, label("gate")), gateButton, limit,
				GTLabelElement(6, 43, 54, 10, MEPatternSlotEditor.label("items")),
				GTLabelElement(62, 43, 54, 10, label("inputs")),
				GTLabelElement(118, 43, 54, 10, MEPatternSlotEditor.label("fluids")),
			)
			addIngredientPreviews()
			catalystSlots(machine.getCatalysts()[index], machine.getTanks()[index].getStorages(), 6, 118, 54) { slot, fluid, shift ->
				machine.rpcToServer("clickSupplyCatalyst", index, slot, fluid, shift)
			}
			refresh()
		}

		private fun addIngredientPreviews() {
			val details = PatternDetailsHelper.decodePattern(pattern, machine.getLevel()) ?: return
			var rowSlot = 0
			for (input in details.getInputs()) {
				val stack = input.getPossibleInputs().firstOrNull() ?: continue
				val perBatch = MathUtils.saturatedMultiplyNonNegative(stack.amount(), input.getMultiplier())
				place(GTItemSlotElement(), 62 + rowSlot % 3 * 18, 54 + rowSlot / 3 * 18, 18, 18) {
					setCanPutItems(false).setCanTakeItems(false).setBackgroundTexture(GuiTextures.SLOT)
					addEventListener(UIEvents.TICK) {
						val total = MathUtils.saturatedMultiplyNonNegative(perBatch, copies.toLong())
						setItem(GenericStack.wrapInItemStack(GenericStack(stack.what(), total)), false)
					}
				}
				if (++rowSlot == 9) break
			}
		}

		private fun save() {
			refresh()
			machine.rpcToServer("configureSupply", index, pattern, copies, gate, threshold, request)
		}

		private fun refresh() {
			gateButton.setText(label("gate_$gate"))
			gateButton.getStyle().tooltips(label("gate_${gate}_hint"))
			limit.setVisible(gate == 1)
			limit.setActive(gate == 1)
			craftButton.setButtonIcon(IGuiTexture.EMPTY, request)
			craftButton.getStyle().tooltips(label(if (request) "request_on" else "request_off"))
		}

		override fun screenTick() {
			if (machine.isRemoved || !ItemStack.isSameItemSameComponents(machine.getPatterns().getStackInSlot(index), pattern)) {
				shell.closeLocalSubPage(this)
				return
			}
			super.screenTick()
		}
	}

	private fun label(key: String): Component = Component.translatable("gtpm.gui.me_supply.$key")
}
