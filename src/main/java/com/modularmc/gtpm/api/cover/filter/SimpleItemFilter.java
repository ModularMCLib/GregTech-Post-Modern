package com.modularmc.gtpm.api.cover.filter;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTPhantomItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTToggleButtonElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.common.data.GTDataComponents;

import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static com.modularmc.gtpm.api.gui.UITemplate.setBounds;

public class SimpleItemFilter implements ItemFilter {

    public static final Codec<SimpleItemFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("is_blacklist").forGetter(val -> val.isBlackList),
            Codec.BOOL.fieldOf("ignore_components").forGetter(val -> val.ignoreNbt),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("matches").forGetter(val -> Arrays.stream(val.matches).toList()))
            .apply(instance, SimpleItemFilter::new));

    static {
        FieldCodecs.register(SimpleItemFilter.class, CODEC);
    }

    @Getter
    protected boolean isBlackList;
    @Getter
    protected boolean ignoreNbt;
    @Getter
    protected ItemStack[] matches = new ItemStack[9];

    protected Consumer<SimpleItemFilter> itemWriter = filter -> {};
    protected Consumer<SimpleItemFilter> onUpdated = filter -> itemWriter.accept(filter);

    @Getter
    protected int maxStackSize = 1;

    private final List<GTPhantomItemSlotElement> matchSlots = new ArrayList<>();

    protected SimpleItemFilter() {
        Arrays.fill(matches, ItemStack.EMPTY);
    }

    public SimpleItemFilter(boolean isBlackList, boolean ignoreNbt, List<ItemStack> matches) {
        this.isBlackList = isBlackList;
        this.ignoreNbt = ignoreNbt;
        this.matches = matches.toArray(ItemStack[]::new);
        if (this.matches.length < 9) {
            this.matches = Arrays.copyOf(this.matches, 9);
            Arrays.fill(this.matches, matches.size(), 9, ItemStack.EMPTY);
        }
    }

    public static SimpleItemFilter loadFilter(ItemStack itemStack) {
        var config = itemStack.get(GTDataComponents.SIMPLE_ITEM_FILTER);
        var handler = config == null ? new SimpleItemFilter() : config.copyConfig();
        handler.itemWriter = filter -> itemStack.set(GTDataComponents.SIMPLE_ITEM_FILTER, filter.copyConfig());
        return handler;
    }

    private SimpleItemFilter copyConfig() {
        return new SimpleItemFilter(isBlackList, ignoreNbt, Arrays.stream(matches).map(ItemStack::copy).toList());
    }

    @Override
    public void setOnUpdated(Consumer<ItemFilter> onUpdated) {
        this.onUpdated = filter -> {
            this.itemWriter.accept(filter);
            onUpdated.accept(filter);
        };
    }

    @Override
    public boolean isBlank() {
        return !isBlackList && !ignoreNbt && Arrays.stream(matches).allMatch(ItemStack::isEmpty);
    }

    public void setBlackList(boolean blackList) {
        isBlackList = blackList;
        onUpdated.accept(this);
    }

    public void setIgnoreNbt(boolean ingoreNbt) {
        this.ignoreNbt = ingoreNbt;
        onUpdated.accept(this);
    }

    @Override
    public UIElement openConfigurator(int x, int y) {
        return openConfigurator(x, y, () -> true);
    }

    @Override
    public UIElement openConfigurator(int x, int y, BooleanSupplier canEdit) {
        UIElement group = new UIElement();
        var matchEdit = group.addRPCEvent(RPCEventBuilder.simple(Integer.class, ItemStack.class, (index, stack) -> {
            if (canEdit.getAsBoolean()) syncMatchSlot(index, stack);
        }));
        var optionEdit = group.addRPCEvent(RPCEventBuilder.simple(Boolean.class, Boolean.class, (blacklist, value) -> {
            if (canEdit.getAsBoolean()) setOption(blacklist, value);
        }));
        group.addChild(openConfigurator(0, 0, matchEdit::send, optionEdit::send));
        return setBounds(group, x, y, 18 * 3 + 25, 18 * 3);
    }

    UIElement openConfigurator(int x, int y, BiConsumer<Integer, ItemStack> matchEdit,
                               BiConsumer<Boolean, Boolean> optionEdit) {
        UIElement group = new UIElement();
        setBounds(group, x, y, 18 * 3 + 25, 18 * 3);
        matchSlots.clear();
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                int index = i * 3 + j;
                group.addChild(createMatchSlot(index, i * 18, j * 18, matchEdit));
            }
        }
        group.addChild(createToggleButton(18 * 3 + 5, 0, GuiTextures.BUTTON_BLACKLIST, true, optionEdit));
        group.addChild(createToggleButton(18 * 3 + 5, 20, GuiTextures.BUTTON_FILTER_NBT, false, optionEdit));
        return group;
    }

    private GTPhantomItemSlotElement createMatchSlot(int index, int x, int y,
                                                     BiConsumer<Integer, ItemStack> matchEdit) {
        GTPhantomItemSlotElement slot = new GTPhantomItemSlotElement(() -> matches[index], stack -> {
            syncMatchSlot(index, stack);
            if (GTPM.isClientThread()) matchEdit.accept(index, stack);
        }, () -> maxStackSize).enableCursorInput();
        matchSlots.add(slot);
        setBounds(slot, x, y, 18, 18);
        return slot;
    }

    void syncMatchSlot(int index, ItemStack stack) {
        if (index < 0 || index >= matches.length) return;
        matches[index] = stack.copyWithCount(Math.min(stack.getCount(), maxStackSize));
        onUpdated.accept(this);
    }

    void setOption(boolean blacklist, boolean value) {
        if (blacklist) setBlackList(value);
        else setIgnoreNbt(value);
    }

    private GTToggleButtonElement createToggleButton(int x, int y, IGuiTexture texture,
                                                     boolean blacklist, BiConsumer<Boolean, Boolean> optionEdit) {
        return new GTToggleButtonElement(x, y, 20, 20, texture,
                blacklist ? this::isBlackList : this::isIgnoreNbt, value -> {
                    setOption(blacklist, value);
                    if (GTPM.isClientThread()) optionEdit.accept(blacklist, value);
                });
    }

    @Override
    public boolean test(ItemStack itemStack) {
        return testItemCount(itemStack) > 0;
    }

    @Override
    public int testItemCount(ItemStack itemStack) {
        int totalItemCount = getTotalConfiguredItemCount(itemStack);

        if (isBlackList) {
            return (totalItemCount > 0) ? 0 : Integer.MAX_VALUE;
        }

        return totalItemCount;
    }

    public int getTotalConfiguredItemCount(ItemStack itemStack) {
        long totalCount = 0;
        for (var candidate : matches) {
            boolean sameItem = ignoreNbt ? ItemStack.isSameItem(candidate, itemStack) :
                    ItemStack.isSameItemSameComponents(candidate, itemStack);
            if (sameItem) totalCount += Math.min(candidate.getCount(), maxStackSize);
        }

        return (int) Math.min(totalCount, Integer.MAX_VALUE);
    }

    /** Sets the active per-slot limit without overwriting the saved match counts. */
    public void setMaxStackSize(int maxStackSize) {
        maxStackSize = Math.max(0, maxStackSize);
        if (this.maxStackSize == maxStackSize) return;
        this.maxStackSize = maxStackSize;

        for (GTPhantomItemSlotElement slot : matchSlots) {
            slot.refreshFromSupplier();
        }
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SimpleItemFilter that)) return false;

        if (isBlackList != that.isBlackList || ignoreNbt != that.ignoreNbt || matches.length != that.matches.length)
            return false;
        for (int i = 0; i < matches.length; i++) {
            if (!ItemStack.matches(matches[i], that.matches[i])) return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int result = Boolean.hashCode(isBlackList);
        result = 31 * result + Boolean.hashCode(ignoreNbt);
        for (ItemStack match : matches) {
            result = 31 * result + ItemStack.hashItemAndComponents(match);
            result = 31 * result + match.getCount();
        }
        return result;
    }
}
