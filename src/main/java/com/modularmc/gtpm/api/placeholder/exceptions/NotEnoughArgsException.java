package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.not_enough_args")
@EnUS("Expected at least %d args, got %d!")
@ZhCN("至少需要%d个参数，但实际只有%d个！")
public class NotEnoughArgsException extends PlaceholderException {

    public NotEnoughArgsException(int expected, int got) {
        super(Component.translatable("gtpm.computer_monitor_cover.error.not_enough_args", expected, got).getString());
    }
}
