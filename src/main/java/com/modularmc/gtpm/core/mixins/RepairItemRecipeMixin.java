package com.modularmc.gtpm.core.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.modularmc.gtpm.api.item.IGTTool;

import net.minecraft.core.NonNullList;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RepairItemRecipe.class)
public abstract class RepairItemRecipeMixin extends CustomRecipe {

    /**
     * It's a hack to prevent the tool from being returned
     *
     * @param container the input inventory
     */
    @Override
    public @NotNull NonNullList<ItemStack> getRemainingItems(@NotNull CraftingInput container) {
        var result = super.getRemainingItems(container);
        for (ItemStack stack : result) {
            if (stack.getItem() instanceof IGTTool) {
                stack.setCount(0);
            }
        }
        return result;
    }

    @ModifyReturnValue(method = "canCombine", at = @At("RETURN"))
    private static boolean gtpm$canCombine(boolean matches, ItemStack first, ItemStack second) {
        if (!matches || !(first.getItem() instanceof IGTTool tool)) return matches;
        return !tool.isElectric() && (first.isDamaged() || second.isDamaged());
    }

    @ModifyReturnValue(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;",
                       at = @At("RETURN"))
    private ItemStack gtpm$restoreToolComponents(ItemStack result) {
        if (!(result.getItem() instanceof IGTTool tool)) return result;
        var repaired = tool.get();
        var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(result);
        EnchantmentHelper.updateEnchantments(repaired, target -> {
            for (var enchantment : enchantments.keySet()) {
                if (enchantment.is(EnchantmentTags.CURSE)) target.upgrade(enchantment, enchantments.getLevel(enchantment));
            }
        });
        repaired.setDamageValue(result.getDamageValue());
        return repaired;
    }
}
