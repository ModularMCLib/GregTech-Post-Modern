package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.not_supported")
@EnUS("This feature is not supported by this block/cover!")
@ZhCN("该方块/覆盖板不支持此功能！")
public class NotSupportedException extends PlaceholderException {

    public NotSupportedException() {
        super(Component.translatable("gtpm.computer_monitor_cover.error.not_supported").getString());
    }
}
