package com.modularmc.gtpm.config;

/** 指定世界画面中参与泛光的像素来源。 */
public enum BloomSource {

    DISABLED,
    ALL_VISIBLE,
    EXTRA_EMISSIVE,
    COMBINED;

    public boolean visible() {
        return this == ALL_VISIBLE || this == COMBINED;
    }

    public boolean extra() {
        return this == EXTRA_EMISSIVE || this == COMBINED;
    }
}
