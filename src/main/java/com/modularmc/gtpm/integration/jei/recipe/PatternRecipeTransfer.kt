package com.modularmc.gtpm.integration.jei.recipe

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu
import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu
import com.modularmc.gtpm.api.gui.factory.UIRegistry
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition
import com.modularmc.gtpm.integration.xei.RecipeIdTransferTarget
import mezz.jei.api.gui.ingredient.IRecipeSlotsView
import mezz.jei.api.recipe.RecipeType
import mezz.jei.api.recipe.transfer.IRecipeTransferError
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.MenuType
import java.util.Optional

/** Transfers a GT recipe ID to a pattern editor without asking JEI to fill machine inventories.  */
@JvmRecord
data class PatternRecipeTransfer(val type: RecipeType<GTRecipeDefinition>, val helper: IRecipeTransferHandlerHelper) :
    IRecipeTransferHandler<ModularUIContainerMenu, GTRecipeDefinition> {
    override fun getContainerClass(): Class<out ModularUIContainerMenu> {
        return GTMachineUIContainerMenu::class.java
    }

    override fun getMenuType(): Optional<MenuType<ModularUIContainerMenu>> {
        return Optional.of(UIRegistry.MENU.get())
    }

    override fun getRecipeType(): RecipeType<GTRecipeDefinition> {
        return type
    }

    override fun transferRecipe(
        menu: ModularUIContainerMenu, recipe: GTRecipeDefinition,
        slots: IRecipeSlotsView, player: Player, maxTransfer: Boolean,
        doTransfer: Boolean
    ): IRecipeTransferError? {
        val target = RecipeIdTransferTarget.find(menu.modularUI.ui.rootElement) ?: return helper.createInternalError()
        val id = recipe.id ?: return helper.createInternalError()
        if (!target.acceptsTransfer() || (doTransfer && !target.transfer(id))) return helper.createInternalError()
        return null
    }
}
