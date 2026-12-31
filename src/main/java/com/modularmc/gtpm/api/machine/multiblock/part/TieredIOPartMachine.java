package com.modularmc.gtpm.api.machine.multiblock.part;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.IControllable;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import lombok.Getter;

@TransKey("gtpm.multiblock.page_switcher.io.export")
@EnUS("§4Outputs")
@ZhCN("§4输出")
@TransPrefix(valuePrefix = "gtpm.multiblock.page_switcher.io")
@VariantEnUS(id = "both", value = "§5Combined Inputs + Outputs")
@VariantZhCN(id = "both", value = "§5兼顾输入/输出")
@VariantEnUS(id = "import", value = "§2Inputs")
@VariantZhCN(id = "import", value = "§2输入")
public class TieredIOPartMachine extends MultiblockPartMachine implements ITieredMachine, IControllable {

    protected final IO io;

    /**
     * AUTO IO working?
     */
    @Getter
    @SaveField
    @SyncBoth
    @RerenderOnChanged
    protected boolean workingEnabled;

    public TieredIOPartMachine(BlockEntityCreationInfo info, IO io) {
        super(info);
        this.io = io;
        this.workingEnabled = true;
    }

    @Override
    public void setWorkingEnabled(boolean workingEnabled) {
        this.workingEnabled = workingEnabled;
        onWorkingEnabledChanged();
    }

    /**
     * Rebuilds subclass runtime state after either a direct setter call or an accepted client update.
     */
    @ServerFieldChangeListener(fieldName = "workingEnabled")
    protected void onWorkingEnabledChanged() {}

    //////////////////////////////////////
    // ***** Initialization ******//
    //////////////////////////////////////

    @Override
    public PageGroupingData getPageGroupingData() {
        return switch (io) {
            case IN -> new PageGroupingData("gtpm.multiblock.page_switcher.io.import", 1);
            case OUT -> new PageGroupingData("gtpm.multiblock.page_switcher.io.export", 2);
            case BOTH -> new PageGroupingData("gtpm.multiblock.page_switcher.io.both", 3);
            case NONE -> null;
        };
    }
}
