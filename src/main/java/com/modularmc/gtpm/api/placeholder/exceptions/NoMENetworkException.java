package com.modularmc.gtpm.api.placeholder.exceptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.computer_monitor_cover.error.no_ae")
@EnUS("Cover holder does not have an AE2 network!")
@ZhCN("覆盖板支架未接入AE2网络！")
public class NoMENetworkException extends PlaceholderException {

    public NoMENetworkException() {
        super(Component.translatable("gtpm.computer_monitor_cover.error.no_ae").getString());
    }
}
