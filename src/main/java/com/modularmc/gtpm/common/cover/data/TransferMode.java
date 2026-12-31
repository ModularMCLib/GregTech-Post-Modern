package com.modularmc.gtpm.common.cover.data;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.SelectableEnum;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.modularmc.registrate.localization.annotation.EnumEnUS;
import com.modularmc.registrate.localization.annotation.EnumZhCN;
import com.modularmc.registrate.localization.annotation.TransPrefix;

import lombok.Getter;

@TransPrefix(namePrefix = "cover.robotic_arm.transfer_mode")
public enum TransferMode implements SelectableEnum {

    @EnumEnUS("Transfer Any")
    @EnumZhCN("任意传输")
    TRANSFER_ANY("cover.robotic_arm.transfer_mode.transfer_any", "transfer_any", 1),
    @EnumEnUS("Supply Exact")
    @EnumZhCN("精确补给")
    TRANSFER_EXACT("cover.robotic_arm.transfer_mode.transfer_exact", "transfer_exact", 1024),
    @EnumEnUS("Keep Exact")
    @EnumZhCN("保持补给")
    KEEP_EXACT("cover.robotic_arm.transfer_mode.keep_exact", "keep_exact", 1024);

    @Getter
    public final String tooltip;
    @Getter
    public final IGuiTexture icon;
    public final int maxStackSize;

    TransferMode(String tooltip, String textureName, int maxStackSize) {
        this.tooltip = tooltip;
        this.maxStackSize = maxStackSize;
        this.icon = GuiTextures.resource("gtpm:textures/gui/icon/transfer_mode/" + textureName + ".png");
    }
}
