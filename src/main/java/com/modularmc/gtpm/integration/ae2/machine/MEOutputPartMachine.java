package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.fancy.ConfiguratorPanel;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.fancyconfigurator.WorkingEnabledConfigurator;
import com.modularmc.gtpm.api.machine.trait.MachineTraitType;
import com.modularmc.gtpm.api.machine.trait.NotifiableRecipeHandlerTrait;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.delivery.BufferedRecipeOutput;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.integration.ae2.machine.feature.IGridConnectedMachine;
import com.modularmc.gtpm.integration.ae2.utils.KeyStorage;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualItemHeightMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.VirtualScrollerView;
import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

import java.util.Collections;
import java.util.List;

@TransVariants(keyPrefix = "gtpm.gui",
               value = {
                       @Variant(id = "me_network.offline",
                                source = "Network Status: §4Offline§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "网络状态：§4离线§r")),
                       @Variant(id = "me_network.online",
                                source = "Network Status: §2Online§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "网络状态：§2在线§r")),
                       @Variant(id = "waiting_list",
                                source = "Sending Queue:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "发送队列：")),
               })
public abstract class MEOutputPartMachine extends MEPartMachine implements IGridConnectedMachine {

    private static final int PAGE_WIDTH = 170;
    private static final int PAGE_HEIGHT = 74;

    @SaveField
    @SyncToClient
    private final KeyStorage internalBuffer = new KeyStorage();

    protected int outputPriority() {
        return 0;
    }

    protected MEOutputPartMachine(BlockEntityCreationInfo info, boolean items, boolean fluids) {
        super(info, IO.OUT);
        var itemPort = items ? attachTrait(new ItemOutput()) : null;
        var fluidPort = fluids ? attachTrait(new FluidOutput()) : null;
        internalBuffer.setOnContentsChanged(() -> {
            if (itemPort != null) itemPort.notifyListeners();
            if (fluidPort != null) fluidPort.notifyListeners();
            syncDataHolder.markClientSyncFieldDirty("internalBuffer");
            onFieldWrite(false, true);
            updateInventorySubscription();
        });
    }

    @Override
    public void onLoad() {
        super.onLoad();
        getHandlerList().setColor(getPaintingColor());
    }

    @Override
    public void onPaintingColorChanged(int color) {
        getHandlerList().setColor(color, true);
    }

    @Override
    public void onMachineDestroyed() {
        var grid = getMainNode().getGrid();
        if (grid != null && !internalBuffer.isEmpty()) {
            internalBuffer.insertInventory(grid.getStorageService().getInventory(), actionSource);
        }
        super.onMachineDestroyed();
    }

    @Override
    protected boolean shouldSubscribe() {
        return super.shouldSubscribe() && !internalBuffer.isEmpty();
    }

    @Override
    public void autoIO() {
        if (!shouldSyncME() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid != null) internalBuffer.insertInventory(grid.getStorageService().getInventory(), actionSource);
    }

    private UIElement createWaitingList() {
        var view = new VirtualScrollerView<KeyStorage.Entry>() {

            private List<KeyStorage.Entry> displayed = List.of();

            @Override
            public void screenTick() {
                var current = internalBuffer.getEntries();
                if (current != displayed) {
                    displayed = current;
                    setItems(current);
                }
                super.screenTick();
            }
        };
        UITemplate.setBounds(view, 5, 20, 158, 54);
        view.scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO).horizontalScrollDisplay(ScrollDisplay.NEVER)
                .adaptiveWidth(false).adaptiveHeight(false).minScrollPixel(18).maxScrollPixel(18));
        view.virtualScrollerViewStyle(style -> style.itemHeightMode(VirtualItemHeightMode.FIXED)
                .estimatedItemHeight(18).overscanPixels(18));
        view.viewPort.layout(layout -> layout.paddingAll(0));
        view.viewPort.style(style -> style.backgroundTexture(IGuiTexture.EMPTY));
        view.setItemUIProvider(this::createWaitingRow);
        return view;
    }

    private UIElement createWaitingRow(KeyStorage.Entry entry) {
        UIElement row = UITemplate.setBounds(new UIElement(), 0, 0, 158, 18);
        GTImageElement amountBackground = new GTImageElement(18, 0, 140, 18,
                GuiTextures.NUMBER_BACKGROUND);
        amountBackground.setAllowHitTest(false);
        row.addChild(amountBackground);

        if (entry.key() instanceof AEItemKey itemKey) {
            GTItemSlotElement item = new GTItemSlotElement()
                    .setCanPutItems(false)
                    .setCanTakeItems(false)
                    .setIngredientIO(IngredientIO.NONE)
                    .setBackgroundTexture(GuiTextures.SLOT)
                    .setOnAddedTooltips((slot, tooltips) -> tooltips.add(
                            Component.literal(String.format("%,d", entry.amount()))));
            item.setItem(itemKey.toStack(1), false);
            row.addChild(UITemplate.setBounds(item, 0, 0, 18, 18));
        } else if (entry.key() instanceof AEFluidKey fluidKey) {
            GTFluidSlotElement fluid = new GTFluidSlotElement()
                    .setFluid(fluidKey.toStack(1))
                    .setCapacity(1)
                    .setShowAmount(false)
                    .setAllowClickFilled(false)
                    .setAllowClickDrained(false)
                    .setIngredientIO(IngredientIO.NONE)
                    .setBackgroundTexture(GuiTextures.FLUID_SLOT)
                    .setOnAddedTooltips((slot, tooltips) -> tooltips.add(
                            Component.literal(String.format("%,d mB", entry.amount()))));
            row.addChild(UITemplate.setBounds(fluid, 0, 0, 18, 18));
        }
        String suffix = entry.key() instanceof AEFluidKey ? " mB" : "";
        GTLabelElement amount = new GTLabelElement(21, 0, 134, 18,
                Component.literal(String.format("x%,d", entry.amount()) + suffix))
                .setTextColor(-1)
                .setTextShadow(true)
                .setTextAlignHorizontal(Horizontal.LEFT)
                .setTextAlignVertical(Vertical.CENTER);
        amount.setAllowHitTest(false);
        row.addChild(amount);
        return row;
    }

    private Component networkStatus() {
        return Component.translatable(isOnline ?
                "gtpm.gui.me_network.online" : "gtpm.gui.me_network.offline");
    }

    private abstract class OutputPort<T, K extends AEKey> extends NotifiableRecipeHandlerTrait<T>
                                     implements BufferedRecipeOutput<T, K> {

        @Override
        public int getPriority() {
            return outputPriority();
        }

        @Override
        public IO getHandlerIO() {
            return IO.OUT;
        }

        @Override
        public int getSize() {
            return 1;
        }

        @Override
        public long acceptOutput(K key, long amount) {
            return internalBuffer.addOutput(key, amount);
        }

        @Override
        public List<T> handleRecipeInner(IO io, GTRecipe recipe, List<T> left, boolean simulate) {
            return io == IO.OUT ? route(left, simulate) : left;
        }

        @Override
        public List<Object> getContents() {
            return Collections.emptyList();
        }

        @Override
        public double getTotalContentAmount() {
            return 0;
        }
    }

    private final class ItemOutput extends OutputPort<SizedIngredient, AEItemKey> {

        private static final MachineTraitType<ItemOutput> TYPE = new MachineTraitType<>(ItemOutput.class);

        @Override
        public MachineTraitType<ItemOutput> getTraitType() {
            return TYPE;
        }

        @Override
        public RecipeCapability<SizedIngredient> getCapability() {
            return ItemRecipeCapability.CAP;
        }

        @Override
        public AEItemKey outputKey(SizedIngredient resource) {
            var ingredient = resource.ingredient();
            if (ingredient.getCustomIngredient() instanceof IntProviderIngredient provider) {
                ingredient = provider.getInner();
            }
            var stacks = ingredient.getItems();
            return stacks.length == 0 || stacks[0].isEmpty() ? null : AEItemKey.of(stacks[0]);
        }
    }

    private final class FluidOutput extends OutputPort<SizedFluidIngredient, AEFluidKey> {

        private static final MachineTraitType<FluidOutput> TYPE = new MachineTraitType<>(FluidOutput.class);

        @Override
        public MachineTraitType<FluidOutput> getTraitType() {
            return TYPE;
        }

        @Override
        public RecipeCapability<SizedFluidIngredient> getCapability() {
            return FluidRecipeCapability.CAP;
        }

        @Override
        public AEFluidKey outputKey(SizedFluidIngredient resource) {
            var ingredient = resource.ingredient();
            if (ingredient instanceof IntProviderFluidIngredient provider) ingredient = provider.getInner();
            var stacks = ingredient.getStacks();
            return stacks.length == 0 || stacks[0].isEmpty() ? null : AEFluidKey.of(stacks[0]);
        }
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        UIElement root = UITemplate.setBounds(new UIElement(), 0, 0, PAGE_WIDTH, PAGE_HEIGHT);
        root.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE));

        GTLabelElement status = new GTLabelElement(5, 0, 160, 10, networkStatus()) {

            @Override
            public void screenTick() {
                setValue(MEOutputPartMachine.this.networkStatus());
                super.screenTick();
            }
        };
        status.setId("me_network_status");
        root.addChild(status);
        GTLabelElement title = new GTLabelElement(5, 10, 160, 10,
                Component.translatable("gtpm.gui.waiting_list"));
        title.setId("me_output_waiting_list_label");
        root.addChild(title);
        root.addChild(createWaitingList());
        return root;
    }

    @Override
    public int getPageWidth() {
        return PAGE_WIDTH;
    }

    @Override
    public int getPageHeight() {
        return PAGE_HEIGHT;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        configuratorPanel.attachConfigurators(new WorkingEnabledConfigurator(
                MEOutputPartMachine.this));
    }
}
