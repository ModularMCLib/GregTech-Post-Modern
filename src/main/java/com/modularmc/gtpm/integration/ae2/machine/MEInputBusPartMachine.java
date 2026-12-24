package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

@Trans(key = "gtpm.machine.me.item_import.data_stick.name",
       source = "§oME Input Bus Configuration Data",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§oME输入总线配置数据"))
public final class MEInputBusPartMachine extends MENormalInputPartMachine {

    public MEInputBusPartMachine(BlockEntityCreationInfo info) {
        this(info, false);
    }

    public MEInputBusPartMachine(BlockEntityCreationInfo info, boolean requestCrafting) {
        super(info, false, false, CONFIG_SIZE, requestCrafting);
    }
}
