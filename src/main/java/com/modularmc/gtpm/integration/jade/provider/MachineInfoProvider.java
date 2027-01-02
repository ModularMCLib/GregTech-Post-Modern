package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.api.machine.MetaMachine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Client tooltip for data produced by the matching machine's server provider. */
public abstract class MachineInfoProvider<D extends Tag> implements IBlockComponentProvider {

    @Getter
    private final Identifier uid;
    private final Class<D> dataType;

    protected MachineInfoProvider(Data<?, D> data, Class<D> dataType) {
        this.uid = data.getUid();
        this.dataType = dataType;
    }

    @Override
    public final void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
        var entity = block.getBlockEntity();
        var data = block.getServerData().get(uid.toString());
        if (entity != null && dataType.isInstance(data)) {
            addTooltip(dataType.cast(data), tooltip, block.getPlayer(), block, entity, config);
        }
    }

    protected abstract void addTooltip(D data, ITooltip tooltip, Player player, BlockAccessor block,
                                       BlockEntity blockEntity, IPluginConfig config);

    @RequiredArgsConstructor(access = AccessLevel.PROTECTED)
    public abstract static class Data<T extends MetaMachine, D extends Tag> implements IServerDataProvider<BlockAccessor> {

        @Getter
        private final Identifier uid;
        public final Class<T> machineType;

        @Override
        public final void appendServerData(CompoundTag data, BlockAccessor block) {
            var entity = block.getBlockEntity();
            if (machineType.isInstance(entity)) {
                data.put(uid.toString(), write(machineType.cast(entity)));
            }
        }

        protected abstract D write(T machine);
    }
}
