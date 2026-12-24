package com.modularmc.gtpm.integration.emi.recipe;

import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.integration.xei.GTXEIHelper;
import com.modularmc.gtpm.integration.xei.GTXEIIngredientRoleAdapter;
import com.modularmc.gtpm.integration.xei.RecipeIdTransferTarget;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;

import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.Slot;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;

import java.util.List;

public class GTEmiRecipeHandler implements StandardRecipeHandler<ModularUIContainerMenu> {

    @Override
    public List<Slot> getInputSources(ModularUIContainerMenu handler) {
        return handler.slots.stream()
                .filter(slot -> isRecipeInput(handler, slot) || isPlayerSlot(handler, slot))
                .toList();
    }

    @Override
    public List<Slot> getCraftingSlots(ModularUIContainerMenu handler) {
        return handler.slots.stream()
                .filter(slot -> isRecipeInput(handler, slot))
                .toList();
    }

    @Override
    public boolean supportsRecipe(EmiRecipe recipe) {
        return recipe instanceof GTEmiRecipe;
    }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<ModularUIContainerMenu> context) {
        var target = RecipeIdTransferTarget.find(context.getScreenHandler().modularUI.ui.rootElement);
        if (target != null) return recipe.getId() != null && target.acceptsTransfer();
        return StandardRecipeHandler.super.canCraft(recipe, context);
    }

    @Override
    public boolean craft(EmiRecipe recipe, EmiCraftContext<ModularUIContainerMenu> context) {
        var target = RecipeIdTransferTarget.find(context.getScreenHandler().modularUI.ui.rootElement);
        if (target == null) return StandardRecipeHandler.super.craft(recipe, context);
        var id = recipe.getId();
        if (id == null || !target.transfer(id)) return false;
        Minecraft.getInstance().setScreen(context.getScreen());
        return true;
    }

    private boolean isRecipeInput(ModularUIContainerMenu handler, Slot slot) {
        GTItemSlotElement itemSlot = getGTItemSlot(handler, slot);
        return itemSlot != null &&
                GTXEIHelper.isInput(GTXEIIngredientRoleAdapter.fromIngredientIO(itemSlot.getIngredientIO()));
    }

    private boolean isPlayerSlot(ModularUIContainerMenu handler, Slot slot) {
        if (slot.container == handler.inventory) {
            return true;
        }
        ItemSlot itemSlot = handler.asModularUIHolderMenu().getItemSlot(slot);
        return itemSlot != null && itemSlot.getSlotStyle().isPlayerSlot();
    }

    private GTItemSlotElement getGTItemSlot(ModularUIContainerMenu handler, Slot slot) {
        ItemSlot itemSlot = handler.asModularUIHolderMenu().getItemSlot(slot);
        return itemSlot instanceof GTItemSlotElement gtItemSlot ? gtItemSlot : null;
    }
}
