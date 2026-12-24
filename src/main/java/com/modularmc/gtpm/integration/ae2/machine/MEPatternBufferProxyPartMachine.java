package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.data.GTDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

public class MEPatternBufferProxyPartMachine extends MEPatternPartMachine
                                             implements IDataStickInteractable {

    private ObjectList<RecipeHandlerList> ports = ObjectList.of();
    private @Nullable TickableSubscription resolveSubscription;

    @SaveField
    @Getter
    @SyncToClient
    private @Nullable BlockPos bufferPos;

    private @Nullable MEPatternBufferPartMachine buffer = null;

    public MEPatternBufferProxyPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) replaceResolvedBuffer(resolveBuffer());
    }

    @Override
    public void onUnload() {
        super.onUnload();
        unsubscribe(resolveSubscription);
        resolveSubscription = null;
        if (buffer != null) buffer.removeProxy(this);
        ports = ObjectList.of();
        buffer = null;
    }

    @Override
    public ObjectList<RecipeHandlerList> getRecipeHandlers() {
        return ports;
    }

    public void setBuffer(@Nullable BlockPos pos) {
        bufferPos = pos == null ? null : pos.immutable();
        replaceResolvedBuffer(resolveBuffer());
    }

    @Override
    public @Nullable MEPatternBufferPartMachine getBuffer() {
        var resolved = resolveBuffer();
        if (resolved != buffer) replaceResolvedBuffer(resolved);
        return buffer;
    }

    public boolean isLinkedTo(MEPatternBufferPartMachine source) {
        return buffer == source;
    }

    void bufferUnloaded(MEPatternBufferPartMachine source) {
        if (buffer == source) replaceResolvedBuffer(null);
    }

    private @Nullable MEPatternBufferPartMachine resolveBuffer() {
        var level = getLevel();
        if (level == null || bufferPos == null || !level.hasChunkAt(bufferPos)) return null;
        return MetaMachine.getMachine(level, bufferPos) instanceof MEPatternBufferPartMachine machine &&
                !machine.isRemoved() ? machine : null;
    }

    private void replaceResolvedBuffer(@Nullable MEPatternBufferPartMachine resolved) {
        if (buffer != resolved) {
            if (buffer != null) buffer.removeProxy(this);
            buffer = resolved;
            if (buffer != null) buffer.addProxy(this);
            if (!isRemote()) {
                ports = buffer == null ? ObjectList.of() : buffer.getInternalRecipeHandler().forProxy(this);
                refreshRecipePorts();
            }
        }
        // A linked buffer can load after its proxy. Never force a chunk load to resolve it.
        if (!isRemote() && bufferPos != null && resolved == null && !isRemoved()) {
            if (resolveSubscription == null) resolveSubscription = subscribeServerTick(this::retryLink);
        } else {
            unsubscribe(resolveSubscription);
            resolveSubscription = null;
        }
    }

    private void retryLink() {
        if (getOffsetTimer() % 20 == 0) getBuffer();
    }

    @Override
    public boolean canCreateUI(Player player, MachineUIHolder holder) {
        return getBuffer() != null;
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        setBuffer(null);
    }

    @Override
    public InteractionResult onDataStickUse(Player player, ItemStack dataStick) {
        BlockPos bufferPos = dataStick.get(GTDataComponents.DATA_COPY_POS);
        if (bufferPos != null) {
            setBuffer(bufferPos);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
