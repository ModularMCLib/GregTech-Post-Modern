package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.SelectableEnum;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import lombok.Getter;

/**
 * The capability can be input or output or both
 */
public enum IO implements SelectableEnum {

    @TransKey("gtpm.io.import")
    @EnUS("Import")
    @ZhCN("输入")
    IN("gtpm.io.import", "import"),
    @TransKey("gtpm.io.export")
    @EnUS("Export")
    @ZhCN("输出")
    OUT("gtpm.io.export", "export"),
    @TransKey("gtpm.io.both")
    @EnUS("Both")
    @ZhCN("同时")
    BOTH("gtpm.io.both", "both"),
    @TransKey("gtpm.io.none")
    @EnUS("None")
    @ZhCN("无")
    NONE("gtpm.io.none", "none");

    @Getter
    public final String tooltip;
    @Getter
    public final IGuiTexture icon;

    IO(String tooltip, String textureName) {
        this.tooltip = tooltip;
        this.icon = GuiTextures.resource("gtpm:textures/gui/icon/io_mode/" + textureName + ".png");
    }

    public boolean support(IO io) {
        if (io == this) return true;
        if (io == NONE) return false;
        return this == BOTH;
    }
}
