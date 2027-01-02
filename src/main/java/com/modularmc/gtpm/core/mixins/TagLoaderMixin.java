package com.modularmc.gtpm.core.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.modularmc.gtpm.core.MixinHelpers;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;

@Mixin(value = TagLoader.class, priority = 500)
public class TagLoaderMixin {

    @ModifyExpressionValue(method = "loadPendingTags",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/tags/TagLoader;load(Lnet/minecraft/server/packs/resources/ResourceManager;)Ljava/util/Map;"))
    private static <T> Map<Identifier, List<TagLoader.EntryWithSource>> gtpm$addDynamicTags(
            Map<Identifier, List<TagLoader.EntryWithSource>> entries, ResourceManager manager, Registry<T> registry) {
        MixinHelpers.generateGTDynamicTags(entries, registry);
        return entries;
    }
}
