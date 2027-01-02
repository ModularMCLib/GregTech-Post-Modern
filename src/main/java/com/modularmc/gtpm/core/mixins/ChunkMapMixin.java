package com.modularmc.gtpm.core.mixins;

import com.modularmc.gtpm.api.sync_system.managed.ManagedSyncBlockEntity;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {

    @Shadow
    private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;

    // LevelEvent.Save fires after the write. Check once before the save loop, never in the per-tick save queue.
    @Inject(method = "saveAllChunks", at = @At("HEAD"))
    private void gtpm$checkStoredContents(boolean flush, CallbackInfo ci) {
        for (var holder : visibleChunkMap.values()) {
            if (!holder.wasAccessibleSinceLastSave()) continue;
            var current = holder.getLatestChunk();
            if (current instanceof ImposterProtoChunk proto) current = proto.getWrapped();
            if (current instanceof LevelChunk chunk) ManagedSyncBlockEntity.checkStoredContents(chunk);
        }
    }
}
