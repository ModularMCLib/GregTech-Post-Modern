package com.modularmc.gtpm.common.cover.data;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.EnumEnUS;
import com.modularmc.registrate.localization.annotation.EnumZhCN;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.Direction;

import lombok.Getter;

@TransPrefix(namePrefix = "cover.machine_controller.mode")
public enum ControllerMode {

    @EnumEnUS("Control Machine")
    @EnumZhCN("控制目标：机器")
    MACHINE("cover.machine_controller.mode.machine", null),
    @EnumEnUS("Control Cover (Top)")
    @EnumZhCN("控制目标：覆盖板（顶面）")
    COVER_UP("cover.machine_controller.mode.cover_up", Direction.UP),
    @EnumEnUS("Control Cover (Bottom)")
    @EnumZhCN("控制目标：覆盖板（底面）")
    COVER_DOWN("cover.machine_controller.mode.cover_down", Direction.DOWN),
    @EnumEnUS("Control Cover (North)")
    @EnumZhCN("控制目标：覆盖板（北面）")
    COVER_NORTH("cover.machine_controller.mode.cover_north", Direction.NORTH),
    @EnumEnUS("Control Cover (East)")
    @EnumZhCN("控制目标：覆盖板（东面）")
    COVER_EAST("cover.machine_controller.mode.cover_east", Direction.EAST),
    @EnumEnUS("Control Cover (South)")
    @EnumZhCN("控制目标：覆盖板（南面）")
    COVER_SOUTH("cover.machine_controller.mode.cover_south", Direction.SOUTH),
    @EnumEnUS("Control Cover (West)")
    @EnumZhCN("控制目标：覆盖板（西面）")
    COVER_WEST("cover.machine_controller.mode.cover_west", Direction.WEST);

    @Getter
    public final String localeName;
    public final Direction side;

    ControllerMode(String localeName, Direction side) {
        this.localeName = localeName;
        this.side = side;
    }

    @TransKey(ControllerMode.nullLocaleName)
    @EnUS("Control Nothing")
    @ZhCN("控制目标：无")
    public static final String nullLocaleName = "cover.machine_controller.mode.null";
}
