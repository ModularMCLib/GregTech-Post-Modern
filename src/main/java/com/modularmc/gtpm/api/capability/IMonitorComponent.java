package com.modularmc.gtpm.api.capability;

import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import org.jetbrains.annotations.Nullable;

public interface IMonitorComponent {

    default boolean isMonitor() {
        return false;
    }

    IGuiTexture getComponentIcon();

    BlockPos getBlockPos();

    default @Nullable ResourceHandler<ItemResource> getDataItems() {
        return null;
    }
}
