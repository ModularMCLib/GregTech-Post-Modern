package com.modularmc.gtpm.common.cover.detector;

import com.google.common.math.LongMath;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.cover.CoverDefinition;
import com.modularmc.gtpm.data.recipe.CustomTags;
import com.modularmc.gtpm.utils.GTTransferUtils;

import com.modularmc.mmclutils.utils.RedstoneUtils;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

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

        ResourceHandler<ItemResource> handler = getItemHandler();
        if (handler == null)
            return;

        long storedItems = 0;
        long itemCapacity = 0;
        for (int i = 0; i < handler.size(); i++) {
            var resource = handler.getResource(i);
            itemCapacity = LongMath.saturatedAdd(itemCapacity, handler.getCapacityAsLong(i, resource));
            if (!resource.is(CustomTags.SKIP_ITEM_DETECTOR)) {
                storedItems = LongMath.saturatedAdd(storedItems, handler.getAmountAsLong(i));
            }
        }
        if (itemCapacity == 0) return;

        setRedstoneSignalOutput(RedstoneUtils.computeRedstoneValue(storedItems, itemCapacity, isInverted()));
    }

    @Nullable
    protected ResourceHandler<ItemResource> getItemHandler() {
        return GTTransferUtils.getItemHandler(coverHolder.getLevel(), coverHolder.getBlockPos(), attachedSide)
                .orElse(null);
    }
}
