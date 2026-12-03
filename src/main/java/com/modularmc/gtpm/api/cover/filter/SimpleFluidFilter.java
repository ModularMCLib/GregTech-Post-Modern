package com.modularmc.gtpm.api.cover.filter;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTPhantomFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTToggleButtonElement;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.common.data.GTDataComponents;

import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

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

public class SimpleFluidFilter implements FluidFilter {

    public static final Codec<SimpleFluidFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("is_blacklist").forGetter(val -> val.isBlackList),
            Codec.BOOL.fieldOf("ignore_components").forGetter(val -> val.ignoreNbt),
            FluidStack.OPTIONAL_CODEC.listOf().fieldOf("matches").forGetter(val -> Arrays.stream(val.matches).toList()))
            .apply(instance, SimpleFluidFilter::new));

    static {
        FieldCodecs.register(SimpleFluidFilter.class, CODEC);
    }
    @Getter
    protected boolean isBlackList;
    @Getter
    protected boolean ignoreNbt;
    @Getter
    protected FluidStack[] matches = new FluidStack[9];

    protected Consumer<SimpleFluidFilter> itemWriter = filter -> {};
    protected Consumer<SimpleFluidFilter> onUpdated = filter -> itemWriter.accept(filter);

    @Getter
    protected int maxStackSize = 1;

    private final List<GTPhantomFluidSlotElement> fluidSlots = new ArrayList<>();

    protected SimpleFluidFilter() {
        Arrays.fill(matches, FluidStack.EMPTY);
    }

    protected SimpleFluidFilter(boolean isBlackList, boolean ignoreNbt, List<FluidStack> matches) {
        this.isBlackList = isBlackList;
        this.ignoreNbt = ignoreNbt;
        this.matches = matches.toArray(FluidStack[]::new);
        if (this.matches.length < 9) {
            this.matches = Arrays.copyOf(this.matches, 9);
            Arrays.fill(this.matches, matches.size(), 9, FluidStack.EMPTY);
        }
    }

    public static SimpleFluidFilter loadFilter(ItemStack itemStack) {
        var config = itemStack.get(GTDataComponents.SIMPLE_FLUID_FILTER);
        var handler = config == null ? new SimpleFluidFilter() : config.copyConfig();
        handler.itemWriter = filter -> itemStack.set(GTDataComponents.SIMPLE_FLUID_FILTER, filter.copyConfig());
        return handler;
    }

    private SimpleFluidFilter copyConfig() {
        return new SimpleFluidFilter(isBlackList, ignoreNbt, Arrays.stream(matches).map(FluidStack::copy).toList());
    }

    @Override
    public void setOnUpdated(Consumer<FluidFilter> onUpdated) {
        this.onUpdated = filter -> {
            this.itemWriter.accept(filter);
            onUpdated.accept(filter);
        };
    }

    @Override
    public boolean isBlank() {
        return !isBlackList && !ignoreNbt && Arrays.stream(matches).allMatch(FluidStack::isEmpty);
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
        var matchEdit = group.addRPCEvent(RPCEventBuilder.simple(Integer.class, FluidStack.class, (index, stack) -> {
            if (canEdit.getAsBoolean()) syncMatchSlot(index, stack);
        }));
        var optionEdit = group.addRPCEvent(RPCEventBuilder.simple(Boolean.class, Boolean.class, (blacklist, value) -> {
            if (canEdit.getAsBoolean()) setOption(blacklist, value);
        }));
        group.addChild(openConfigurator(0, 0, matchEdit::send, optionEdit::send));
        return setBounds(group, x, y, 18 * 3 + 25, 18 * 3);
    }

    UIElement openConfigurator(int x, int y, BiConsumer<Integer, FluidStack> matchEdit,
                               BiConsumer<Boolean, Boolean> optionEdit) {
        UIElement group = new UIElement();
        setBounds(group, x, y, 18 * 3 + 25, 18 * 3);
        fluidSlots.clear();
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

    private GTPhantomFluidSlotElement createMatchSlot(int index, int x, int y,
                                                      BiConsumer<Integer, FluidStack> matchEdit) {
        GTPhantomFluidSlotElement slot = new GTPhantomFluidSlotElement(() -> matches[index], stack -> {
            if (syncMatchSlot(index, stack) && GTPM.isClientThread()) matchEdit.accept(index, stack);
        }, () -> maxStackSize).enableCursorInput();
        fluidSlots.add(slot);
        setBounds(slot, x, y, 18, 18);
        return slot;
    }

    boolean syncMatchSlot(int index, FluidStack fluidStack) {
        if (index < 0 || index >= matches.length) return false;
        int amount = Math.min(fluidStack.getAmount(), maxStackSize);
        FluidStack previous = matches[index];
        // A wheel event at the active limit can submit the unchanged visible amount.
        if (amount == 0 ? previous.isEmpty() :
                amount == Math.min(previous.getAmount(), maxStackSize) &&
                        FluidStack.isSameFluidSameComponents(previous, fluidStack)) {
            return false;
        }
        matches[index] = amount == 0 ? FluidStack.EMPTY : fluidStack.copyWithAmount(amount);
        onUpdated.accept(this);
        return true;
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
    public boolean test(FluidStack other) {
        return testFluidAmount(other) > 0L;
    }

    @Override
    public int testFluidAmount(FluidStack fluidStack) {
        int totalFluidAmount = getTotalConfiguredFluidAmount(fluidStack);

        if (isBlackList) {
            return (totalFluidAmount > 0) ? 0 : Integer.MAX_VALUE;
        }

        return totalFluidAmount;
    }

    public int getTotalConfiguredFluidAmount(FluidStack fluidStack) {
        long totalAmount = 0;
        for (var candidate : matches) {
            boolean sameFluid = ignoreNbt ? FluidStack.isSameFluid(candidate, fluidStack) :
                    FluidStack.isSameFluidSameComponents(candidate, fluidStack);
            if (sameFluid) totalAmount += Math.min(candidate.getAmount(), maxStackSize);
        }

        return (int) Math.min(totalAmount, Integer.MAX_VALUE);
    }

    /** Sets the active per-slot limit without overwriting the saved match amounts. */
    public void setMaxStackSize(int maxStackSize) {
        maxStackSize = Math.max(0, maxStackSize);
        if (this.maxStackSize == maxStackSize) return;
        this.maxStackSize = maxStackSize;

        for (GTPhantomFluidSlotElement slot : fluidSlots) {
            slot.refreshFromSupplier();
        }
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SimpleFluidFilter that)) return false;

        if (isBlackList != that.isBlackList || ignoreNbt != that.ignoreNbt || matches.length != that.matches.length)
            return false;
        for (int i = 0; i < matches.length; i++) {
            if (!FluidStack.matches(matches[i], that.matches[i])) return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int result = Boolean.hashCode(isBlackList);
        result = 31 * result + Boolean.hashCode(ignoreNbt);
        for (FluidStack match : matches) {
            result = 31 * result + FluidStack.hashFluidAndComponents(match);
            result = 31 * result + match.getAmount();
        }
        return result;
    }
}
