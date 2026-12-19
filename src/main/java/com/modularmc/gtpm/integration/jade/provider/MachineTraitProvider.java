package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.trait.MachineTrait;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Shared identity and trait lookup for Jade tooltips on machine blocks. */
@NullMarked
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class MachineTraitProvider<T extends MachineTrait> implements IBlockComponentProvider {

    @Getter
    private final ResourceLocation uid;
    private final MachineTraitType<T> traitType;

    /** Client providers read the machine's synchronized trait directly. */
    protected final @Nullable T getTrait(BlockAccessor block) {
        return block.getBlockEntity() instanceof MetaMachine machine ? machine.getTrait(traitType) : null;
    }

    /** Only providers that need additional server state participate in Jade's data requests. */
    public abstract static class WithServerData<T extends MachineTrait, D extends Tag>
                                               extends MachineTraitProvider<T>
                                               implements IServerDataProvider<BlockAccessor> {

        private final String key;
        private final Class<D> dataType;

        protected WithServerData(ResourceLocation uid, MachineTraitType<T> type, Class<D> dataType) {
            super(uid, type);
            this.key = uid.toString();
            this.dataType = dataType;
        }

        @Override
        public final void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
            var entity = block.getBlockEntity();
            if (entity == null) return;
            var data = block.getServerData().get(key);
            if (dataType.isInstance(data)) {
                addTooltip(dataType.cast(data), tooltip, block.getPlayer(), block, entity, config);
            }
        }

        @Override
        public final void appendServerData(CompoundTag data, BlockAccessor block) {
            var trait = getTrait(block);
            if (trait != null) data.put(key, write(trait));
        }

        protected abstract D write(T trait);

        protected abstract void addTooltip(D data, ITooltip tooltip, Player player, BlockAccessor block,
                                           BlockEntity blockEntity, IPluginConfig config);
    }
}
