package com.modularmc.gtpm.config;

import org.jspecify.annotations.NullMarked;

/** 仅在 Iris 启用光影包时生效。关闭泛光来源始终优先于叠加策略。 */
@NullMarked
public enum IrisBloomPolicy {
    AUTO,
    NATIVE_ONLY,
    OVERLAY,
    DISABLED
}
