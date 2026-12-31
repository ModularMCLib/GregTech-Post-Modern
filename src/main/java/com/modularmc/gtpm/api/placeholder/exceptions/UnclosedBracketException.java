package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.unclosed_bracket")
@EnUS("Unclosed bracket!")
@ZhCN("括号未闭合！")
public class UnclosedBracketException extends PlaceholderException {

    public UnclosedBracketException() {
        super(Component.translatable("gtpm.computer_monitor_cover.error.unclosed_bracket").getString());
    }
}
