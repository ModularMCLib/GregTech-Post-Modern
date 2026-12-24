package com.modularmc.gtpm.integration.ae2.gui.element;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTPhantomItemSlotElement;
import com.modularmc.gtpm.core.mixins.FluidStackAccessor;
import com.modularmc.gtpm.integration.ae2.machine.MENormalInputPartMachine;
import com.modularmc.gtpm.integration.ae2.machine.METagInputPartMachine;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.mmclutils.utils.NumberUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Paired marks and live amounts. The quantity editor only exists while editing one marked slot. */
public final class MEInputPage extends UIElement {

    private final MENormalInputPartMachine machine;
    private final Player player;
    private int selectedSlot = -1;
    private UIElement editor;

    public MEInputPage(MENormalInputPartMachine machine, Player player) {
        this.machine = machine;
        this.player = player;
        UITemplate.setBounds(this, 0, 0, machine.getPageWidth(), machine.getPageHeight());
        style(style -> style.backgroundTexture(GuiTextures.BACKGROUND_INVERSE).overflowVisible(true));
        addChild(new GTLabelElement(3, 0, 144, 10) {

            @Override
            public void screenTick() {
                setValue(Component
                        .translatable(
                                machine.isOnline() ? "gtpm.gui.me_network.online" : "gtpm.gui.me_network.offline"));
                super.screenTick();
            }
        });
        int columns = machine.size() / 2;
        for (int i = 0; i < machine.size(); i++) {
            int x = 3 + i % columns * 18;
            int y = 10 + i / columns * 38;
            addChild(machine.isFluid() ? new FluidConfigSlot(i, x, y) : new ItemConfigSlot(i, x, y));
        }
    }

    private void closeEditor() {
        if (editor != null) removeChild(editor);
        selectedSlot = -1;
        editor = null;
    }

    private void edit(int i) {
        closeEditor();
        var config = machine.slot(i).getConfig();
        if (config == null || machine.isStocking() || machine.isAutoPull()) return;
        selectedSlot = i;
        boolean request = machine.canRequestCrafting();
        int width = request ? 150 : 104;
        int x = getPositionX() + machine.getPageWidth() + width + 14 < getModularUI().getScreenWidth() ?
                machine.getPageWidth() + 10 : (machine.getPageWidth() - width) / 2;
        editor = UITemplate.setBounds(new UIElement(), x, x > 100 ? 0 : (i < 8 ? 45 : -4), width, request ? 60 : 44);
        editor.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
        var label = Component.translatable("gtpm.gui.config_slot.amount");
        if (machine.isFluid()) label.append(" (mB)");
        editor.addChild(new GTLabelElement(6, 6, 76, 10, label));
        var close = new GTButtonElement(width - 19, 4, 14, 14, GuiTextures.BUTTON, event -> closeEditor());
        close.addChild(new GTLabelElement(3, 2, 8, 10, Component.literal("×")));
        editor.addChild(close);
        editor.addChild(new GTIntInputElement(6, 21, width - 12, 16,
                () -> MathUtils
                        .saturatedCast(machine.slot(i).getConfig() == null ? 1 : machine.slot(i).getConfig().amount()),
                value -> requestAmount(i, config, value)).setMin(1).setMax(Integer.MAX_VALUE));
        if (request) {
            editor.addChild(new GTLabelElement(6, 41, 138, 12) {

                @Override
                public void screenTick() {
                    var slot = machine.slot(i);
                    var stock = slot.getStock();
                    long held = stock != null && config.what().equals(stock.what()) ? stock.amount() : 0;
                    long need = slot.getConfig() == null ? 0 : Math.max(0, slot.getConfig().amount() - held);
                    setValue(Component.translatable(machine.requesting(i) ? "gtpm.gui.me_request.crafting" :
                            "gtpm.gui.me_request.remaining", held, need));
                    super.screenTick();
                }
            });
        }
        addChild(editor);
    }

    private void showTags(int i, UIEvent event) {
        var stack = machine.slot(i).getConfig();
        if (event.button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || stack == null ||
                !(machine instanceof METagInputPartMachine tagPart))
            return;
        closeEditor();
        var tags = stack.what() instanceof AEItemKey item ? item.getItem().builtInRegistryHolder().tags()
                .map(tag -> tag.location().toString()).sorted().collect(ObjectArrayList.toList()) :
                ((AEFluidKey) stack.what()).getFluid().builtInRegistryHolder().tags()
                        .map(tag -> tag.location().toString()).sorted().collect(ObjectArrayList.toList());
        if (tags.isEmpty()) return;
        selectedSlot = i;
        int x = getPositionX() + machine.getPageWidth() + 168 <= getModularUI().getScreenWidth() ?
                machine.getPageWidth() + 8 : 4;
        editor = UITemplate.setBounds(new UIElement(), x, 0, 160, 80);
        editor.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
        editor.addChild(new GTLabelElement(6, 6, 124, 10, Component.translatable("gtpm.gui.me_tag.filter")));
        editor.addChild(new GTButtonElement(140, 3, 14, 14, GuiTextures.BUTTON, ev -> closeEditor())
                .setText(Component.literal("×")));
        int[] top = { 0 };
        for (int j = 0; j < Math.min(3, tags.size()); j++) {
            int offset = j;
            var choice = new GTButtonElement(6, 19 + j * 18, 148, 18, GuiTextures.BUTTON, ev -> {
                tagPart.rpcToServer("configureTag", ev.isShiftDown(), tags.get(top[0] + offset));
                closeEditor();
            });
            choice.addEventListener(UIEvents.TICK,
                    ev -> choice.setText(Component.literal("#" + tags.get(top[0] + offset))));
            editor.addChild(choice);
        }
        editor.addEventListener(UIEvents.MOUSE_WHEEL, ev -> {
            top[0] = Math.clamp(top[0] + (ev.deltaY > 0 ? -1 : 1), 0, Math.max(0, tags.size() - 3));
            ev.stopImmediatePropagation();
            ev.hasHandler = true;
        }, true);
        addChild(editor);
        event.stopImmediatePropagation();
        event.hasHandler = true;
    }

    private void requestAmount(int i, GenericStack config, int amount) {
        if (amount < 1 || machine.isStocking() || machine.isAutoPull()) return;
        machine.setMEConfigAmount(i, config.what(), amount);
        machine.rpcToServer("setMEConfigAmount", i, config.what(), amount);
    }

    public final class ItemConfigSlot extends UIElement {

        @Getter
        private final int index;
        private final ConfigItemElement configElement;
        private final StockItemElement stockElement;

        public ItemConfigSlot(int index, int x, int y) {
            this.index = index;
            UITemplate.setBounds(this, x, y, 18, 36);

            this.configElement = new ConfigItemElement();
            this.stockElement = new StockItemElement();
            UITemplate.setBounds(configElement, 0, 0, 18, 18);
            UITemplate.setBounds(stockElement, 0, 18, 18, 18);
            configElement.setId("me_item_config_" + index);
            stockElement.setId("me_item_stock_" + index);
            addChildren(configElement, stockElement);

            GTImageElement selection = new GTImageElement(0, 0, 18, 18, GuiTextures.SELECT_BOX)
                    .setVisibleSupplier(() -> selectedSlot == index);
            selection.setAllowHitTest(false);
            addChild(selection);
            addChild(createConfigAmountLabel());
            addChild(createStockAmountLabel());
        }

        /** Returns the upper phantom config element for direct event verification. */
        public GTPhantomItemSlotElement getConfigElement() {
            return configElement;
        }

        /** Returns the lower read-only stock element for direct event verification. */
        public GTItemSlotElement getStockElement() {
            return stockElement;
        }

        private GTLabelElement createConfigAmountLabel() {
            GTLabelElement label = new GTLabelElement(1, 7, 16, 10) {

                @Override
                public void screenTick() {
                    GenericStack config = machine.slot(index).getConfig();
                    setValue(config == null || machine.isStocking() ? Component.empty() :
                            Component.literal(FormattingUtil.formatNumberReadable(config.amount(), false)));
                    super.screenTick();
                }
            }.setTextColor(-1)
                    .setTextShadow(true)
                    .setTextAlignHorizontal(Horizontal.RIGHT)
                    .setTextAlignVertical(Vertical.BOTTOM)
                    .setFontSize(4.5f);
            label.setVisible(!machine.isStocking());
            label.setId("me_item_config_amount_" + index);
            label.setAllowHitTest(false);
            return label;
        }

        private GTLabelElement createStockAmountLabel() {
            GTLabelElement label = new GTLabelElement(1, 25, 16, 10) {

                @Override
                public void screenTick() {
                    GenericStack stock = machine.slot(index).getStock();
                    setValue(stock == null ? Component.empty() : Component.literal(
                            FormattingUtil.formatNumberReadable(stock.amount(), false)));
                    super.screenTick();
                }
            }.setTextColor(-1)
                    .setTextShadow(true)
                    .setTextAlignHorizontal(Horizontal.RIGHT)
                    .setTextAlignVertical(Vertical.BOTTOM)
                    .setFontSize(4.5f);
            label.setId("me_item_stock_amount_" + index);
            label.setAllowHitTest(false);
            return label;
        }

        private ItemStack displayConfigItem() {
            GenericStack config = machine.slot(index).getConfig();
            return config == null ? ItemStack.EMPTY : displayItem(config, 1);
        }

        private ItemStack displayStockItem() {
            GenericStack stock = machine.slot(index).getStock();
            return stock == null ? ItemStack.EMPTY : displayItem(stock, 1);
        }

        private ItemStack displayItem(GenericStack stack, int amount) {
            return ((AEItemKey) stack.what()).toStack(amount);
        }

        private void sendSetConfig(ItemStack item) {
            if (!machine.isRemote() || machine.isAutoPull()) return;
            machine.slot(index)
                    .setConfig(item.isEmpty() ? null : new GenericStack(AEItemKey.of(item), item.getCount()));
            machine.rpcToServer("setMEItemConfig", index, item);
        }

        private void handleConfigClick(UIEvent event) {
            if (!machine.isRemote()) return;
            if (machine.isAutoPull()) {
                showTags(index, event);
                return;
            }
            boolean handled = false;
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                sendSetConfig(ItemStack.EMPTY);
                closeEditor();
                handled = true;
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && !machine.isStocking()) {
                edit(index);
                handled = true;
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                ItemStack carried = player.containerMenu.getCarried();
                if (!carried.isEmpty()) {
                    sendSetConfig(carried);
                    handled = true;
                }
            }
            if (handled) {
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }

        private void handleConfigWheel(UIEvent event) {
            GenericStack config = machine.slot(index).getConfig();
            if (!machine.isRemote() || machine.isStocking() || machine.isAutoPull() || config == null ||
                    event.deltaY == 0)
                return;
            long current = config.amount();
            long amount = event.isCtrlDown() ? (event.deltaY > 0 ? current * 2 : current / 2) :
                    current + (event.deltaY > 0 ? 1 : -1);
            if (amount < 1 || amount > Integer.MAX_VALUE) return;
            requestAmount(index, config, (int) amount);
            event.stopImmediatePropagation();
            event.hasHandler = true;
        }

        private void handleStockClick(UIEvent event) {
            GenericStack stock = machine.slot(index).getStock();
            if (event.button != GLFW.GLFW_MOUSE_BUTTON_LEFT || machine.isStocking() || stock == null ||
                    !machine.isRemote() || !player.containerMenu.getCarried().isEmpty())
                return;
            machine.rpcToServer("pickupMEItemConfigStock", index, ((AEItemKey) stock.what()).toStack(1));
            event.stopImmediatePropagation();
            event.hasHandler = true;
        }

        private final class ConfigItemElement extends GTPhantomItemSlotElement {

            private ConfigItemElement() {
                setItemSupplier(ItemConfigSlot.this::displayConfigItem);
                setItemConsumer(ItemConfigSlot.this::sendSetConfig);
                setMaxStackSizeSupplier(() -> Integer.MAX_VALUE);
                setCanPutItems(false);
                setCanTakeItems(false);
                setOnAddedTooltips((slot, tooltips) -> tooltips.addAll(configOperationTooltips()));
                addEventListener(UIEvents.MOUSE_DOWN, ItemConfigSlot.this::handleConfigClick);
                addEventListener(UIEvents.MOUSE_WHEEL, ItemConfigSlot.this::handleConfigWheel);
                refresh();
            }

            @Override
            public void screenTick() {
                refresh();
                super.screenTick();
            }

            @Override
            protected void onHoverTooltips(UIEvent event) {
                if (getValue().isEmpty()) {
                    event.hoverTooltips = new HoverTooltips(configOperationTooltips(), null, null, null);
                    return;
                }
                super.onHoverTooltips(event);
            }

            private List<Component> configOperationTooltips() {
                if (machine.isAutoPull()) {
                    return List.of(
                            Component.translatable("gtpm.gui.config_slot"),
                            Component.translatable("gtpm.gui.config_slot.auto_pull_managed"));
                }
                if (machine.isStocking()) {
                    return List.of(
                            Component.translatable("gtpm.gui.config_slot"),
                            Component.translatable("gtpm.gui.config_slot.set_only"),
                            Component.translatable("gtpm.gui.config_slot.remove"));
                }
                return List.of(
                        Component.translatable("gtpm.gui.config_slot"),
                        Component.translatable("gtpm.gui.config_slot.set"),
                        Component.translatable("gtpm.gui.config_slot.scroll"),
                        Component.translatable("gtpm.gui.config_slot.remove"));
            }

            private void refresh() {
                setBackgroundTexture(machine.isAutoPull() ?
                        GuiTextures.group(GuiTextures.SLOT_DARK, GuiTextures.CONFIG_ARROW_DARK) :
                        GuiTextures.group(GuiTextures.SLOT, GuiTextures.CONFIG_ARROW));
                setItem(displayConfigItem(), false);
            }
        }

        private final class StockItemElement extends GTItemSlotElement {

            private StockItemElement() {
                setBackgroundTexture(GuiTextures.SLOT_DARK);
                setCanPutItems(false);
                setCanTakeItems(false);
                setOnAddedTooltips((slot, tooltips) -> {
                    GenericStack stock = machine.slot(index).getStock();
                    if (stock != null) {
                        tooltips.add(Component.literal(NumberUtils.formatGrouped(stock.amount())));
                    }
                });
                addEventListener(UIEvents.MOUSE_DOWN, ItemConfigSlot.this::handleStockClick);
                refresh();
            }

            @Override
            public void screenTick() {
                refresh();
                super.screenTick();
            }

            private void refresh() {
                setItem(displayStockItem(), false);
            }
        }
    }

    public final class FluidConfigSlot extends UIElement {

        @Getter
        private final int index;
        private final ConfigFluidElement configElement;
        private final StockFluidElement stockElement;

        public FluidConfigSlot(int index, int x, int y) {
            this.index = index;
            UITemplate.setBounds(this, x, y, 18, 36);

            this.configElement = new ConfigFluidElement();
            this.stockElement = new StockFluidElement();
            UITemplate.setBounds(configElement, 0, 0, 18, 18);
            UITemplate.setBounds(stockElement, 0, 18, 18, 18);
            configElement.setId("me_fluid_config_" + index);
            stockElement.setId("me_fluid_stock_" + index);
            addChildren(configElement, stockElement);

            GTImageElement selection = new GTImageElement(0, 0, 18, 18, GuiTextures.SELECT_BOX)
                    .setVisibleSupplier(() -> selectedSlot == index);
            selection.setAllowHitTest(false);
            addChild(selection);
            addChild(createStockAmountLabel());
        }

        /**
         * Returns the upper phantom config element for direct event verification.
         */
        public GTFluidSlotElement getConfigElement() {
            return configElement;
        }

        /**
         * Returns the lower read-only stock element for direct event verification.
         */
        public GTFluidSlotElement getStockElement() {
            return stockElement;
        }

        private GTLabelElement createStockAmountLabel() {
            GTLabelElement label = new GTLabelElement(1, 25, 16, 10) {

                @Override
                public void screenTick() {
                    GenericStack stock = machine.slot(index).getStock();
                    setValue(stock == null ? Component.empty() : Component.literal(
                            FormattingUtil.formatNumberReadable(stock.amount(), true,
                                    FormattingUtil.DECIMAL_FORMAT_0F, "B")));
                    super.screenTick();
                }
            }.setTextColor(-1)
                    .setTextShadow(true)
                    .setTextAlignHorizontal(Horizontal.RIGHT)
                    .setTextAlignVertical(Vertical.BOTTOM)
                    .setFontSize(4.5f);
            label.setAllowHitTest(false);
            return label;
        }

        private FluidStack displayFluid(GenericStack stack) {
            return ((AEFluidKey) stack.what()).toStack(MathUtils.saturatedCast(stack.amount()));
        }

        private void sendSetConfig(FluidStack fluid) {
            if (!machine.isRemote() || machine.isAutoPull()) return;
            FluidStack value = normalizeGhostFluid(fluid);
            machine.slot(index)
                    .setConfig(value.isEmpty() ? null : new GenericStack(AEFluidKey.of(value), value.getAmount()));
            machine.rpcToServer("setMEFluidConfig", index, value);
        }

        private FluidStack normalizeGhostFluid(FluidStack fluid) {
            if (fluid == FluidStack.EMPTY) {
                return FluidStack.EMPTY;
            }
            var rawFluid = ((FluidStackAccessor) (Object) fluid).getRawFluid();
            if (rawFluid == Fluids.EMPTY) {
                return FluidStack.EMPTY;
            }
            if (fluid.getAmount() > 0) {
                return fluid.copy();
            }
            FluidStack normalized = new FluidStack(rawFluid, FluidType.BUCKET_VOLUME);
            normalized.applyComponents(fluid.getComponents());
            return normalized;
        }

        private void handleConfigClick(UIEvent event) {
            if (!machine.isRemote()) return;
            if (machine.isAutoPull()) {
                showTags(index, event);
                return;
            }
            boolean handled = false;
            if (event.button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                sendSetConfig(FluidStack.EMPTY);
                closeEditor();
                handled = true;
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && !machine.isStocking()) {
                edit(index);
                handled = true;
            } else if (event.button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                var carriedFluid = FluidUtil.getFluidContained(player.containerMenu.getCarried());
                if (carriedFluid.isPresent()) {
                    sendSetConfig(carriedFluid.get());
                    handled = true;
                }
            }
            if (handled) {
                event.stopImmediatePropagation();
                event.hasHandler = true;
            }
        }

        private void handleConfigWheel(UIEvent event) {
            GenericStack config = machine.slot(index).getConfig();
            if (!machine.isRemote() || machine.isStocking() || machine.isAutoPull() || config == null ||
                    event.deltaY == 0)
                return;
            long current = config.amount();
            long amount = event.isCtrlDown() ? (event.deltaY > 0 ? current * 2 : current / 2) :
                    current + (event.deltaY > 0 ? 1 : -1);
            if (amount < 1 || amount > Integer.MAX_VALUE) return;
            requestAmount(index, config, (int) amount);
            event.stopImmediatePropagation();
            event.hasHandler = true;
        }

        private void handleStockClick(UIEvent event) {
            if (event.button != GLFW.GLFW_MOUSE_BUTTON_LEFT || machine.isStocking() ||
                    machine.slot(index).getStock() == null ||
                    !machine.isRemote() || FluidUtil.getFluidHandler(player.containerMenu.getCarried()).isEmpty())
                return;
            machine.rpcToServer("clickFluidHatchSlot", index, event.isShiftDown());
            event.stopImmediatePropagation();
            event.hasHandler = true;
        }

        private final class ConfigFluidElement extends GTFluidSlotElement {

            private boolean refreshing;

            private ConfigFluidElement() {
                setAllowClickFilled(false);
                setAllowClickDrained(false);
                setOnAddedTooltips((slot, tooltips) -> {
                    tooltips.add(Component.translatable("gtpm.gui.config_slot"));
                    if (machine.isAutoPull()) {
                        tooltips.add(Component.translatable("gtpm.gui.config_slot.auto_pull_managed"));
                    } else if (machine.isStocking()) {
                        tooltips.add(Component.translatable("gtpm.gui.config_slot.set_only"));
                        tooltips.add(Component.translatable("gtpm.gui.config_slot.remove"));
                    } else {
                        tooltips.add(Component.translatable("gtpm.gui.config_slot.set"));
                        tooltips.add(Component.translatable("gtpm.gui.config_slot.scroll"));
                        tooltips.add(Component.translatable("gtpm.gui.config_slot.remove"));
                    }
                });
                addEventListener(UIEvents.MOUSE_DOWN, FluidConfigSlot.this::handleConfigClick);
                addEventListener(UIEvents.MOUSE_WHEEL, FluidConfigSlot.this::handleConfigWheel);
                xeiPhantom();
                refresh();
            }

            @Override
            public ConfigFluidElement setFluid(FluidStack fluid) {
                if (refreshing) {
                    super.setFluid(fluid);
                } else {
                    sendSetConfig(fluid);
                }
                return this;
            }

            @Override
            public void screenTick() {
                refresh();
                super.screenTick();
            }

            private void refresh() {
                GenericStack config = machine.slot(index).getConfig();
                setBackgroundTexture(machine.isAutoPull() ?
                        GuiTextures.group(GuiTextures.SLOT_DARK, GuiTextures.CONFIG_ARROW_DARK) :
                        GuiTextures.group(GuiTextures.FLUID_SLOT, GuiTextures.CONFIG_ARROW));
                setShowAmount(!machine.isStocking());
                refreshing = true;
                super.setFluid(config == null ? FluidStack.EMPTY : displayFluid(config));
                refreshing = false;
            }
        }

        private final class StockFluidElement extends GTFluidSlotElement {

            private StockFluidElement() {
                setBackgroundTexture(GuiTextures.SLOT_DARK);
                setAllowClickFilled(false);
                setAllowClickDrained(false);
                setOnAddedTooltips((slot, tooltips) -> {
                    GenericStack stock = machine.slot(index).getStock();
                    if (stock != null) {
                        tooltips.add(Component.literal(NumberUtils.formatGrouped(stock.amount()) + " mB"));
                    }
                });
                addEventListener(UIEvents.MOUSE_DOWN, FluidConfigSlot.this::handleStockClick);
                refresh();
            }

            @Override
            public void screenTick() {
                refresh();
                super.screenTick();
            }

            private void refresh() {
                GenericStack stock = machine.slot(index).getStock();
                setFluid(stock == null ? FluidStack.EMPTY : displayFluid(stock));
            }
        }
    }
}
