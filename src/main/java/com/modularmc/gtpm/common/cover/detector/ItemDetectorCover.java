package com.modularmc.gtpm.common.cover.detector;

import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.cover.CoverDefinition;
import com.modularmc.gtpm.data.recipe.CustomTags;
import com.modularmc.gtpm.utils.GTTransferUtils;

import com.modularmc.mmclutils.utils.RedstoneUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.items.IItemHandler;

import org.jetbrains.annotations.Nullable;

@TransPrefix(valuePrefix = "gtpm.cover.item_detector")
@VariantEnUS(id = "message_item_storage_inverted", value = "Monitoring Inverted Item Storage")
@VariantZhCN(id = "message_item_storage_inverted", value = "正在以反相模式监控物品存储")
@VariantEnUS(id = "message_item_storage_normal", value = "Monitoring Normal Item Storage")
@VariantZhCN(id = "message_item_storage_normal", value = "正在以普通模式监控物品存储")
public class ItemDetectorCover extends DetectorCover {

    public ItemDetectorCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide) {
        super(definition, coverHolder, attachedSide);
    }

    @Override
    public boolean canAttach() {
        return super.canAttach() && getItemHandler() != null;
    }

    @Override
    protected void update() {
        if (this.coverHolder.getOffsetTimer() % 20 != 0)
            return;

        IItemHandler handler = getItemHandler();
        if (handler == null)
            return;

        int storedItems = 0;
        int itemCapacity = handler.getSlots() * handler.getSlotLimit(0);

        if (itemCapacity == 0)
            return;

        for (int i = 0; i < handler.getSlots(); i++) {
            if (handler.getStackInSlot(i).is(CustomTags.SKIP_ITEM_DETECTOR)) continue;
            storedItems += handler.getStackInSlot(i).getCount();
        }

        setRedstoneSignalOutput(RedstoneUtils.computeRedstoneValue(storedItems, itemCapacity, isInverted()));
    }

    @Nullable
    protected IItemHandler getItemHandler() {
        return GTTransferUtils.getItemHandler(coverHolder.getLevel(), coverHolder.getBlockPos(), attachedSide)
                .orElse(null);
    }
}
