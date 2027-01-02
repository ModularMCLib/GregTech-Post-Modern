package com.modularmc.gtpm.common.fluid.potion;

import com.modularmc.gtpm.data.recipe.CustomTags;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.ItemAccessResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

import org.jspecify.annotations.NullMarked;

import static com.modularmc.gtpm.common.fluid.potion.PotionFluidHelper.BOTTLE_AMOUNT;

/** A bottle is either empty or contains exactly one potion. ItemAccess applies the swap transactionally. */
@NullMarked
public final class PotionItemFluidHandler extends ItemAccessResourceHandler<FluidResource> {

    public PotionItemFluidHandler(ItemAccess access) {
        super(access, 1);
    }

    @Override
    protected FluidResource getResourceFrom(ItemResource item, int index) {
        if (!(item.getItem() instanceof PotionItem)) return FluidResource.EMPTY;
        return FluidResource.of(PotionFluidHelper.getFluidFromPotionItem(item, BOTTLE_AMOUNT));
    }

    @Override
    protected int getAmountFrom(ItemResource item, int index) {
        return item.getItem() instanceof PotionItem &&
                !item.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).equals(PotionContents.EMPTY) ?
                BOTTLE_AMOUNT : 0;
    }

    @Override
    protected int getCapacity(int index, FluidResource resource) {
        return BOTTLE_AMOUNT;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return itemAccess.getResource().is(Items.GLASS_BOTTLE) &&
                resource.test(fluid -> fluid.is(CustomTags.POTION_FLUIDS));
    }

    @Override
    protected ItemResource update(ItemResource item, int index, FluidResource resource, int amount) {
        if (amount == 0) {
            return ItemResource.of(Items.GLASS_BOTTLE, item.getComponentsPatch()).without(DataComponents.POTION_CONTENTS);
        }
        if (amount != BOTTLE_AMOUNT) return ItemResource.EMPTY;
        var contents = resource.get(DataComponents.POTION_CONTENTS);
        if (contents == null && resource.getFluid() == Fluids.WATER) contents = new PotionContents(Potions.WATER);
        if (contents == null || contents.equals(PotionContents.EMPTY)) return ItemResource.EMPTY;
        return ItemResource.of(Items.POTION, item.getComponentsPatch()).with(DataComponents.POTION_CONTENTS, contents);
    }
}
