package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.unexpected_bracket")
@EnUS("Unexpected closing bracket!")
@ZhCN("意外的右括号！")
public class UnexpectedBracketException extends RuntimeException {

    public UnexpectedBracketException() {
        super(Component.translatable("gtpm.computer_monitor_cover.error.unexpected_bracket").getString());
    }
}
