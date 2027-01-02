package com.modularmc.gtpm.core.util.extensions;

import net.minecraft.client.resources.model.geometry.BakedQuad;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** 记录烘焙前的贴图槽名，使共用同一精灵的机器表面仍能被独立替换。烘焙后只读。 */
@NullMarked
public interface BakedQuadExt {

    /** 仅对客户端已应用 BakedQuadMixin 的原版面取得扩展。 */
    static BakedQuadExt of(BakedQuad quad) {
        return (BakedQuadExt) (Object) quad;
    }

    /** 由立方体面的烘焙回调在发布前写入原始材质引用，保留可选的 # 前缀。 */
    void gtpm$setTextureKey(String key);

    /** 读取当前面的原始槽名。非立方体或手工创建的面没有槽名。 */
    @Nullable String gtpm$getTextureKey();
}
