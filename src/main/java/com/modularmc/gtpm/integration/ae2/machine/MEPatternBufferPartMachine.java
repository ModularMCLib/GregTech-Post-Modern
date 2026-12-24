package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.util.FluidContainerSlotInteraction;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.machine.fancyconfigurator.ButtonConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.CircuitFancyConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.FancyInvConfigurator;
import com.modularmc.gtpm.api.machine.fancyconfigurator.FancyTankConfigurator;
import com.modularmc.gtpm.api.machine.feature.IDataStickInteractable;
import com.modularmc.gtpm.api.machine.feature.IHasCircuitSlot;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.SizedIngredientExtensions;
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec;
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec.Context;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.api.transfer.item.CustomItemStackHandler;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.machines.GTAEMachines;
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.ae2.gui.element.MEPatternBufferPageElement;
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine;
import com.modularmc.gtpm.integration.ae2.machine.trait.InternalSlotRecipeHandler;
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystItems;
import com.modularmc.gtpm.integration.ae2.machine.trait.PatternCatalystTanks;

import com.modularmc.mmclutils.api.inventory.FluidStackStrategy;
import com.modularmc.mmclutils.api.inventory.ItemStackStrategy;
import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.*;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.crafting.pattern.EncodedPatternItem;
import appeng.helpers.patternprovider.PatternContainer;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.ExtensionMethod;
import org.jetbrains.annotations.UnmodifiableView;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

@TransVariants(keyPrefix = "gui.gtpm",
               value = {
                       @Variant(id = "refund_all.desc",
                                source = "Return Stored Contents to AE2",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "将共享库存返还到AE2")),
                       @Variant(id = "share_inventory.desc.0",
                                source = "Shares inserted items with all patterns within buffer!",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "与总成内的所有样板共享物品！")),
                       @Variant(id = "share_inventory.desc.1",
                                source = "Allows powerful automation by storing catalysts",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "保存不消耗的催化剂，实现更高效的自动化")),
                       @Variant(id = "share_inventory.title",
                                source = "Shared Item Inventory",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "共享物品库存")),
                       @Variant(id = "share_tank.desc.0",
                                source = "Shares inserted fluids/gasses/etc. with all patterns within buffer!",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "与总成内的所有样板共享流体！")),
                       @Variant(id = "share_tank.title",
                                source = "Shared Tank Inventory",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "共享流体库存")),
               })
@ExtensionMethod(SizedIngredientExtensions.class)
public class MEPatternBufferPartMachine extends MEPatternPartMachine
                                        implements IGridConnectedMachine, IHasCircuitSlot, ICraftingProvider,
                                        PatternContainer, IDataStickInteractable {

    public static final int STANDARD_PATTERN_COUNT = 27;

    @Getter
    @SaveField
    private final NotifiableItemStackHandler[] slotItems;
    @Getter
    @SaveField
    private final NotifiableFluidTank[] slotFluids;
    @Getter
    @SaveField
    private final NotifiableItemStackHandler[] slotCircuits;
    @Getter
    private final boolean catalyst;

    private final InternalInventory internalPatternInventory = new InternalInventory() {

        @Override
        public int size() {
            return patternInventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slotIndex) {
            return patternInventory.getStackInSlot(slotIndex);
        }

        @Override
        public void setItemDirect(int slotIndex, ItemStack stack) {
            patternInventory.setStackInSlot(slotIndex, stack);
            onPatternChange(slotIndex);
        }
    };

    @Getter
    @SaveField
    @SyncToClient
    private final CustomItemStackHandler patternInventory;

    @Getter
    @SaveField
    protected final NotifiableItemStackHandler shareInventory;

    @Getter
    @SaveField
    protected final NotifiableFluidTank shareTank;

    @Getter
    @SaveField
    protected final InternalSlot[] internalInventory;
    @SaveField
    @SyncToClient
    private long[] patternRevisions;

    private final Object2ObjectLinkedOpenHashMap<IPatternDetails, InternalSlot> detailsSlotMap;

    @SyncToClient
    @SaveField
    @Getter
    private String customName = "";

    private boolean needPatternSync;

    @SaveField
    private final ObjectSet<BlockPos> proxies = new ObjectOpenHashSet<>();
    private final ReferenceSet<MEPatternBufferProxyPartMachine> proxyMachines = new ReferenceOpenHashSet<>();

    @Getter
    protected final InternalSlotRecipeHandler internalRecipeHandler;

    @SaveField
    @Getter
    private final NotifiableItemStackHandler circuitInventory;

    public MEPatternBufferPartMachine(BlockEntityCreationInfo info) {
        this(info, STANDARD_PATTERN_COUNT, false);
    }

    public MEPatternBufferPartMachine(BlockEntityCreationInfo info, int capacity, boolean catalyst) {
        super(info);
        this.catalyst = catalyst;
        patternInventory = new CustomItemStackHandler(capacity);
        internalInventory = new InternalSlot[capacity];
        patternRevisions = new long[capacity];
        detailsSlotMap = new Object2ObjectLinkedOpenHashMap<>(capacity);
        slotItems = new NotifiableItemStackHandler[capacity];
        slotFluids = new NotifiableFluidTank[capacity];
        slotCircuits = new NotifiableItemStackHandler[capacity];
        circuitInventory = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.NONE))
                .setFilter(IntCircuitBehaviour::isIntegratedCircuit).shouldSearchContent(false)
                .shouldDropInventoryInWorld(!GTPMConfigHolder.INSTANCE.machines.ghostCircuit);
        patternInventory.setOnContentsChanged(() -> getSyncDataHolder().markClientSyncFieldDirty("patternInventory"));
        this.patternInventory.setFilter(stack -> stack.getItem() instanceof EncodedPatternItem<?>);
        long initialRevision = GTValues.RNG.nextLong();
        for (int i = 0; i < this.internalInventory.length; i++) {
            this.internalInventory[i] = new InternalSlot();
            slotItems[i] = attachTrait(new PatternCatalystItems());
            slotFluids[i] = attachTrait(new PatternCatalystTanks());
            slotCircuits[i] = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.NONE))
                    .setFilter(IntCircuitBehaviour::isIntegratedCircuit).shouldSearchContent(false)
                    .shouldDropInventoryInWorld(false);
            patternRevisions[i] = initialRevision;
        }
        getMainNode().addService(ICraftingProvider.class, this);
        this.shareInventory = attachTrait(catalyst ? new PatternCatalystItems() :
                new NotifiableItemStackHandler(9, IO.IN, IO.NONE));
        this.shareTank = attachTrait(new NotifiableFluidTank(9, 8 * FluidType.BUCKET_VOLUME, IO.IN, IO.NONE));
        this.internalRecipeHandler = new InternalSlotRecipeHandler(this, internalInventory);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) {
            if (patternRevisions.length != internalInventory.length) {
                patternRevisions = new long[internalInventory.length];
                Arrays.fill(patternRevisions, GTValues.RNG.nextLong());
            }
            detailsSlotMap.clear();
            for (int i = 0; i < patternInventory.getSlots(); i++) {
                var pattern = patternInventory.getStackInSlot(i);
                internalInventory[i].paused = isSlotPaused(i);
                var patternDetails = PatternDetailsHelper.decodePattern(pattern, getLevel());
                internalInventory[i].details = patternDetails;
                if (patternDetails != null) detailsSlotMap.putIfAbsent(patternDetails, internalInventory[i]);
            }
            queuePatternSync();
        }
    }

    @Override
    public void onUnload() {
        for (var proxy : new ReferenceArrayList<>(proxyMachines)) proxy.bufferUnloaded(this);
        super.onUnload();
    }

    public long getPatternRevision(int index) {
        return patternRevisions[index];
    }

    @Override
    public ObjectList<RecipeHandlerList> getRecipeHandlers() {
        return internalRecipeHandler.getSlotHandlers();
    }

    @Override
    public boolean isWorkingEnabled() {
        return true;
    }

    public void setCustomName(String newName) {
        if (customName.equals(newName)) {
            return;
        }
        customName = newName;
        syncDataHolder.markClientSyncFieldDirty("customName");
        queuePatternSync();
    }

    @Override
    public void setWorkingEnabled(boolean ignored) {}

    @Override
    protected boolean shouldSubscribe() {
        return super.shouldSubscribe() && needPatternSync;
    }

    protected void queuePatternSync() {
        needPatternSync = true;
        updateInventorySubscription();
    }

    @Override
    public void autoIO() {
        if (needPatternSync && isOnline()) {
            needPatternSync = false;
            ICraftingProvider.requestUpdate(getMainNode());
        }
        updateInventorySubscription();
    }

    public void addProxy(MEPatternBufferProxyPartMachine proxy) {
        if (proxies.add(proxy.getBlockPos())) onFieldWrite(false, true);
        proxyMachines.add(proxy);
    }

    public void removeProxy(MEPatternBufferProxyPartMachine proxy) {
        if (proxies.remove(proxy.getBlockPos())) onFieldWrite(false, true);
        proxyMachines.remove(proxy);
    }

    @UnmodifiableView
    public ReferenceSet<MEPatternBufferProxyPartMachine> getProxies() {
        var level = getLevel();
        if (level == null) {
            return ReferenceSets.unmodifiable(proxyMachines);
        }
        var resolvedProxies = new ReferenceOpenHashSet<MEPatternBufferProxyPartMachine>();
        var stalePositions = new ObjectOpenHashSet<BlockPos>();
        for (var pos : new ObjectArrayList<>(proxies)) {
            if (!level.hasChunkAt(pos)) continue;
            MetaMachine machine = MetaMachine.getMachine(level, pos);
            if (machine instanceof MEPatternBufferProxyPartMachine proxy) {
                if (proxy.getBuffer() == this) {
                    resolvedProxies.add(proxy);
                } else {
                    stalePositions.add(pos);
                }
            } else if (machine != null) {
                stalePositions.add(pos);
            }
        }
        if (proxies.removeAll(stalePositions)) onFieldWrite(false, true);
        proxyMachines.clear();
        proxyMachines.addAll(resolvedProxies);
        return ReferenceSets.unmodifiable(proxyMachines);
    }

    private void refundAllContents() {
        for (InternalSlot internalSlot : internalInventory) {
            internalSlot.refund();
        }
    }

    @VisibleForTesting
    public void onPatternChange(int index) {
        if (isRemote()) return;

        refreshPattern(index, true);
    }

    // AE includes custom data in pattern identity. Editing its options must keep the slot's live inputs.
    private void refreshPattern(int index, boolean replaced) {
        var internalInv = internalInventory[index];
        var newPattern = patternInventory.getStackInSlot(index);
        internalInv.paused = isSlotPaused(index);
        var newPatternDetails = PatternDetailsHelper.decodePattern(newPattern, getLevel());
        var oldPatternDetails = internalInv.details;
        internalInv.details = newPatternDetails;
        if (oldPatternDetails != null && detailsSlotMap.remove(oldPatternDetails, internalInv)) {
            for (var other : internalInventory) {
                if (other != internalInv && oldPatternDetails.equals(other.details)) {
                    detailsSlotMap.put(oldPatternDetails, other);
                    break;
                }
            }
        }
        if (newPatternDetails != null) detailsSlotMap.putIfAbsent(newPatternDetails, internalInv);
        if (replaced && !Objects.equals(oldPatternDetails, newPatternDetails)) {
            patternRevisions[index]++;
            syncDataHolder.markClientSyncFieldDirty("patternRevisions");
            if (oldPatternDetails != null) internalInv.refund();
            internalInv.onContentsChanged();
        }

        queuePatternSync();
    }

    //////////////////////////////////////
    // ********** GUI ***********//
    //////////////////////////////////////

    public int getPageWidth() {
        return MEPatternBufferPageElement.WIDTH;
    }

    public int getPageHeight() {
        return Math.max(70, MEPatternBufferPageElement.height(patternInventory.getSlots()));
    }

    @RPCMethod
    public void setMEPatternBufferName(String name) {
        setCustomName(name);
    }

    @RPCMethod
    public void refundMEPatternBufferContents() {
        refundAllContents();
    }

    public int getMEPatternBufferShareTankCount() {
        return shareTank.getStorages().length;
    }

    @RPCMethod
    public void clickMEPatternBufferShareTank(RPCSender sender, int tankIndex, boolean shiftDown) {
        if (tankIndex < 0 || tankIndex >= getMEPatternBufferShareTankCount()) return;
        var player = sender.asPlayer();
        new FluidContainerSlotInteraction(shareTank.getStorages()[tankIndex], true, true)
                .click(player, shiftDown);
    }

    @Override
    public ObjectList<IPatternDetails> getAvailablePatterns() {
        var available = new ObjectArrayList<IPatternDetails>(detailsSlotMap.size());
        detailsSlotMap.forEach((details, slot) -> {
            if (!slot.paused) available.add(details);
        });
        return available;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        if (!isFormed() || !getMainNode().isActive() || !detailsSlotMap.containsKey(patternDetails) ||
                !checkInput(inputHolder)) {
            return false;
        }

        var slot = detailsSlotMap.get(patternDetails);
        if (slot != null && !slot.paused) {
            slot.pushPattern(patternDetails, inputHolder);
            return true;
        }
        return false;
    }

    @Override
    public boolean isBusy() {
        return false;
    }

    protected final boolean checkInput(KeyCounter[] inputHolder) {
        for (KeyCounter input : inputHolder) {
            for (var key : input.keySet()) {
                if (!(key instanceof AEItemKey || key instanceof AEFluidKey)) return false;
            }
        }
        return true;
    }

    @Override
    public @Nullable IGrid getGrid() {
        return getMainNode().getGrid();
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        return internalPatternInventory;
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        // Has controller
        if (isFormed()) {
            MultiblockControllerMachine controller = getControllers().first();
            MultiblockMachineDefinition controllerDefinition = controller.getDefinition();
            // has customName
            if (!customName.isEmpty()) {
                return new PatternContainerGroup(
                        AEItemKey.of(controllerDefinition.asStack()),
                        Component.literal(customName),
                        Collections.emptyList());
            } else {
                ItemStack circuitStack = circuitInventory.storage.getStackInSlot(0);
                int circuitConfiguration = circuitStack.isEmpty() ? -1 :
                        IntCircuitBehaviour.getCircuitConfiguration(circuitStack);

                Component groupName = circuitConfiguration != -1 ?
                        Component.translatable(controllerDefinition.getDescriptionId())
                                .append(" - " + circuitConfiguration) :
                        Component.translatable(controllerDefinition.getDescriptionId());

                return new PatternContainerGroup(
                        AEItemKey.of(controllerDefinition.asStack()), groupName, Collections.emptyList());
            }
        } else {
            if (!customName.isEmpty()) {
                return new PatternContainerGroup(
                        AEItemKey.of(GTAEMachines.ME_PATTERN_BUFFER.getItem()),
                        Component.literal(customName),
                        Collections.emptyList());
            } else {
                return new PatternContainerGroup(
                        AEItemKey.of(GTAEMachines.ME_PATTERN_BUFFER.getItem()),
                        GTAEMachines.ME_PATTERN_BUFFER.get().getDefinition().getItem().getDescription(),
                        Collections.emptyList());
            }
        }
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        patternInventory.dropInventoryInWorld(getLevel(), getBlockPos());
    }

    @Override
    public InteractionResult onDataStickShiftUse(Player player, ItemStack dataStick) {
        dataStick.set(GTDataComponents.DATA_COPY_POS, getBlockPos());
        return InteractionResult.SUCCESS;
    }

    public record BufferData(Object2LongMap<ItemStack> items, Object2LongMap<FluidStack> fluids) {}

    public BufferData mergeInternalSlots() {
        var items = new Object2LongOpenCustomHashMap<>(ItemStackStrategy.comparingAllButCount());
        var fluids = new Object2LongOpenHashMap<FluidStack>();
        for (InternalSlot slot : internalInventory) {
            slot.itemInventory.object2LongEntrySet().fastForEach(e -> items.addTo(e.getKey(), e.getLongValue()));
            slot.fluidInventory.object2LongEntrySet().fastForEach(e -> fluids.addTo(e.getKey(), e.getLongValue()));
        }
        return new BufferData(items, fluids);
    }

    public class InternalSlot {

        static {
            ContextualFieldCodec<InternalSlot> codec = InternalSlot::codec;
            FieldCodecs.registerContextual(InternalSlot.class, codec);
        }

        /** Decodes both inventories before replacing the live slot and invalidates its cached views once. */
        public static Codec<InternalSlot> codec(Context<InternalSlot> context) {
            return RecordCodecBuilder.create(instance -> instance.group(
                    amountCodec(ItemStack.OPTIONAL_CODEC).listOf().fieldOf("items")
                            .forGetter((InternalSlot slot) -> slot.itemInventory.object2LongEntrySet().stream()
                                    .map(entry -> Pair.of(entry.getKey(), entry.getLongValue())).toList()),
                    amountCodec(FluidStack.OPTIONAL_CODEC).listOf().fieldOf("fluids")
                            .forGetter((InternalSlot slot) -> slot.fluidInventory.object2LongEntrySet().stream()
                                    .map(entry -> Pair.of(entry.getKey(), entry.getLongValue())).toList()))
                    .apply(instance, (items, fluids) -> {
                        InternalSlot slot = Objects.requireNonNull(context.currentValue(),
                                "Pattern buffer internal slot must be initialized");
                        slot.itemInventory.clear();
                        for (Pair<ItemStack, Long> item : items) {
                            slot.itemInventory.put(item.getFirst(), item.getSecond().longValue());
                        }
                        slot.fluidInventory.clear();
                        for (Pair<FluidStack, Long> fluid : fluids) {
                            slot.fluidInventory.put(fluid.getFirst(), fluid.getSecond().longValue());
                        }
                        slot.onContentsChanged();
                        return slot;
                    }));
        }

        private static <T> Codec<Pair<T, Long>> amountCodec(Codec<T> stackCodec) {
            return RecordCodecBuilder.create(instance -> instance.group(
                    stackCodec.fieldOf("stack").forGetter(Pair<T, Long>::getFirst),
                    Codec.LONG.fieldOf("amount").forGetter(Pair<T, Long>::getSecond))
                    .apply(instance, Pair::of));
        }

        @Getter
        @Setter
        private Runnable onContentsChanged = () -> {};
        private boolean paused;
        private @Nullable IPatternDetails details;

        public boolean enabled() {
            return !paused;
        }

        private final Object2LongOpenCustomHashMap<ItemStack> itemInventory = new Object2LongOpenCustomHashMap<>(
                ItemStackStrategy.comparingAllButCount());
        private final Object2LongOpenCustomHashMap<FluidStack> fluidInventory = new Object2LongOpenCustomHashMap<>(
                FluidStackStrategy.comparingAllButAmount());
        private @Nullable ObjectList<Object> itemStacks;
        private @Nullable ObjectList<Object> fluidStacks;

        public InternalSlot() {}

        public boolean isItemEmpty() {
            return itemInventory.isEmpty();
        }

        public boolean isFluidEmpty() {
            return fluidInventory.isEmpty();
        }

        public Object2LongOpenCustomHashMap<ItemStack> getItemInventoryForSerialization() {
            return itemInventory;
        }

        public Object2LongOpenCustomHashMap<FluidStack> getFluidInventoryForSerialization() {
            return fluidInventory;
        }

        public void onContentsChanged() {
            itemStacks = null;
            fluidStacks = null;
            onFieldWrite(false, true);
            onContentsChanged.run();
        }

        private void add(AEKey what, long amount) {
            if (amount <= 0L) return;
            if (what instanceof AEItemKey itemKey) {
                var stack = itemKey.toStack();
                itemInventory.addTo(stack, amount);
            } else if (what instanceof AEFluidKey fluidKey) {
                var stack = fluidKey.toStack(1);
                fluidInventory.addTo(stack, amount);
            }
        }

        // The recipe index needs one representative per key. Extraction always reads the exact map count.
        public ObjectList<Object> itemContents() {
            if (itemStacks == null) {
                var stacks = new ObjectArrayList<Object>(itemInventory.size());
                itemInventory.object2LongEntrySet().fastForEach(entry -> stacks
                        .add(entry.getKey().copyWithCount(MathUtils.saturatedCast(entry.getLongValue()))));
                itemStacks = stacks;
            }
            return itemStacks;
        }

        public ObjectList<Object> fluidContents() {
            if (fluidStacks == null) {
                var stacks = new ObjectArrayList<Object>(fluidInventory.size());
                fluidInventory.object2LongEntrySet().fastForEach(entry -> stacks
                        .add(entry.getKey().copyWithAmount(MathUtils.saturatedCast(entry.getLongValue()))));
                fluidStacks = stacks;
            }
            return fluidStacks;
        }

        public long itemAmount() {
            return total(itemInventory);
        }

        public long fluidAmount() {
            return total(fluidInventory);
        }

        private static long total(Object2LongOpenCustomHashMap<?> inventory) {
            long total = 0;
            for (var it = inventory.values().iterator(); it.hasNext();) {
                total = MathUtils.saturatedAddNonNegative(total, it.nextLong());
            }
            return total;
        }

        public void refund() {
            var network = getMainNode().getGrid();
            if (network != null) {
                MEStorage networkInv = network.getStorageService().getInventory();
                var energy = network.getEnergyService();

                for (var it = itemInventory.object2LongEntrySet().iterator(); it.hasNext();) {
                    var entry = it.next();
                    var stack = entry.getKey();
                    var count = entry.getLongValue();
                    if (stack.isEmpty() || count == 0) {
                        it.remove();
                        continue;
                    }

                    var key = AEItemKey.of(stack);
                    if (key == null) continue;

                    long inserted = StorageHelper.poweredInsert(energy, networkInv, key, count, actionSource);
                    if (inserted > 0) {
                        count -= inserted;
                        if (count == 0) it.remove();
                        else entry.setValue(count);
                    }
                }

                for (var it = fluidInventory.object2LongEntrySet().iterator(); it.hasNext();) {
                    var entry = it.next();
                    var stack = entry.getKey();
                    var amount = entry.getLongValue();
                    if (stack.isEmpty() || amount == 0) {
                        it.remove();
                        continue;
                    }

                    var key = AEFluidKey.of(stack);
                    if (key == null) continue;

                    long inserted = StorageHelper.poweredInsert(energy, networkInv, key, amount, actionSource);
                    if (inserted > 0) {
                        amount -= inserted;
                        if (amount == 0) it.remove();
                        else entry.setValue(amount);
                    }
                }
                onContentsChanged();
            }
        }

        public void pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
            patternDetails.pushInputsToExternalInventory(inputHolder, this::add);
            onContentsChanged();
        }

        public List<SizedIngredient> handleItemInternal(List<SizedIngredient> left, boolean simulate) {
            boolean preview = simulate && left.size() > 1;
            var inventory = preview ? itemInventory.clone() : itemInventory;
            boolean changed = false;
            for (var it = left.listIterator(); it.hasNext();) {
                var ingredient = it.next();
                var item = ingredient.ingredient();
                int amount = ingredient.count();
                if (item.getCustomIngredient() instanceof IntProviderIngredient provider) {
                    item = provider.getInner();
                    amount = simulate ? provider.getCountProvider().getMaxValue() :
                            provider.getCountProvider().sample(GTValues.RNG);
                }
                if (amount <= 0 || item.hasNoItems()) {
                    it.remove();
                    continue;
                }
                int remaining = (int) extract(inventory, item, amount, !simulate || preview);
                changed |= remaining < amount;
                if (remaining == 0) it.remove();
                else if (remaining < amount || item != ingredient.ingredient())
                    it.set(new SizedIngredient(item, remaining));
            }
            if (!simulate && changed) onContentsChanged();
            return left;
        }

        public List<SizedFluidIngredient> handleFluidInternal(List<SizedFluidIngredient> left, boolean simulate) {
            boolean preview = simulate && left.size() > 1;
            var inventory = preview ? fluidInventory.clone() : fluidInventory;
            boolean changed = false;
            for (var it = left.listIterator(); it.hasNext();) {
                var ingredient = it.next();
                var fluid = ingredient.ingredient();
                int amount = ingredient.amount();
                if (fluid instanceof IntProviderFluidIngredient provider) {
                    fluid = provider.getInner();
                    amount = simulate ? provider.getCountProvider().getMaxValue() :
                            provider.getCountProvider().sample(GTValues.RNG);
                }
                if (amount <= 0 || fluid.hasNoFluids()) {
                    it.remove();
                    continue;
                }
                int remaining = (int) extract(inventory, fluid, amount, !simulate || preview);
                changed |= remaining < amount;
                if (remaining == 0) it.remove();
                else if (remaining < amount || fluid != ingredient.ingredient())
                    it.set(new SizedFluidIngredient(fluid, remaining));
            }
            if (!simulate && changed) onContentsChanged();
            return left;
        }

        public List<Content> extractItems(List<Content> demands, boolean simulate) {
            return extractBulk(itemInventory, demands, simulate,
                    entry -> ((SizedIngredient) entry.content).ingredient());
        }

        public List<Content> extractFluids(List<Content> demands, boolean simulate) {
            return extractBulk(fluidInventory, demands, simulate,
                    entry -> ((SizedFluidIngredient) entry.content).ingredient());
        }

        private <K> List<Content> extractBulk(Object2LongOpenCustomHashMap<K> stock, List<Content> demands,
                                              boolean simulate, Function<Content, Predicate<K>> matcher) {
            if (stock.isEmpty()) return demands;
            boolean preview = simulate && demands.size() > 1;
            var inventory = preview ? stock.clone() : stock;
            ObjectArrayList<Content> left = null;
            boolean changed = false;
            for (var demand : demands) {
                long amount = demand.amount();
                long remaining = extract(inventory, matcher.apply(demand), amount, !simulate || preview);
                changed |= remaining < amount;
                if (remaining == 0) continue;
                if (left == null) left = new ObjectArrayList<>(demands.size());
                left.add(remaining == amount ? demand : demand.withAmount(remaining));
            }
            if (!simulate && changed) onContentsChanged();
            return left == null ? List.of() : left;
        }

        // Keys are unit stacks. Quantities live exclusively in the map, including in a multi-entry preview.
        private static <K> long extract(Object2LongOpenCustomHashMap<K> inventory, Predicate<K> matches,
                                        long remaining, boolean update) {
            for (var it = inventory.object2LongEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                long count = entry.getLongValue();
                if (count <= 0 || !matches.test(entry.getKey())) continue;
                long taken = Math.min(count, remaining);
                if (update) {
                    if (taken == count) it.remove();
                    else entry.setValue(count - taken);
                }
                remaining -= taken;
                if (remaining == 0) break;
            }
            return remaining;
        }
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        Player player = shell.getOpeningPlayer();
        MachineUIHolder holder = shell.getHolder(this);
        return new MEPatternBufferPageElement(MEPatternBufferPartMachine.this, player.level(), holder);
    }

    @Override
    protected void modeChanged() {
        queuePatternSync();
    }

    private CompoundTag settings(int index) {
        return patternInventory.getStackInSlot(index).getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag();
    }

    private boolean validSlot(int index, long revision) {
        return index >= 0 && index < internalInventory.length && patternRevisions[index] == revision &&
                patternInventory.getStackInSlot(index).getItem() instanceof EncodedPatternItem<?>;
    }

    public boolean isSlotPaused(int index) {
        return !patternInventory.getStackInSlot(index).isEmpty() && settings(index).getBoolean("gtpm:paused");
    }

    public String recipeId(int index) {
        return settings(index).getString("gtpm:recipe");
    }

    protected final @Nullable GTRecipeType lookupType(ResourceLocation id) {
        var holder = getLevel().getRecipeManager().byKey(id).orElse(null);
        return holder != null && holder.value().getType() instanceof GTRecipeType type ? type : null;
    }

    public @Nullable ResourceLocation routeRecipe(int index, MEPatternPartMachine entry) {
        return lockedRecipe(index, entry);
    }

    public @Nullable ResourceLocation lockedRecipe(int index, MEPatternPartMachine entry) {
        var tag = settings(index);
        if (tag.getBoolean("gtpm:unlocked")) return null;
        String value = tag.getString("gtpm:recipe");
        if (value.isEmpty()) return null;
        var id = ResourceLocation.tryParse(value);
        var mode = entry.selectedMode();
        if (id == null || mode != null && lookupType(id) != mode) return null;
        return id;
    }

    public @Nullable GTRecipeType slotMode(int index, MEPatternPartMachine entry) {
        var selected = entry.selectedMode();
        if (selected != null) return selected;
        var locked = lockedRecipe(index, entry);
        return locked == null ? null : lookupType(locked);
    }

    @RPCMethod
    public void configurePatternRecipe(int index, long revision, String value, boolean lock) {
        if (!validSlot(index, revision) || value.length() > 256) return;
        if (!value.isEmpty()) {
            var id = ResourceLocation.tryParse(value);
            if (id == null || lock && lookupType(id) == null || !lock && !value.equals(recipeId(index))) return;
            value = id.toString();
        }
        var tag = settings(index);
        if (value.isEmpty()) tag.remove("gtpm:recipe");
        else tag.putString("gtpm:recipe", value);
        if (lock || value.isEmpty()) tag.remove("gtpm:unlocked");
        else tag.putBoolean("gtpm:unlocked", true);
        updatePattern(index, tag);
    }

    @RPCMethod
    public void setPatternPaused(int index, long revision, boolean paused) {
        if (!validSlot(index, revision)) return;
        var tag = settings(index);
        if (paused) tag.putBoolean("gtpm:paused", true);
        else tag.remove("gtpm:paused");
        updatePattern(index, tag);
    }

    private void updatePattern(int index, CompoundTag tag) {
        var stack = patternInventory.getStackInSlot(index).copy();
        if (tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        patternInventory.setStackInSlot(index, stack);
        refreshPattern(index, false);
        internalInventory[index].onContentsChanged();
        invalidateMatches();
        for (var proxy : proxyMachines) proxy.invalidateMatches();
        onFieldWrite(false, true);
    }

    @RPCMethod
    public void clickPatternItem(RPCSender sender, int index, long revision, int slot) {
        if (!validSlot(index, revision) || slot < 0 || slot >= 9) return;
        var menu = sender.asPlayer().containerMenu;
        var carried = menu.getCarried();
        var storage = slotItems[index].storage;
        if (carried.isEmpty()) menu.setCarried(storage.extractItem(slot, 64, false));
        else menu.setCarried(storage.insertItem(slot, carried, false));
    }

    @RPCMethod
    public void clickPatternFluid(RPCSender sender, int index, long revision, int slot, boolean shiftDown) {
        if (!validSlot(index, revision) || slot < 0 || slot >= 9) return;
        new FluidContainerSlotInteraction(slotFluids[index].getStorages()[slot], true, true)
                .click(sender.asPlayer(), shiftDown);
    }

    @RPCMethod
    public void configurePatternCircuit(int index, long revision, int value) {
        if (!validSlot(index, revision) || value < -1 || value > 32 || !isCircuitSlotEnabled()) return;
        slotCircuits[index].setStackInSlot(0, value < 0 ? ItemStack.EMPTY : IntCircuitBehaviour.stack(value));
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        Player player = configuratorPanel.getPlayer();

        configuratorPanel.attachConfigurators(new ButtonConfigurator(
                GuiTextures.group(GuiTextures.BUTTON, GuiTextures.REFUND_OVERLAY), event -> {
                    if (player.level().isClientSide()) {
                        rpcToServer("refundMEPatternBufferContents");
                    }
                }).setTooltips(List.of(Component.translatable("gui.gtpm.refund_all.desc"))));
        if (isCircuitSlotEnabled()) {
            configuratorPanel.attachConfigurators(new CircuitFancyConfigurator(
                    MEPatternBufferPartMachine.this));
        }
        configuratorPanel.attachConfigurators(new FancyInvConfigurator(
                shareInventory.storage, Component.translatable("gui.gtpm.share_inventory.title"))
                .setTooltips(List.of(
                        Component.translatable("gui.gtpm.share_inventory.desc.0"),
                        Component.translatable("gui.gtpm.share_inventory.desc.1"))));
        configuratorPanel.attachConfigurators(new FancyTankConfigurator(
                shareTank.getStorages(), Component.translatable("gui.gtpm.share_tank.title"))
                .setTankClickHandler((tankIndex, event) -> {
                    if (!player.level().isClientSide() ||
                            FluidUtil.getFluidHandler(player.containerMenu.getCarried()).isEmpty()) {
                        return false;
                    }
                    rpcToServer("clickMEPatternBufferShareTank", tankIndex, event.isShiftDown());
                    return true;
                })
                .setTooltips(List.of(
                        Component.translatable("gui.gtpm.share_tank.desc.0"),
                        Component.translatable("gui.gtpm.share_inventory.desc.1"))));
    }
}
