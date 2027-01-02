package com.modularmc.gtpm.core.mixins;

import com.modularmc.gtpm.api.item.IGTTool;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    // REPAIRABLE describes item sets. GT additionally checks the damage and the materials on both stacks.
    @ModifyReturnValue(method = "isValidRepairItem", at = @At("RETURN"))
    private boolean gtpm$canRepairTool(boolean original, ItemStack addition) {
        ItemStack input = (ItemStack) (Object) this;
        return input.getItem() instanceof IGTTool tool ? tool.definition$isValidRepairItem(input, addition) : original;
    }
}
