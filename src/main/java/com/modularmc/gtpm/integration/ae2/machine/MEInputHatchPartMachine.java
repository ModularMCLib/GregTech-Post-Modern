package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

@Trans(key = "gtpm.machine.me.fluid_import.data_stick.name",
       source = "§oME Input Hatch Configuration Data",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§oME输入仓配置数据"))
public final class MEInputHatchPartMachine extends MENormalInputPartMachine {

    public MEInputHatchPartMachine(BlockEntityCreationInfo info) {
        this(info, false);
    }

    public MEInputHatchPartMachine(BlockEntityCreationInfo info, boolean requestCrafting) {
        super(info, true, false, CONFIG_SIZE, requestCrafting);
    }
}
