package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.integration.ae2.gui.element.MEPatternSupplyPage;
import com.modularmc.gtpm.integration.ae2.machine.trait.MEStockRequests;
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystItems;
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystTanks;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEFluidList;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEItemList;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot;

import com.modularmc.mmclutils.utils.MathUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.crafting.pattern.EncodedPatternItem;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;

/** Each pattern stocks a private pair of item/fluid inputs. This part never advertises crafting patterns. */
public final class MEPatternConfigInputPartMachine extends MEInputPartMachine {

    public static final int GROUPS = 9;
    private static final int SLOTS = 18;

    @Getter
    @SaveField
    @SyncToClient
    private final CustomItemStackHandler patterns = new CustomItemStackHandler(GROUPS);
    @SaveField
    private final ExportOnlyAEItemList[] items = new ExportOnlyAEItemList[GROUPS];
    @SaveField
    private final ExportOnlyAEFluidList[] fluids = new ExportOnlyAEFluidList[GROUPS];
    @Getter
    @SaveField
    private final NotifiableItemStackHandler[] catalysts = new NotifiableItemStackHandler[GROUPS];
    @Getter
    @SaveField
    private final NotifiableFluidTank[] tanks = new NotifiableFluidTank[GROUPS];
    @Getter
    @SaveField
    @SyncToClient
    private final int[] batches = new int[GROUPS];
    @Getter
    @SaveField
    @SyncToClient
    private final int[] gates = new int[GROUPS];
    @Getter
    @SaveField
    @SyncToClient
    private final int[] thresholds = new int[GROUPS];

    private final ObjectList<RecipeHandlerList> ports = new ObjectArrayList<>(GROUPS);
    private final IPatternDetails[] details = new IPatternDetails[GROUPS];
    private final MEStockRequests requests = new MEStockRequests();
    private final Object2LongOpenHashMap<AEKey> missing = new Object2LongOpenHashMap<>();
    private boolean dirty = true;
    private final Object2LongLinkedOpenHashMap<AEKey> desired = new Object2LongLinkedOpenHashMap<>(SLOTS);

    public MEPatternConfigInputPartMachine(BlockEntityCreationInfo info) {
        super(info);
        Arrays.fill(batches, 1);
        Arrays.fill(thresholds, 32);
        patterns.setFilter(stack -> stack.getItem() instanceof EncodedPatternItem<?>);
        patterns.setOnContentsChanged(this::patternChanged);
        for (int i = 0; i < GROUPS; i++) {
            items[i] = attachTrait(new ExportOnlyAEItemList(SLOTS));
            fluids[i] = attachTrait(new ExportOnlyAEFluidList(this, SLOTS));
            catalysts[i] = attachTrait(new PatternCatalystItems());
            tanks[i] = attachTrait(new PatternCatalystTanks());
            var port = RecipeHandlerList.of(IO.IN, items[i], fluids[i], catalysts[i], tanks[i], circuitInventory);
            port.setDistinct(true);
            ports.add(port);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        dirty = true;
        for (var port : ports) port.setColor(getPaintingColor());
    }

    @Override
    public void onPaintingColorChanged(int color) {
        for (var port : ports) port.setColor(color, true);
    }

    @Override
    public ObjectList<RecipeHandlerList> getRecipeHandlers() {
        return ports;
    }

    public void patternChanged() {
        dirty = true;
        syncDataHolder.markClientSyncFieldDirty("patterns");
        onFieldWrite(false, true);
    }

    @RPCMethod
    public void configureSupply(int group, ItemStack pattern, int copies, int gate, int limit) {
        if (group < 0 || group >= GROUPS || pattern.isEmpty() ||
                !ItemStack.isSameItemSameComponents(pattern, patterns.getStackInSlot(group)) ||
                copies < 1 || gate < 0 || gate > 2 || limit < 1)
            return;
        batches[group] = copies;
        gates[group] = gate;
        thresholds[group] = limit;
        syncDataHolder.markClientSyncFieldDirty("batches");
        syncDataHolder.markClientSyncFieldDirty("gates");
        syncDataHolder.markClientSyncFieldDirty("thresholds");
        onFieldWrite(false, true);
    }

    @Override
    public void autoIO() {
        if (!shouldSyncME() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        var network = grid.getStorageService().getInventory();
        missing.clear();
        for (int i = 0; i < GROUPS; i++) {
            if (dirty) details[i] = PatternDetailsHelper.decodePattern(patterns.getStackInSlot(i), getLevel());
            var pattern = details[i];
            boolean active = pattern != null && switch (gates[i]) {
                case 0 -> true;
                case 1 -> network.extract(pattern.getPrimaryOutput().what(), thresholds[i], Actionable.SIMULATE,
                        actionSource) < thresholds[i];
                case 2 -> grid.getCraftingService().isRequesting(pattern.getPrimaryOutput().what());
                default -> false;
            };
            desired.clear();
            if (active) {
                for (var input : pattern.getInputs()) {
                    if (input.getPossibleInputs().length == 0) {
                        desired.clear();
                        break;
                    }
                    var stack = input.getPossibleInputs()[0];
                    long count = MathUtils.saturatedMultiplyNonNegative(input.getMultiplier(), batches[i]);
                    count = MathUtils.saturatedMultiplyNonNegative(count, stack.amount());
                    if (!(stack.what() instanceof AEItemKey || stack.what() instanceof AEFluidKey) ||
                            count <= 0 || count > Integer.MAX_VALUE - desired.getLong(stack.what())) {
                        desired.clear();
                        break;
                    }
                    desired.addTo(stack.what(), count);
                }
            }
            int item = 0;
            int fluid = 0;
            for (var entry : desired.object2LongEntrySet()) {
                if (entry.getKey() instanceof AEItemKey) item++;
                else fluid++;
            }
            if (item > SLOTS || fluid > SLOTS) desired.clear();
            item = fluid = 0;
            for (var entry : desired.object2LongEntrySet()) {
                var slot = entry.getKey() instanceof AEItemKey ? items[i].getInventory()[item++] :
                        fluids[i].getInventory()[fluid++];
                supply(network, slot, new GenericStack(entry.getKey(), entry.getLongValue()));
            }
            while (item < SLOTS) supply(network, items[i].getInventory()[item++], null);
            while (fluid < SLOTS) supply(network, fluids[i].getInventory()[fluid++], null);
        }
        dirty = false;
        requests.update(getLevel(), grid.getCraftingService(), actionSource, missing);
    }

    private void supply(MEStorage network, ExportOnlyAESlot slot, @Nullable GenericStack desired) {
        if (!Objects.equals(slot.getConfig(), desired)) slot.setConfig(desired);
        if (desired == null && slot.getStock() == null) return;
        replenish(network, slot);
        if (desired == null) return;
        var remainder = slot.requestStack();
        if (remainder != null && remainder.amount() > 0 && desired.what().equals(remainder.what())) {
            missing.addTo(remainder.what(), remainder.amount());
        }
    }

    @Override
    public void setOnline(boolean online) {
        super.setOnline(online);
        if (!online) requests.cancel();
    }

    @Override
    public void onUnload() {
        requests.cancel();
        super.onUnload();
    }

    @Override
    public void onMachineDestroyed() {
        var grid = getMainNode().getGrid();
        if (grid != null) {
            var storage = grid.getStorageService().getInventory();
            for (int i = 0; i < GROUPS; i++) {
                for (var slot : items[i].getInventory()) supply(storage, slot, null);
                for (var slot : fluids[i].getInventory()) supply(storage, slot, null);
            }
        }
        patterns.dropInventoryInWorld(getLevel(), getBlockPos());
        super.onMachineDestroyed();
    }

    @RPCMethod
    public void clickSupplyCatalyst(RPCSender sender, int group, int slot, boolean fluid, boolean shift) {
        if (group < 0 || group >= GROUPS || slot < 0 || slot >= 9) return;
        if (fluid) {
            new FluidContainerSlotInteraction(tanks[group].getStorages()[slot], true, true).click(sender.asPlayer(),
                    shift);
            return;
        }
        var menu = sender.asPlayer().containerMenu;
        var held = menu.getCarried();
        var storage = catalysts[group].storage;
        menu.setCarried(held.isEmpty() ? storage.extractItem(slot, 64, false) : storage.insertItem(slot, held, false));
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        return new MEPatternSupplyPage(this);
    }

    @Override
    public int getPageWidth() {
        return 178;
    }

    @Override
    public int getPageHeight() {
        return 70;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        panel.attachConfigurators(new WorkingEnabledConfigurator(this));
    }
}
