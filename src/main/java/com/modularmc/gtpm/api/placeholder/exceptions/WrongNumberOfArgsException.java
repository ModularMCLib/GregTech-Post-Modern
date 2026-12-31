package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.wrong_number_of_args")
@EnUS("Expected %d args, got %d!")
@ZhCN("预期接收%d个参数，实际传入%d个！")
public class WrongNumberOfArgsException extends PlaceholderException {

    public WrongNumberOfArgsException(int expected, int got) {
        super(Component.translatable("gtpm.computer_monitor_cover.error.wrong_number_of_args", expected, got)
                .getString());
    }
}
