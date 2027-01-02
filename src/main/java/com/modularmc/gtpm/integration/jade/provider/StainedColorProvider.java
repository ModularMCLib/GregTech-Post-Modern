package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.blockentity.IPaintable;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@TransKey("gtpm.top.stained")
@EnUS("Colored: %s")
@ZhCN("颜色：%s")
public class StainedColorProvider implements IBlockComponentProvider {

    @Override
    public void appendTooltip(ITooltip iTooltip, BlockAccessor blockAccessor, IPluginConfig iPluginConfig) {
        int paintingColor = blockAccessor.getServerData().getIntOr("StainedColor", IPaintable.UNPAINTED_COLOR);
        if (paintingColor != IPaintable.UNPAINTED_COLOR) {
            iTooltip.add(Component.translatable("gtpm.top.stained", String.format("#%06X", paintingColor))
                    .withStyle(style -> style.withColor(paintingColor)));
        }
    }

    @Override
    public Identifier getUid() {
        return ServerData.UID;
    }

    public static final class ServerData implements IServerDataProvider<BlockAccessor> {

        private static final Identifier UID = GTPM.id("stained_color");

        @Override
        public Identifier getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag compoundTag, BlockAccessor blockAccessor) {
            if (blockAccessor.getBlockEntity() instanceof IPaintable paintable) {
                int paintingColor = paintable.isPainted() ? paintable.getPaintingColor() : IPaintable.UNPAINTED_COLOR;
                compoundTag.putInt("StainedColor", paintingColor);
            }
        }
    }
}
