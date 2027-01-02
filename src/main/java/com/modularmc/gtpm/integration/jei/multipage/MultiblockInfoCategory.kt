package com.modularmc.gtpm.integration.jei.multipage

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.widget.PatternPreviewWidget
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard.Resolution
import com.modularmc.gtpm.api.registry.GTRegistries
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.GAP
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.STEP
import com.modularmc.gtpm.common.data.machines.GTMultiMachines
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry
import com.modularmc.gtpm.integration.xei.multiblock.MultiblockInfo
import com.modularmc.gtpm.integration.xei.multiblock.RecipeViewport

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.ScreenPosition
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack

import com.lowdragmc.lowdraglib2.integration.xei.jei.ModularUIJEIWidget
import com.lowdragmc.lowdraglib2.integration.xei.jei.ModularUIRecipeCategory
import com.lowdragmc.lowdraglib2.integration.xei.jei.handler.JEIRecipeSlotHandler
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectImmutableList
import it.unimi.dsi.fastutil.objects.ObjectList
import mezz.jei.api.constants.VanillaTypes
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder
import mezz.jei.api.gui.drawable.IDrawable
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget
import mezz.jei.api.helpers.IJeiHelpers
import mezz.jei.api.ingredients.ITypedIngredient
import mezz.jei.api.recipe.IFocusGroup
import mezz.jei.api.recipe.RecipeIngredientRole
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin
import mezz.jei.api.recipe.types.IRecipeType

import java.util.Optional

class MultiblockInfoCategory(helpers: IJeiHelpers) :
	ModularUIRecipeCategory<MultiblockInfo>(PatternPreviewWidget::createModularUI),
	ISimpleRecipeManagerPlugin<MultiblockInfo> {
	private val machineIcon = helpers.guiHelper.createDrawableItemStack(GTMultiMachines.ELECTRIC_BLAST_FURNACE.asStack())
	private val recipes: ObjectList<MultiblockInfo> = GTRegistries.MACHINES.stream()
		.filter { it is MultiblockMachineDefinition && it.isRenderXEIPreview }
		.map { MultiblockInfo(it as MultiblockMachineDefinition) }
		.collect(ObjectImmutableList.toList())
	private val outputs = index { recipe -> recipe.outputs.mapTo(ObjectArrayList()) { MaterialKey.of(it) } }
	private var inputs: Resolution<Object2ObjectMap<MaterialKey, ObjectList<MultiblockInfo>>>? = null

	override fun getIdentifier(recipe: MultiblockInfo): Identifier = recipe.definition.id

	override fun getRecipeType() = RECIPE_TYPE

	override fun getIcon(): IDrawable = machineIcon

	override fun getWidth() = RecipeViewport.width

	override fun getHeight() = RecipeViewport.height

	override fun getTitle(): Component = Component.translatable("gtpm.jei.multiblock_info")

	override fun setRecipe(builder: IRecipeLayoutBuilder, recipe: MultiblockInfo, focuses: IFocusGroup) {
		// JEI also calls this from its history writer. Never touch the live UI on that thread.
		val output = builder.addSlot(RecipeIngredientRole.OUTPUT).addItemStacks(recipe.outputs)
		if (!Minecraft.getInstance().isSameThread) return
		output.setPosition(width - STEP, GAP)
		val screen = getUIForRecipe(recipe)
		// Reinitializing for an ordinary lookup would discard the popup and pending edits.
		if (screen.isRemoved || screen.screenWidth != width || screen.screenHeight != height) screen.init(width, height)
		super.setRecipe(builder, recipe, focuses)
	}

	override fun createRecipeExtras(builder: IRecipeExtrasBuilder, recipe: MultiblockInfo, focuses: IFocusGroup) {
		val screen = getUIForRecipe(recipe)
		(screen.ui.rootElement as PatternPreviewWidget).reset()
		val viewport = RecipeViewport(screen)
		val widget = object : ModularUIJEIWidget(screen) {
			override fun getLocalToWorld() = viewport.inverse()

			override fun getWorldMouse(mouseX: Float, mouseY: Float) = viewport.position(mouseX, mouseY)

			override fun getWorldMouseNormal(mouseX: Float, mouseY: Float) = viewport.direction(mouseX, mouseY)

			override fun drawWidget(graphics: GuiGraphicsExtractor, mouseX: Double, mouseY: Double) {
				viewport.draw(graphics, mouseX.toFloat(), mouseY.toFloat(), Minecraft.getInstance().deltaTracker.getGameTimeDeltaPartialTick(false))
			}
		}
		builder.addWidget(widget)
		builder.addGuiEventListener(widget)
		for (binding in JEIRecipeSlotHandler.collectBindings(screen)) {
			val slot = builder.recipeSlots.findSlotByName(binding.name()).orElse(null) ?: continue
			binding.slotUpdater()?.bind(slot)
			val hover = object : ISlottedRecipeWidget {
				override fun getSlotUnderMouse(mouseX: Double, mouseY: Double): Optional<RecipeSlotUnderMouse> {
					if (!binding.isInteractive) return Optional.empty()
					val mouse = viewport.position(mouseX.toFloat(), mouseY.toFloat())
					if (!binding.element().isMouseOverElement(mouse.x, mouse.y)) return Optional.empty()
					return Optional.of(RecipeSlotUnderMouse(slot, 0, 0))
				}

				override fun getPosition(): ScreenPosition = ModularUIJEIWidget.ZERO
			}
			builder.addSlottedWidget(hover, ObjectList.of(slot))
		}
	}

	private inline fun index(keys: (MultiblockInfo) -> ObjectList<MaterialKey>): Object2ObjectMap<MaterialKey, ObjectList<MultiblockInfo>> {
		val result = Object2ObjectLinkedOpenHashMap<MaterialKey, ObjectList<MultiblockInfo>>()
		for (recipe in recipes) {
			for (key in keys(recipe)) result.getOrPut(key) { ObjectArrayList() }.add(recipe)
		}
		result.replaceAll { _, items -> ObjectImmutableList(items) }
		return result
	}

	private fun inputRecipes(stack: ItemStack): ObjectList<MultiblockInfo> {
		val cached = inputs?.takeIf { it.generation == StructurePatternRegistry.generation() }
		val current = cached ?: PatternGenerationGuard.resolve(StructurePatternRegistry::generation) {
			index { it.potentialInputs }
		}.also { inputs = it }
		return current.value.getOrDefault(MaterialKey.of(stack), ObjectList.of())
	}

	override fun isHandledInput(input: ITypedIngredient<*>): Boolean = input.getIngredient(VanillaTypes.ITEM_STACK).map { inputRecipes(it).isNotEmpty() }.orElse(false)

	override fun isHandledOutput(output: ITypedIngredient<*>): Boolean = getRecipesForOutput(output).isNotEmpty()

	override fun getRecipesForInput(input: ITypedIngredient<*>): ObjectList<MultiblockInfo> {
		val stack = input.getIngredient(VanillaTypes.ITEM_STACK).orElse(null) ?: return ObjectList.of()
		return inputRecipes(stack).stream().filter { recipe ->
			recipe.materials.any { material -> material.candidates().any { ItemStack.isSameItemSameComponents(it, stack) } }
		}.collect(ObjectImmutableList.toList())
	}

	override fun getRecipesForOutput(output: ITypedIngredient<*>): ObjectList<MultiblockInfo> {
		val stack = output.getIngredient(VanillaTypes.ITEM_STACK).orElse(null) ?: return ObjectList.of()
		return outputs.getOrDefault(MaterialKey.of(stack), ObjectList.of())
	}

	override fun getAllRecipes() = recipes

	companion object {
		@JvmField
		val RECIPE_TYPE = IRecipeType.create(GTPM.id("multiblock_info"), MultiblockInfo::class.java)
	}
}
