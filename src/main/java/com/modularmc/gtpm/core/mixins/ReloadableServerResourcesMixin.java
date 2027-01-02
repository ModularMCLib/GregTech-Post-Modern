package com.modularmc.gtpm.core.mixins;

import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.core.MixinHelpers;
import com.modularmc.gtpm.data.loot.DungeonLootLoader;
import com.modularmc.gtpm.data.pack.GTDynamicDataPack;

import net.minecraft.commands.Commands;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.flag.FeatureFlagSet;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(value = ReloadableServerResources.class, priority = 2000)
public abstract class ReloadableServerResourcesMixin {

    @Inject(method = "loadResources", at = @At("HEAD"))
    private static void gtpm$generateLoot(ResourceManager resourceManager, LayeredRegistryAccess<RegistryLayer> access,
                                   List<Registry.PendingTags<?>> updatedTags, FeatureFlagSet featureFlags,
                                   Commands.CommandSelection commands, PermissionSet functionPermissions,
                                   Executor backgroundExecutor, Executor gameExecutor,
                                   CallbackInfoReturnable<CompletableFuture<ReloadableServerResources>> cir) {
        RegistryAccess.Frozen frozen = access.compositeAccess();
        GTRegistries.updateFrozenRegistry(frozen);

        // Loot is decoded before item components are bound. Only use item holders at this stage.
        GTDynamicDataPack.find(resourceManager).ifPresent(pack -> {
            pack.beginGeneration();
            MixinHelpers.generateGTDynamicLoot(pack::addGeneratedLootTable, frozen);
        });
        // Initialize dungeon loot additions
        DungeonLootLoader.init();
    }
}
