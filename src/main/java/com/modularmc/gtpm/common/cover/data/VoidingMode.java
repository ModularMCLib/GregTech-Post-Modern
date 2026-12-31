package com.modularmc.gtpm.common.cover.data;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.SelectableEnum;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;

import com.modularmc.registrate.localization.annotation.EnumEnUS;
import com.modularmc.registrate.localization.annotation.EnumZhCN;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import lombok.Getter;

@TransPrefix(valuePrefix = "cover.voiding")
@VariantEnUS(id = "label.disabled", value = "Disabled")
@VariantZhCN(id = "label.disabled", value = "禁用")
@VariantEnUS(id = "label.enabled", value = "Enabled")
@VariantZhCN(id = "label.enabled", value = "启用")
@VariantEnUS(id = "message.disabled", value = "Voiding Cover Disabled")
@VariantZhCN(id = "message.disabled", value = "已禁用销毁覆盖板")
@VariantEnUS(id = "message.enabled", value = "Voiding Cover Enabled")
@VariantZhCN(id = "message.enabled", value = "已启用销毁覆盖板")
@VariantEnUS(id = "tooltip",
             value = "§cWARNING!§7 Setting this to \"Enabled\" means that fluids or items WILL be voided.")
@VariantZhCN(id = "tooltip", value = "§c警告！§7“启用”时所有流体和物品全部都会被销毁。")
@VariantEnUS(id = "voiding_mode.description.0", value = "§eVoid Matching§r will void anything matching the filter. ")
@VariantZhCN(id = "voiding_mode.description.0", value = "§e匹配销毁§r：匹配过滤规则即销毁。")
@VariantEnUS(id = "voiding_mode.description.1",
             value = "§eVoid Overflow§r will void anything matching the filter, up to the specified amount.")
@VariantZhCN(id = "voiding_mode.description.1", value = "§e溢出销毁§r：匹配过滤规则即销毁超出设定数量的部分物品/流体。")
public enum VoidingMode implements SelectableEnum {

    @TransPrefix(namePrefix = "voiding_mode")
    @EnumEnUS("Void Matching")
    @EnumZhCN("匹配销毁")
    VOID_ANY("cover.voiding.voiding_mode.void_any", "void_any", 1),
    @TransPrefix(namePrefix = "voiding_mode")
    @EnumEnUS("Void Overflow")
    @EnumZhCN("溢出销毁")
    VOID_OVERFLOW("cover.voiding.voiding_mode.void_overflow", "void_overflow", 1024);

    @Getter
    public final String tooltip;
    @Getter
    public final IGuiTexture icon;
    public final int maxStackSize;

    VoidingMode(String tooltip, String textureName, int maxStackSize) {
        this.tooltip = tooltip;
        this.maxStackSize = maxStackSize;
        this.icon = GuiTextures.resource("gtpm:textures/gui/icon/voiding_mode/" + textureName + ".png");
    }
}
