package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfiguratorButton;
import com.modularmc.gtpm.api.machine.fancyconfigurator.AutoStockingConfigurator;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.AutoStockingPart;
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart;
import com.modularmc.gtpm.utils.ExtendedUseOnContext;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Selects full AE keys once per refresh. Only direct inputs expose a network-backed stock view. */
@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "gui.me_bus.auto_pull_button",
                                source = "Toggle automatic pulling from ME",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "单击以切换ME自动拉取模式")),
                       @Variant(id = "machine.me.stocking_auto_pull_enabled",
                                source = "Auto-Pull Enabled",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "ME自动拉取已启用")),
                       @Variant(id = "machine.me.stocking_auto_pull_disabled",
                                source = "Auto-Pull Disabled",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "ME自动拉取已禁用"))
               })
public abstract class MEStockingInputPartMachine extends MENormalInputPartMachine implements AutoStockingPart {

    private final ObjectHeapPriorityQueue<GenericStack> top;
    private final ObjectOpenHashSet<AEKey> retained;
    private final GenericStack[] sorted;

    @SaveField
    @SyncBoth
    private boolean autoPull;

    @Getter
    @SaveField
    @SyncBoth
    private int minStackSize = 1;
    @Getter
    @SaveField
    @SyncBoth
    private int ticksPerCycle = 40;

    protected MEStockingInputPartMachine(BlockEntityCreationInfo info, boolean fluid, boolean stocking, int size) {
        super(info, fluid, stocking, size);
        top = new ObjectHeapPriorityQueue<>(size, Comparator.comparingLong(GenericStack::amount));
        retained = new ObjectOpenHashSet<>(size);
        sorted = new GenericStack[size];
    }

    protected boolean allowsManualSelection() {
        return true;
    }

    @Override
    public final boolean isAutoPull() {
        return !allowsManualSelection() || autoPull;
    }

    @Override
    protected final boolean applyPullMode(boolean automatic) {
        setAutoPull(automatic);
        return automatic == isAutoPull();
    }

    public final void setAutoPull(boolean enabled) {
        if (!allowsManualSelection() || autoPull == enabled) return;
        autoPull = enabled;
        if (!isRemote()) autoPullChanged();
    }

    @ServerFieldChangeListener(fieldName = "autoPull")
    private void autoPullChanged() {
        if (!allowsManualSelection()) return;
        getSlotList().clearInventory(0);
        if (autoPull && isFormed()) refreshInputs();
    }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        if (!allowsManualSelection()) return InteractionResult.PASS;
        if (!isRemote()) {
            setAutoPull(!autoPull);
            context.getPlayer().sendSystemMessage(Component.translatable(autoPull ?
                    "gtpm.machine.me.stocking_auto_pull_enabled" : "gtpm.machine.me.stocking_auto_pull_disabled"));
        }
        return InteractionResult.sidedSuccess(isRemote());
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        if (!allowsManualSelection()) return;
        var icon = GuiTextures.BUTTON_AUTO_PULL;
        var toggle = new IFancyConfiguratorButton.Toggle(icon.getSubTexture(0, 0, 1, 0.5),
                icon.getSubTexture(0, 0.5, 1, 0.5), this::isAutoPull, (event, enabled) -> {
                    setAutoPull(enabled);
                    event.stopImmediatePropagation();
                    event.hasHandler = true;
                });
        toggle.setTooltipsSupplier(pressed -> List.of(Component.translatable("gtpm.gui.me_bus.auto_pull_button")));
        panel.attachConfigurators(toggle, new AutoStockingConfigurator(this));
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String structureName) {
        super.addedToController(controller, structureName);
        if (!isRemote()) controller.scheduleForNextServerTick(() -> {
            if (!isFormed()) return;
            if (this instanceof IMEStockingPart part) part.validateConfig();
            refreshInputs();
        });
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller, String structureName) {
        super.removedFromController(controller, structureName);
        if (!isRemote() && !isFormed() && stocking && isAutoPull()) getSlotList().clearInventory(0);
    }

    @Override
    public final boolean shouldSyncME() {
        return getOffsetTimer() % Math.max(1, ticksPerCycle) == 0 && (!isAutoPull() || isFormed());
    }

    @Override
    protected final void updateInputs(IGrid grid, MEStorage network) {
        if (isAutoPull()) {
            if (!isFormed()) return;
            refreshList(network);
            if (!stocking) super.updateInputs(grid, network);
            return;
        }

        for (int i = 0; i < size(); i++) {
            var slot = slot(i);
            var config = slot.getConfig();
            long available = config == null ? 0 :
                    network.extract(config.what(), Long.MAX_VALUE, Actionable.SIMULATE, actionSource);
            slot.setStock(available >= Math.max(1, minStackSize) ? new GenericStack(config.what(), available) : null);
        }
    }

    @ServerFieldNormalizer(fieldName = { "minStackSize", "ticksPerCycle" })
    private int positiveValue(int value) {
        return Math.max(1, value);
    }

    @Override
    public void setMinStackSize(int amount) {
        minStackSize = Math.max(1, amount);
    }

    @Override
    public void setTicksPerCycle(int ticks) {
        ticksPerCycle = Math.max(1, ticks);
    }

    @Override
    public StockingTarget getStockingTarget() {
        return fluid ? StockingTarget.FLUID : StockingTarget.ITEM;
    }

    public boolean testConfiguredInOtherPart(@Nullable GenericStack stack) {
        if (stack == null || isDistinct()) return false;
        for (var controller : getControllers()) {
            for (var part : controller.getParts()) {
                if (part != this && part instanceof MEStockingInputPartMachine other && other.stocking &&
                        !other.isDistinct() && other.getSlotList().hasStackInConfig(stack, false))
                    return true;
            }
        }
        return false;
    }

    protected boolean accepts(AEKey key) {
        return fluid ? key instanceof AEFluidKey : key instanceof AEItemKey;
    }

    protected long targetAmount() {
        return 1;
    }

    private void refreshList(MEStorage storage) {
        retained.clear();
        if (!stocking) {
            for (int i = 0; i < size(); i++) {
                var slot = slot(i);
                var config = slot.getConfig();
                if (config == null) continue;
                if (accepts(config.what()) && (slot.getStock() != null ||
                        storage.extract(config.what(), 1, Actionable.SIMULATE, actionSource) > 0)) {
                    retained.add(config.what());
                    slot.setConfig(new GenericStack(config.what(), targetAmount()));
                } else {
                    slot.setConfig(null);
                }
            }
        }
        int limit = size() - retained.size();
        if (limit == 0) return;
        for (var entry : storage.getAvailableStacks()) {
            AEKey key = entry.getKey();
            if (!accepts(key) || retained.contains(key) || entry.getLongValue() < Math.max(1, minStackSize)) continue;
            if (top.size() == limit && entry.getLongValue() <= top.first().amount()) continue;
            long available = storage.extract(key, entry.getLongValue(), Actionable.SIMULATE, actionSource);
            if (available < Math.max(1, minStackSize)) continue;
            var candidate = new GenericStack(key, available);
            if (stocking && testConfiguredInOtherPart(candidate)) continue;
            if (top.size() == limit) {
                if (available <= top.first().amount()) continue;
                top.dequeue();
            }
            top.enqueue(candidate);
        }
        int count = top.size();
        for (int i = count - 1; i >= 0; i--) sorted[i] = top.dequeue();
        int index = 0;
        for (int i = 0; i < size(); i++) {
            var slot = slot(i);
            if (!stocking && (slot.getConfig() != null || slot.getStock() != null)) continue;
            var candidate = index < count ? sorted[index++] : null;
            slot.setConfig(candidate == null ? null : new GenericStack(candidate.what(), targetAmount()));
            if (stocking) slot.setStock(candidate);
        }
    }
}
