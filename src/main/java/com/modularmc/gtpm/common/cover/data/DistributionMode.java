package com.modularmc.gtpm.common.cover.data;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.SelectableEnum;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

public enum DistributionMode implements SelectableEnum {

    @TransPrefix(valuePrefix = "cover.conveyor.distribution.round_robin_global")
    @VariantEnUS(id = "0", value = "Distribution Mode: §bRound Robin")
    @VariantZhCN(id = "0", value = "分配模式：§b轮询调度")
    @VariantEnUS(id = "1", value = "§7Splits items equally across connected inventories")
    @VariantZhCN(id = "1", value = "§7将物品平分至相连的物品存储空间。")
    ROUND_ROBIN_GLOBAL("round_robin_global"),
    @TransPrefix(valuePrefix = "cover.conveyor.distribution.round_robin_prio")
    @VariantEnUS(id = "0", value = "Distribution Mode: §bRound Robin with Restriction")
    @VariantZhCN(id = "0", value = "分配模式：§b轮询调度（低优先管道）")
    @VariantEnUS(id = "1", value = "§7Tries to split items equally across connected inventories.")
    @VariantZhCN(id = "1", value = "§7尝试将物品平分至相连的物品存储空间。")
    @VariantEnUS(id = "2",
                 value = "§7Will not send items down Restrictive item pipes unless no other paths are available.")
    @VariantZhCN(id = "2", value = "§7除非没有其他可用路径，否则不会发送物品至低优先物品管道。")
    ROUND_ROBIN_PRIO("round_robin_prio"),
    @TransPrefix(valuePrefix = "cover.conveyor.distribution.insert_first")
    @VariantEnUS(id = "0", value = "Distribution Mode: §bPriority")
    @VariantZhCN(id = "0", value = "分配模式：§b优先级")
    @VariantEnUS(id = "1", value = "§7Will insert into the first inventory with the highest priority it can find.")
    @VariantZhCN(id = "1", value = "§7将物品输入至所搜寻到的优先级最高的物品存储空间")
    @VariantEnUS(id = "2", value = "§7Restrictive item pipes lower the priority of a path.")
    @VariantZhCN(id = "2", value = "§7低优先物品管道会降低管道路径的优先级。")
    INSERT_FIRST("insert_first");

    public static final DistributionMode[] VALUES = values();
    private static final float OFFSET = 1.0f / VALUES.length;

    public final String localeName;

    DistributionMode(String localeName) {
        this.localeName = localeName;
    }

    @Override
    public String getTooltip() {
        return "cover.conveyor.distribution." + localeName;
    }

    @Override
    public IGuiTexture getIcon() {
        return GuiTextures.resource("gtpm:textures/gui/icon/distribution_mode/" + localeName + ".png");
    }
}
