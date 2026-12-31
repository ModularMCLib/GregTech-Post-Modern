package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.no_placeholder")
@EnUS("No such placeholder: '%s'!")
@ZhCN("不存在占位符“%s”！")
public class UnknownPlaceholderException extends PlaceholderException {

    public UnknownPlaceholderException(String name) {
        super(Component.translatable("gtpm.computer_monitor_cover.error.no_placeholder", name).getString());
    }
}
