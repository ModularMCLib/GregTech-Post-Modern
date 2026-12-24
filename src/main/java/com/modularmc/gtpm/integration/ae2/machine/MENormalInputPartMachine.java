package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.fancyconfigurator.CircuitFancyConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.DistinctPartConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator;
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable;
import com.modularmc.gtpm.api.machine.feature.multiblock.IDistinctPart;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.datacomponents.AEInputConfigCopyData;
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour;
import com.modularmc.gtpm.integration.ae2.gui.element.MEInputPage;
import com.modularmc.gtpm.integration.ae2.machine.feature.multiblock.IMEStockingPart;
import com.modularmc.gtpm.integration.ae2.machine.trait.MEStockRequests;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEFluidList;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEFluidSlot;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEItemList;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAEItemSlot;
import com.modularmc.gtpm.integration.ae2.slot.ExportOnlyAESlot;
import com.modularmc.gtpm.integration.ae2.slot.IConfigurableSlotList;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "gui.me_request.crafting",
                                source = "In stock %s   Crafting %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "现有 %s   合成中 %s")),
                       @Variant(id = "gui.me_request.remaining",
                                source = "In stock %s   Missing %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "现有 %s   还缺 %s")),
                       @Variant(id = "gui.config_slot",
                                source = "§fConfig Slot§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§f配置槽位§r")),
                       @Variant(id = "gui.config_slot.amount",
                                source = "Amount",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "数量")),
                       @Variant(id = "gui.config_slot.auto_pull_managed",
                                source = "§4Disabled:§7 Managed by Auto-Pull",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§4禁用：§7由ME自动拉取管理")),
                       @Variant(id = "gui.config_slot.remove",
                                source = "§7Right click to §4clear§7 config slot.§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7右击§4清除§7配置槽位。§r")),
                       @Variant(id = "gui.config_slot.scroll",
                                source = "§7Scroll wheel to §achange§7 config amount.§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7使用滚轮§a切换§7配置数。§r")),
                       @Variant(id = "gui.config_slot.set",
                                source = "§7Click to §bset/select§7 config slot.§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7点击§b设置/选择§7配置槽位。§r")),
                       @Variant(id = "gui.config_slot.set_only",
                                source = "§7Click to §bset§7 config slot.§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7点击§b设置§7配置槽位。§r")),
                       @Variant(id = "machine.me.import_copy_settings",
                                source = "Saved settings to Data Stick",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已将设置保存到闪存")),
                       @Variant(id = "machine.me.import_paste_settings",
                                source = "Applied settings from Data Stick",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已从闪存应用设置")),
               })
public abstract class MENormalInputPartMachine extends MEInputPartMachine
                                               implements IDataStickInteractable, IDistinctPart {

    public static final int CONFIG_SIZE = 16;
    @SaveField
    private final @Nullable ExportOnlyAEItemList inventory;
    @SaveField
    private final @Nullable ExportOnlyAEFluidList tank;
    @Getter
    @SaveField
    @SyncBoth
    private boolean isDistinct;
    @Getter
    protected final boolean fluid;
    @Getter
    protected final boolean stocking;
    private final IConfigurableSlotList slots;
    private final @Nullable MEStockRequests requests;
    private final Object2LongOpenHashMap<AEKey> deficits = new Object2LongOpenHashMap<>();

    public boolean canRequestCrafting() {
        return requests != null;
    }

    public boolean requesting(int index) {
        return (requestMask & 1 << index) != 0;
    }

    @SyncToClient
    private int requestMask;

    protected MENormalInputPartMachine(BlockEntityCreationInfo info, boolean fluid, boolean stocking, int size) {
        this(info, fluid, stocking, size, false);
    }

    protected MENormalInputPartMachine(BlockEntityCreationInfo info, boolean fluid, boolean stocking, int size,
                                       boolean requestCrafting) {
        super(info);
        requests = requestCrafting ? new MEStockRequests() : null;
        this.fluid = fluid;
        this.stocking = stocking;
        if (fluid) {
            tank = attachTrait(stocking ? new NetworkFluids(this, size) : new ExportOnlyAEFluidList(this, size));
            inventory = null;
            slots = tank;
        } else {
            inventory = attachTrait(stocking ? new NetworkItems(size) : new ExportOnlyAEItemList(size));
            tank = null;
            slots = inventory;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        getHandlerList().setDistinct(isDistinct);
        if (stocking && !isRemote()) getSlotList().clearInventory(0);
    }

    @Override
    public void setOnline(boolean online) {
        super.setOnline(online);
        if (!online && requests != null) {
            requests.cancel();
            requestMask = 0;
        }
        if (stocking && !online && !isRemote()) clearView();
    }

    private void clearView() {
        for (int i = 0; i < size(); i++) slot(i).setStock(null);
    }

    @Override
    public void setDistinct(boolean distinct) {
        isDistinct = !fluid && distinct;
        getHandlerList().setDistinctAndNotify(isDistinct);
        if (!isRemote() && !isDistinct && this instanceof IMEStockingPart part) part.validateConfig();
    }

    @ServerFieldChangeListener(fieldName = "isDistinct")
    private void onDistinctChanged(boolean previous, boolean current) {
        setDistinct(current);
    }

    public final IConfigurableSlotList getSlotList() {
        return slots;
    }

    public final int size() {
        return slots.getConfigurableSlots();
    }

    public final ExportOnlyAESlot slot(int i) {
        return (ExportOnlyAESlot) slots.getConfigurableSlot(i);
    }

    public boolean isAutoPull() {
        return false;
    }

    @Override
    public void autoIO() {
        if (!shouldSyncME() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        replenish(grid.getStorageService().getInventory());
        if (requests == null) return;
        var crafting = grid.getCraftingService();
        deficits.clear();
        int mask = 0;
        for (int i = 0; i < size(); i++) {
            var request = slot(i).requestStack();
            if (request == null || request.amount() <= 0) continue;
            deficits.addTo(request.what(), request.amount());
            if (crafting.isRequesting(request.what())) mask |= 1 << i;
        }
        requests.update(getLevel(), crafting, actionSource, deficits);
        if (mask != requestMask) {
            requestMask = mask;
            syncDataHolder.markClientSyncFieldDirty("requestMask");
        }
    }

    @Override
    public void onUnload() {
        if (requests != null) requests.cancel();
        super.onUnload();
    }

    protected final void replenish(MEStorage network) {
        for (int i = 0; i < size(); i++) replenish(network, slot(i));
    }

    @Override
    public void onMachineDestroyed() {
        var grid = getMainNode().getGrid();
        if (!stocking && grid != null) {
            for (int i = 0; i < size(); i++) {
                var slot = slot(i);
                if (slot.getStock() != null)
                    returnToNetwork(grid.getStorageService().getInventory(), slot, slot.getStock());
            }
        }
        super.onMachineDestroyed();
    }

    @Override
    public final InteractionResult onDataStickShiftUse(Player player, ItemStack dataStick) {
        if (!isRemote()) {
            dataStick.set(GTDataComponents.AE_INPUT_CONFIG_COPY_DATA, writeConfigData());
            dataStick.set(DataComponents.CUSTOM_NAME,
                    Component.translatable(fluid ? "gtpm.machine.me.fluid_import.data_stick.name" :
                            "gtpm.machine.me.item_import.data_stick.name"));
            player.sendSystemMessage(Component.translatable("gtpm.machine.me.import_copy_settings"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public final InteractionResult onDataStickUse(Player player, ItemStack dataStick) {
        AEInputConfigCopyData data = dataStick.get(GTDataComponents.AE_INPUT_CONFIG_COPY_DATA);
        if (data == null) {
            return InteractionResult.PASS;
        }

        if (!isRemote()) {
            readConfigData(data);
            this.updateInventorySubscription();
            player.sendSystemMessage(Component.translatable("gtpm.machine.me.import_paste_settings"));
        }
        return InteractionResult.sidedSuccess(isRemote());
    }

    protected AEInputConfigCopyData writeConfigData() {
        var stacks = new ObjectArrayList<GenericStack>(size());
        if (!isAutoPull()) for (int i = 0; i < size(); i++) stacks.add(slot(i).getConfig());
        byte circuit = (byte) IntCircuitBehaviour.getCircuitConfiguration(circuitInventory.getStackInSlot(0));
        return new AEInputConfigCopyData(stacks, circuit, isDistinct(), isAutoPull());
    }

    protected void readConfigData(AEInputConfigCopyData data) {
        if (data.autoPull() != isAutoPull() || data.stacks().size() > size()) return;
        for (var stack : data.stacks()) {
            if (stack == null) continue;
            if (stack.amount() <= 0 || stack.amount() > Integer.MAX_VALUE ||
                    !(fluid ? stack.what() instanceof AEFluidKey : stack.what() instanceof AEItemKey))
                return;
        }
        if (!isAutoPull()) {
            for (int i = 0; i < size(); i++) {
                slot(i).setConfig(i < data.stacks().size() ? data.stacks().get(i) : null);
            }
        }
        if (isCircuitSlotEnabled()) circuitInventory.setStackInSlot(0, IntCircuitBehaviour.stack(data.ghostCircuit()));
        setDistinct(data.distinctBuses());
    }

    private boolean editable(int i) {
        return i >= 0 && i < size() && !isAutoPull();
    }

    private void mark(int i, @Nullable AEKey key, int count) {
        if (!editable(i) || key != null && count < 1) return;
        slot(i).setConfig(key == null ? null : new GenericStack(key, count));
    }

    @RPCMethod
    public void setMEItemConfig(int i, ItemStack stack) {
        if (!fluid) mark(i, stack.isEmpty() ? null : AEItemKey.of(stack), stack.getCount());
    }

    @RPCMethod
    public void setMEFluidConfig(int i, FluidStack stack) {
        if (fluid) mark(i, stack.isEmpty() ? null : AEFluidKey.of(stack), stack.getAmount());
    }

    @RPCMethod
    public void setMEConfigAmount(int i, AEKey expected, int amount) {
        if (!editable(i) || stocking || amount < 1) return;
        var slot = slot(i);
        if (slot.getConfig() != null && expected.matches(slot.getConfig())) {
            slot.setConfig(new GenericStack(expected, amount));
        }
    }

    @RPCMethod
    public void pickupMEItemConfigStock(RPCSender sender, int i, ItemStack expected) {
        var player = sender.asPlayer();
        if (fluid || stocking || !editable(i) || !player.containerMenu.getCarried().isEmpty()) return;
        var stock = slot(i).getStock();
        if (stock == null || !stock.what().equals(AEItemKey.of(expected))) return;
        int count = (int) Math.min(stock.amount(), expected.getMaxStackSize());
        player.containerMenu.setCarried(((AEItemKey) stock.what()).toStack(count));
        slot(i).setStock(count == stock.amount() ? null : ExportOnlyAESlot.copy(stock, stock.amount() - count));
    }

    @RPCMethod
    public void clickFluidHatchSlot(RPCSender sender, int i, boolean shiftDown) {
        if (tank == null || stocking || !editable(i)) return;
        new FluidContainerSlotInteraction(tank.getStorages()[i], true, false).click(sender.asPlayer(), shiftDown);
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        return new MEInputPage(this, shell.getOpeningPlayer());
    }

    @Override
    public int getPageWidth() {
        return size() == CONFIG_SIZE ? 150 : 168;
    }

    @Override
    public int getPageHeight() {
        return 88;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        panel.attachConfigurators(new WorkingEnabledConfigurator(this));
        if (!fluid) DistinctPartConfigurator.attachConfigurators(panel, this);
        if (isCircuitSlotEnabled()) panel.attachConfigurators(new CircuitFancyConfigurator(this));
    }

    private class NetworkItems extends ExportOnlyAEItemList {

        public NetworkItems(int slots) {
            super(slots, NetworkItemSlot::new);
        }

        @Override
        public boolean isAutoPull() {
            return MENormalInputPartMachine.this.isAutoPull();
        }

        @Override
        public boolean isStocking() {
            return true;
        }

        @Override
        public boolean hasStackInConfig(GenericStack stack, boolean checkExternal) {
            boolean inThisBus = super.hasStackInConfig(stack, false);
            if (inThisBus) return true;
            if (checkExternal) {
                return MENormalInputPartMachine.this instanceof IMEStockingPart part &&
                        part.testConfiguredInOtherPart(stack);
            }
            return false;
        }
    }

    private class NetworkItemSlot extends ExportOnlyAEItemSlot {

        public NetworkItemSlot() {
            super();
        }

        public NetworkItemSlot(@Nullable GenericStack config, @Nullable GenericStack stock) {
            super(config, stock);
        }

        @Override
        protected long extractAmount(long amount, boolean simulate) {
            if (!isOnline() || getMainNode().getGrid() == null) return 0;
            return extractFromNetwork(getMainNode().getGrid().getStorageService().getInventory(), actionSource,
                    amount, simulate);
        }

        @Override
        public NetworkItemSlot copy() {
            return new NetworkItemSlot(
                    this.config == null ? null : copy(this.config),
                    this.stock == null ? null : copy(this.stock));
        }
    }

    private class NetworkFluids extends ExportOnlyAEFluidList {

        public NetworkFluids(MetaMachine holder, int slots) {
            super(holder, slots, NetworkFluidSlot::new);
        }

        @Override
        public boolean isAutoPull() {
            return MENormalInputPartMachine.this.isAutoPull();
        }

        @Override
        public boolean isStocking() {
            return true;
        }

        @Override
        public boolean hasStackInConfig(GenericStack stack, boolean checkExternal) {
            boolean inThisHatch = super.hasStackInConfig(stack, false);
            if (inThisHatch) return true;
            if (checkExternal) {
                return MENormalInputPartMachine.this instanceof IMEStockingPart part &&
                        part.testConfiguredInOtherPart(stack);
            }
            return false;
        }
    }

    private class NetworkFluidSlot extends ExportOnlyAEFluidSlot {

        public NetworkFluidSlot() {
            super();
        }

        public NetworkFluidSlot(@Nullable GenericStack config, @Nullable GenericStack stock) {
            super(config, stock);
        }

        @Override
        public ExportOnlyAEFluidSlot copy() {
            return new NetworkFluidSlot(
                    this.config == null ? null : copy(this.config),
                    this.stock == null ? null : copy(this.stock));
        }

        @Override
        protected long extractAmount(long amount, boolean simulate) {
            if (!isOnline() || getMainNode().getGrid() == null) return 0;
            return extractFromNetwork(getMainNode().getGrid().getStorageService().getInventory(), actionSource, amount,
                    simulate);
        }
    }
}
