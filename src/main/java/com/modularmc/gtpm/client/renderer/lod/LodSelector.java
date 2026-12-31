package com.modularmc.gtpm.client.renderer.lod;

import org.jspecify.annotations.Nullable;

/** 各档的进入和退出半径以屏幕像素为单位。历史档位由当前视图的对象实例持有。 */
public record LodSelector(float fullEnter, float fullExit, float reducedEnter, float reducedExit,
                          float shellEnter, float shellExit) {

    public enum Level {
        FULL,
        REDUCED,
        SHELL,
        CULLED
    }

    /** 首次可见时按进入阈值选档。视角突变时允许一帧跨越多个档位。 */
    public Level select(float pixels, @Nullable Level previous) {
        if (pixels >= (previous == Level.FULL ? fullExit : fullEnter)) return Level.FULL;
        boolean detailed = previous == Level.FULL || previous == Level.REDUCED;
        if (pixels >= (detailed ? reducedExit : reducedEnter)) return Level.REDUCED;
        boolean visible = detailed || previous == Level.SHELL;
        return pixels >= (visible ? shellExit : shellEnter) ? Level.SHELL : Level.CULLED;
    }
}
