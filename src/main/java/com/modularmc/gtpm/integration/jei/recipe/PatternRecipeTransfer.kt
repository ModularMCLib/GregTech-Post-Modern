package com.modularmc.gtpm.integration.jei.recipe

import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu
import com.modularmc.gtpm.api.gui.factory.UIRegistry
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition
import com.modularmc.gtpm.integration.xei.RecipeIdTransferTarget

import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.MenuType

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu
import mezz.jei.api.gui.ingredient.IRecipeSlotsView
import mezz.jei.api.recipe.transfer.IRecipeTransferContext
import mezz.jei.api.recipe.transfer.IRecipeTransferError
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper
import mezz.jei.api.recipe.transfer.RecipeTransferResult
import mezz.jei.api.recipe.types.IRecipeType

import java.util.Optional

/** 把 GT 配方 ID 转移到样板编辑器，保持机器的库存槽不变。*/
@JvmRecord
data class PatternRecipeTransfer(val type: IRecipeType<GTRecipeDefinition>, val helper: IRecipeTransferHandlerHelper) : IRecipeTransferHandler<ModularUIContainerMenu, GTRecipeDefinition> {
	override fun getContainerClass(): Class<out ModularUIContainerMenu> = GTMachineUIContainerMenu::class.java

	override fun getMenuType(): Optional<MenuType<ModularUIContainerMenu>> = Optional.of(UIRegistry.MENU.get())

	override fun getRecipeType(): IRecipeType<GTRecipeDefinition> = type

	override fun transferRecipe(context: IRecipeTransferContext<GTRecipeDefinition, ModularUIContainerMenu>, doTransfer: Boolean): IRecipeTransferError? {
		val error = transfer(context.container, context.recipe, doTransfer)
		if (doTransfer) context.completeRecipeTransfer(if (error == null) RecipeTransferResult.SUCCESS else RecipeTransferResult.REJECTED)
		return error
	}

	@Deprecated("Required by JEI's legacy transfer contract. Use the transfer context overload.")
	override fun transferRecipe(menu: ModularUIContainerMenu, recipe: GTRecipeDefinition, slots: IRecipeSlotsView, player: Player, maxTransfer: Boolean, doTransfer: Boolean): IRecipeTransferError? = transfer(menu, recipe, doTransfer)

	private fun transfer(menu: ModularUIContainerMenu, recipe: GTRecipeDefinition, doTransfer: Boolean): IRecipeTransferError? {
		val target = RecipeIdTransferTarget.find(menu.modularUI.ui.rootElement) ?: return helper.createInternalError()
		val id = recipe.id ?: return helper.createInternalError()
		if (!target.acceptsTransfer() || (doTransfer && !target.transfer(id))) return helper.createInternalError()
		return null
	}
}
