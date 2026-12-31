package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.not_in_range")
@EnUS("Expected %s to be between %d and %d (inclusive), got %d")
@ZhCN("期望%s在%d和%d之间（含边界），但得到%d")
public class OutOfRangeException extends PlaceholderException {

    public OutOfRangeException(String what, int min, int max, int provided) {
        super(Component.translatable("gtpm.computer_monitor_cover.error.not_in_range", what, min, max, provided)
                .getString());
    }
}
