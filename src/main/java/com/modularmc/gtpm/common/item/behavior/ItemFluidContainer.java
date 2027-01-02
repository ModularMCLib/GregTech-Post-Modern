package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.api.item.component.IRecipeRemainder;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import org.jspecify.annotations.Nullable;

@TransKey("metaitem.generic.fluid_container.tooltip")
@EnUS("%d/%dL %s")
@ZhCN("%d/%dL %s")
@TransPrefix(valuePrefix = "fluid_cell")
@VariantEnUS(id = "empty", value = "Empty")
@VariantZhCN(id = "empty", value = "空")
public class ItemFluidContainer implements IRecipeRemainder {

    @Override
    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance input) {
        var slot = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, IRecipeRemainder.copyOne(input)));
        var cell = ItemAccess.forHandlerIndexStrict(slot, 0);
        var handler = cell.getCapability(Capabilities.Fluid.ITEM);
        try (var transaction = Transaction.openRoot()) {
            var drained = ResourceHandlerUtil.extractFirst(handler, fluid -> true, FluidType.BUCKET_VOLUME, transaction);
            if (drained == null || drained.amount() != FluidType.BUCKET_VOLUME) return null;
            transaction.commit();
        }
        return cell.getResource().isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(cell.getResource().toStack());
    }
}
