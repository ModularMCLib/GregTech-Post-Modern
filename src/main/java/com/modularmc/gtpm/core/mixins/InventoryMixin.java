package com.modularmc.gtpm.core.mixins;

import com.modularmc.gtpm.api.item.IGTTool;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Priority increased to override Industrial Upgrade, see gtm#3763
@Mixin(value = Inventory.class, priority = 1200)
public abstract class InventoryMixin {

    @WrapOperation(method = "findSlotMatchingCraftingIngredient",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean gtceu$ignoreGTToolNbt(ItemStack stack, ItemStack other, Operation<Boolean> original) {
        if (stack.getItem() instanceof IGTTool) {
            return ItemStack.isSameItem(stack, other);
        }
        return original.call(stack, other);
    }

    @WrapOperation(method = "findSlotMatchingCraftingIngredient",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Inventory;isUsableForCrafting(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean gtpm$allowUsedTools(ItemStack stack, Operation<Boolean> original) {
        return stack.getItem() instanceof IGTTool ? !stack.has(DataComponents.CUSTOM_NAME) : original.call(stack);
    }
}
