package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.machine.fancyconfigurator.AutoStockingConfigurator;
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

@TransVariants(keyPrefix = "gtpm.gui",
               value = {
                       @Variant(id = "title.adv_stocking_config.min_fluid_count",
                                source = "Min. Fluid Count",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最小流体量")),
                       @Variant(id = "adv_stocking_config.min_fluid_count",
                                source = "Minimum Fluid Stack Size for Automated Pulling",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动拉取的最小流体量")),
               })
public final class MEStockingHatchPartMachine extends MEStockingInputPartMachine implements IMEStockingPart {

    public MEStockingHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, true, true, CONFIG_SIZE);
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        panel.attachConfigurators(new AutoStockingConfigurator(this));
    }
}
