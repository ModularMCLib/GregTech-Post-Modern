package com.modularmc.gtpm.core.mixins.client;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.data.pack.event.RegisterDynamicResourcesEvent;

import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.neoforged.fml.ModLoader;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在共享重载数据的准备阶段注册动态资源，保证后续的图集拼接和模型发现读取同一轮资源。 */
@Mixin(AtlasManager.class)
public abstract class AtlasManagerMixin {

    @Inject(method = "prepareSharedState", at = @At("HEAD"))
    private void gtpm$registerDynamicResources(CallbackInfo ci) {
        if (ModLoader.hasErrors()) {
            GTPM.LOGGER.warn("GregTech Model loading CANCELLED because loading errors have been encountered");
            return;
        }
        long startTime = System.currentTimeMillis();
        ModLoader.postEventWrapContainerInModOrder(new RegisterDynamicResourcesEvent());
        GTPM.LOGGER.info("GregTech Model loading took {}ms", System.currentTimeMillis() - startTime);
    }
}
