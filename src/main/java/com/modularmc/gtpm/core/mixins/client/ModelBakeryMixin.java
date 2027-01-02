package com.modularmc.gtpm.core.mixins.client;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.model.ctm.CTMBakedModel;
import com.modularmc.gtpm.integration.modernfix.GTModernFixIntegration;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** ModernFix 延迟求值原版烘焙函数，在结果进入其缓存前处理当前方块状态。 */
@Mixin(ModelBakery.class)
public abstract class ModelBakeryMixin {

    @ModifyExpressionValue(method = "lambda$bakeModels$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel$UnbakedRoot;bake(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/resources/model/ModelBaker;)Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;"))
    private static BlockStateModel gtpm$connectOnDemand(BlockStateModel model, @Local(argsOnly = true) BlockState state) {
        return GTPM.MODS.MODERNFIX.isLoaded() && GTModernFixIntegration.isDynamicResourcesEnabled() ?
                CTMBakedModel.connect(state, model) : model;
    }
}
