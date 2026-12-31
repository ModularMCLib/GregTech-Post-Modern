package com.modularmc.gtpm.client.renderer.machine;

import com.modularmc.gtpm.client.renderer.lod.LodSelector;

import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** 每台聚变反应堆独立持有。动画只随客户端游戏刻推进，裁剪、暂停和重复绘制均不改变淡出时长。 */
public final class FusionRingClientState {

    private static final int FADE_TICKS = 60;
    private static final LodSelector LOD = new LodSelector(120, 100, 14, 10, 5, 3);
    private LodSelector.@Nullable Level detail;
    private int remaining;
    @Getter
    private int color = -1;

    public void running(int recipeColor) {
        color = recipeColor;
        remaining = FADE_TICKS;
    }

    /** 停机后保留上一配方的颜色，淡出完成时由机器释放该状态。 */
    public boolean fadeOut() {
        return --remaining >= 0;
    }

    public float alpha(float partialTick) {
        return remaining == FADE_TICKS ? 1 : (remaining + 1 - partialTick) / FADE_TICKS;
    }

    public LodSelector.Level select(float radius) {
        detail = LOD.select(radius, detail);
        return detail;
    }
}
