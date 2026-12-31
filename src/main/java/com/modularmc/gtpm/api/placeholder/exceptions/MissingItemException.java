package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.missing_item")
@EnUS("Missing %s in slot %d!")
@ZhCN("插槽%2$d中缺少%1$s！")
public class MissingItemException extends PlaceholderException {

    public MissingItemException(String item, int slot) {
        super(Component.translatable("gtpm.computer_monitor_cover.error.missing_item", item, slot).getString());
    }
}
