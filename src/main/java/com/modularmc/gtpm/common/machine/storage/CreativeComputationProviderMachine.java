package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.computation.ComputationProducer;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.feature.IFancyUIMachine;
import com.modularmc.gtpm.api.machine.trait.DirectComputationPortTrait;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.common.gui.creative.CreativeMachinePage;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

@TransVariants(keyPrefix = "gtpm.creative.computation",
               value = {
                       @Variant(id = "limit",
                                source = "Output Limit (CWU/t)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "算力上限（CWU/t）")),
                       @Variant(id = "average",
                                source = "Average Demand",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "平均算力需求")),
               })
public class CreativeComputationProviderMachine extends MetaMachine
                                                implements IFancyUIMachine,
                                                ComputationProducer {

    @SaveField
    @SyncBoth
    private long maxCWUt;
    @SyncToClient
    private long lastRequestedCWUt;
    private long averageCWUt;
    private int remainder;
    @SaveField
    @SyncBoth
    @Getter
    private boolean active;
    @Nullable
    private TickableSubscription computationSubs;

    public CreativeComputationProviderMachine(BlockEntityCreationInfo info) {
        super(info);
        new DirectComputationPortTrait(this, true, this, null);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        updateComputationSubscription();
    }

    @ServerFieldChangeListener(fieldName = "active")
    protected void updateComputationSubscription() {
        if (active) {
            this.computationSubs = subscribeServerTick(this::updateComputationTick);
        } else if (computationSubs != null) {
            computationSubs.unsubscribe();
            this.computationSubs = null;
            setLastRequestedCWUt(0);
            averageCWUt = remainder = 0;
        }
    }

    protected void updateComputationTick() {
        if (getOffsetTimer() % 20 == 0) {
            setLastRequestedCWUt(averageCWUt + remainder / 20);
            averageCWUt = remainder = 0;
        }
    }

    @ServerFieldNormalizer(fieldName = "maxCWUt")
    private long normalize(long value) {
        return Math.max(0, value);
    }

    @Override
    public long getOfferedCWUt() {
        return active ? maxCWUt : 0;
    }

    @Override
    public void applyProducedCWUt(long allocatedCWUt) {
        // Sum quotients and remainders separately so twenty full ticks cannot overflow.
        averageCWUt += allocatedCWUt / 20;
        remainder += (int) (allocatedCWUt % 20);
    }

    public void setMaxCWUt(long maxCWUt) {
        this.maxCWUt = normalize(maxCWUt);
        markAsChanged();
    }

    public void setActive(boolean active) {
        if (this.active == active) {
            return;
        }
        this.active = active;
        updateComputationSubscription();
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        return CreativeMachinePage.computation(this::isActive, value -> active = value,
                () -> maxCWUt, this::setMaxCWUt, () -> lastRequestedCWUt);
    }

    @Override
    public int getPageWidth() {
        return CreativeMachinePage.LONG_WIDTH;
    }

    @Override
    public int getPageHeight() {
        return CreativeMachinePage.COMPUTATION_HEIGHT;
    }

    @Override
    public boolean hasPlayerInventory() {
        return false;
    }

    private void setLastRequestedCWUt(long lastRequestedCWUt) {
        this.lastRequestedCWUt = lastRequestedCWUt;
    }
}
