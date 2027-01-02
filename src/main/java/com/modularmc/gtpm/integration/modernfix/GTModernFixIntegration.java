package com.modularmc.gtpm.integration.modernfix;

import lombok.Getter;
import org.embeddedt.modernfix.api.entrypoint.ModernFixClientIntegration;
import org.jspecify.annotations.NullMarked;

/** ModernFix 在客户端初始化时通知是否延迟烘焙。启用后，方块模型在实际加载时接入连接纹理。 */
@NullMarked
public final class GTModernFixIntegration implements ModernFixClientIntegration {

    @Getter
    private static volatile boolean dynamicResourcesEnabled;

    @Override
    public void onDynamicResourcesStatusChange(boolean enabled) {
        dynamicResourcesEnabled = enabled;
    }
}
