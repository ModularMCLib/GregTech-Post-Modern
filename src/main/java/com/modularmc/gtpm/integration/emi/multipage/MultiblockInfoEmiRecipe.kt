package com.modularmc.gtpm.integration.emi.multipage

import com.modularmc.gtpm.api.gui.widget.PatternPreviewWidget
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard.Resolution
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.GAP
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.STEP
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry
import com.modularmc.gtpm.integration.xei.multiblock.MultiblockInfo
import com.modularmc.gtpm.integration.xei.multiblock.RecipeViewport

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.resources.ResourceLocation

import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventDispatcher
import com.lowdragmc.lowdraglib2.integration.xei.emi.EMIUIEvents
import com.lowdragmc.lowdraglib2.integration.xei.emi.ModularUIEMIRecipe
import com.lowdragmc.lowdraglib2.integration.xei.emi.ModularUIEMIWidget
import com.lowdragmc.lowdraglib2.integration.xei.emi.handler.EMIRecipeWidgetHandler
import dev.emi.emi.api.recipe.EmiRecipeCategory
import dev.emi.emi.api.stack.EmiIngredient
import dev.emi.emi.api.stack.EmiStack
import dev.emi.emi.api.widget.SlotWidget
import dev.emi.emi.api.widget.WidgetHolder
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList

class MultiblockInfoEmiRecipe(definition: MultiblockMachineDefinition) : ModularUIEMIRecipe({ recipe -> PatternPreviewWidget.createModularUI((recipe as MultiblockInfoEmiRecipe).info) }) {
	private val info = MultiblockInfo(definition)

	@Volatile
	private var indexed: Resolution<IndexedIngredients>? = null

	override fun addWidgets(widgets: WidgetHolder) {
		val screen = modularUI
		screen.init(displayWidth, displayHeight)
		(screen.ui.rootElement as PatternPreviewWidget).reset()
		val viewport = RecipeViewport(screen)
		val widget = object : ModularUIEMIWidget(screen) {
			override fun getLocalToWorld() = viewport.inverse()

			override fun getWorldMouse(mouseX: Float, mouseY: Float) = viewport.position(mouseX, mouseY)

			override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
				viewport.draw(graphics, mouseX.toFloat(), mouseY.toFloat(), partialTick)
			}

			override fun mouseClicked(mouseX: Int, mouseY: Int, button: Int): Boolean {
				val mouse = getWorldMouse(mouseX.toFloat(), mouseY.toFloat())
				return screen.widget.mouseClicked(mouse.x.toDouble(), mouse.y.toDouble(), button)
			}
		}
		val slots = EMIRecipeWidgetHandler(widget::getLocalToWorld)
		val event = UIEvent.create(EMIUIEvents.RECIPE_WIDGET)
		event.target = screen.ui.rootElement
		event.customData = slots
		UIEventDispatcher.dispatchAllChildren(event)
		for (slot in slots.slots) {
			if (slot is SlotWidget) slot.recipeContext(this)
			widgets.add(slot)
		}
		widgets.add(widget)
		// EMI centers a 16px ingredient in an 18px slot even without its background.
		widgets.add(SlotWidget(EmiIngredient.of(outputs), displayWidth - STEP - 1, GAP - 1).recipeContext(this).drawBack(false))
	}

	override fun getCategory(): EmiRecipeCategory = MultiblockInfoEmiCategory.CATEGORY

	override fun getId(): ResourceLocation = info.definition.id.withPrefix("/")

	override fun getOutputs(): ObjectList<EmiStack> = ingredients().outputs

	override fun getInputs(): ObjectList<EmiIngredient> = ingredients().inputs

	override fun getCatalysts(): ObjectList<EmiIngredient> = ObjectList.of()

	override fun supportsRecipeTree(): Boolean = false

	override fun getDisplayWidth() = RecipeViewport.width

	override fun getDisplayHeight() = RecipeViewport.height

	// EMI requests input lookups again after baking. Publish both lists from one pattern generation.
	private fun ingredients(): IndexedIngredients {
		indexed?.takeIf { it.generation == StructurePatternRegistry.generation() }?.let { return it.value }
		val resolved = PatternGenerationGuard.resolve(StructurePatternRegistry::generation) {
			val inputs = info.potentialInputs.stream().map<EmiIngredient> { EmiStack.of(it.prototype()) }.collect(ObjectImmutableList.toList())
			val outputs = info.outputs.stream().map { EmiStack.of(it) }.collect(ObjectImmutableList.toList())
			IndexedIngredients(inputs, outputs)
		}
		indexed = resolved
		return resolved.value
	}

	private class IndexedIngredients(val inputs: ObjectList<EmiIngredient>, val outputs: ObjectList<EmiStack>)
}
