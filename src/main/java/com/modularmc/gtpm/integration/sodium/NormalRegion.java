package com.modularmc.gtpm.integration.sodium;

import org.jspecify.annotations.NullMarked;

/** 由渲染线程随区域维护透明网格的归属，单独更新排序索引时保留原标记。 */
@NullMarked
public interface NormalRegion {

    /** 上传或移除区段网格时，按区域内的区段编号更新标记。 */
    void gtpm$setNormalSection(int section, boolean present);

    /** 绘制前判断是否需要带法线的透明程序，普通区域继续使用 Sodium 原程序。 */
    boolean gtpm$hasNormalSections();
}
