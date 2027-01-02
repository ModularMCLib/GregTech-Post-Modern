package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Client display of the selected face, falling back to the unsided capability. */
public abstract class CapabilityBlockProvider implements IBlockComponentProvider {

    @Getter
    private final Identifier uid;

    protected CapabilityBlockProvider(Data<?> data) {
        this.uid = data.getUid();
    }

    protected abstract void addTooltip(CompoundTag capData, ITooltip tooltip, Player player, BlockAccessor block,
                                       BlockEntity blockEntity, IPluginConfig config);

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
        var be = block.getBlockEntity();
        if (be == null) return;

        var sides = block.getServerData().getCompoundOrEmpty(uid.toString());
        var capData = sides.getCompound(block.getSide().getName()).filter(tag -> !tag.isEmpty())
                .orElseGet(() -> sides.getCompoundOrEmpty("null"));

        addTooltip(capData, tooltip, block.getPlayer(), block, be, config);
    }

    protected float getProgress(long progress, long maxProgress) {
        return maxProgress == 0 ? 0 : (float) ((double) progress / maxProgress);
    }

    @RequiredArgsConstructor(access = AccessLevel.PROTECTED)
    public abstract static class Data<C> implements IServerDataProvider<BlockAccessor> {

        @Getter
        private final Identifier uid;

        @Nullable
        protected abstract C getCapability(Level level, BlockPos pos, @Nullable Direction side);

        protected abstract void write(CompoundTag data, C capability);

        protected boolean allowDisplaying(C capability) {
            return true;
        }

        @Override
        public final void appendServerData(CompoundTag data, BlockAccessor blockAccessor) {
            // use uid as key for capability data
            var capData = data.getCompoundOrEmpty(uid.toString());

            C capability = getCapability(blockAccessor.getLevel(), blockAccessor.getPosition(), null);
            if (capability != null && allowDisplaying(capability)) {
                var tag = new CompoundTag();
                write(tag, capability);
                capData.put("null", tag);
            }

            for (Direction value : GTUtil.DIRECTIONS) {
                capability = getCapability(blockAccessor.getLevel(), blockAccessor.getPosition(), value);
                if (capability != null && allowDisplaying(capability)) {
                    var tag = new CompoundTag();
                    write(tag, capability);
                    capData.put(value.getName(), tag);
                }
            }

            data.put(uid.toString(), capData);
        }
    }
}
