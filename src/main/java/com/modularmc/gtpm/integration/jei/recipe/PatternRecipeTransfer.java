package com.modularmc.gtpm.integration.jei.recipe;

import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu;
import com.modularmc.gtpm.api.gui.factory.UIRegistry;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.integration.xei.RecipeIdTransferTarget;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** Transfers a GT recipe ID to a pattern editor without asking JEI to fill machine inventories. */
public record PatternRecipeTransfer(RecipeType<GTRecipeDefinition> type, IRecipeTransferHandlerHelper helper)
        implements IRecipeTransferHandler<ModularUIContainerMenu, GTRecipeDefinition> {

    @Override
    public Class<? extends ModularUIContainerMenu> getContainerClass() {
        return GTMachineUIContainerMenu.class;
    }

    @Override
    public Optional<MenuType<ModularUIContainerMenu>> getMenuType() {
        return Optional.of(UIRegistry.MENU.get());
    }

    @Override
    public RecipeType<GTRecipeDefinition> getRecipeType() {
        return type;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(ModularUIContainerMenu menu, GTRecipeDefinition recipe,
                                                         IRecipeSlotsView slots, Player player, boolean maxTransfer,
                                                         boolean doTransfer) {
        var target = RecipeIdTransferTarget.find(menu.modularUI.ui.rootElement);
        if (target == null || recipe.id == null || !target.acceptsTransfer()) return helper.createInternalError();
        if (doTransfer && !target.transfer(recipe.id)) return helper.createInternalError();
        return null;
    }
}
