package com.modularmc.gtpm.integration.ae2.slot;

import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec;
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec.Context;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;

import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * An export only slot to hold {@link appeng.api.stacks.GenericStack}
 */
public abstract class ExportOnlyAESlot implements IConfigurableSlot {

    static {
        ContextualFieldCodec<ExportOnlyAESlot> codec = ExportOnlyAESlot::codec;
        FieldCodecs.registerContextual(ExportOnlyAESlot.class, codec);
    }

    /** Replaces a complete decoded slot state without exposing a half-updated state to its listener. */
    public static <T extends ExportOnlyAESlot> Codec<T> codec(Context<T> context) {
        return RecordCodecBuilder.create(instance -> instance.group(
                GenericStack.CODEC.optionalFieldOf("config").forGetter((T slot) -> Optional.ofNullable(slot.config)),
                GenericStack.CODEC.optionalFieldOf("stock").forGetter((T slot) -> Optional.ofNullable(slot.stock)))
                .apply(instance, (config, stock) -> {
                    T slot = Objects.requireNonNull(context.currentValue(), "AE export slot must be initialized");
                    GenericStack requestedConfig = config.orElse(null);
                    GenericStack requestedStock = stock.orElse(null);
                    if (!Objects.equals(slot.config, requestedConfig) || !Objects.equals(slot.stock, requestedStock)) {
                        slot.config = requestedConfig;
                        slot.stock = requestedStock;
                        slot.onContentsChanged.run();
                    }
                    return slot;
                }));
    }

    @Getter
    @Setter
    protected Runnable onContentsChanged = () -> {};

    @Getter
    @Setter
    @Nullable
    protected GenericStack config;
    @Getter
    @Setter
    @Nullable
    protected GenericStack stock;

    public ExportOnlyAESlot(@Nullable GenericStack config, @Nullable GenericStack stock) {
        this.config = config;
        this.stock = stock;
    }

    public ExportOnlyAESlot() {
        this(null, null);
    }

    @Nullable
    public GenericStack requestStack() {
        if (this.stock != null && this.stock.amount() <= 0) {
            this.stock = null;
        }
        if (this.config == null || (this.stock != null && !this.config.what().matches(this.stock))) {
            return null;
        }
        if (this.stock == null) {
            return copy(this.config);
        }
        if (this.stock.amount() <= this.config.amount()) {
            return copy(this.config, this.config.amount() - this.stock.amount());
        }
        return null;
    }

    @Nullable
    public GenericStack exceedStack() {
        if (this.stock != null && this.stock.amount() <= 0) {
            this.stock = null;
        }
        if (this.config == null && this.stock != null) {
            return copy(this.stock);
        }
        if (this.config != null && this.stock != null) {
            if (this.config.what().matches(this.stock) && this.config.amount() < this.stock.amount()) {
                return copy(this.stock, this.stock.amount() - this.config.amount());
            }
            if (!this.config.what().matches(this.stock)) {
                return copy(this.stock);
            }
        }
        return null;
    }

    /** Debits local stock. Stocking slots override this to debit the live network instead. */
    protected long extractAmount(long amount, boolean simulate) {
        if (stock == null) return 0;
        long taken = Math.min(amount, stock.amount());
        if (!simulate && taken > 0) setStock(taken == stock.amount() ? null : copy(stock, stock.amount() - taken));
        return taken;
    }

    protected final long extractFromNetwork(MEStorage storage, IActionSource source, long amount, boolean simulate) {
        if (config == null || stock == null || !config.what().matches(stock)) return 0;
        var key = config.what();
        long taken = storage.extract(key, amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, source);
        if (!simulate && taken > 0) {
            long remaining = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, source);
            setStock(remaining == 0 ? null : new GenericStack(key, remaining));
        }
        return taken;
    }

    /** Simulate cumulative requests against live AE storage so two ingredients cannot claim the same stock. */
    public static List<Content> extractBulk(ExportOnlyAESlot[] inventory, List<Content> demands, boolean simulate) {
        long[] reserved = simulate && demands.size() > 1 ? new long[inventory.length] : null;
        ObjectArrayList<Content> left = null;
        for (var demand : demands) {
            long amount = demand.amount();
            long remaining = amount;
            for (int i = 0; i < inventory.length && remaining > 0; i++) {
                var slot = inventory[i];
                var stock = slot.stock;
                if (stock == null) continue;
                long held = reserved == null ? 0 : reserved[i];
                if (stock.amount() <= held) continue;
                if (demand.content instanceof SizedIngredient item) {
                    if (!(stock.what() instanceof AEItemKey key) || !item.ingredient().test(key.toStack())) continue;
                } else if (!(stock.what() instanceof AEFluidKey key) ||
                        !((SizedFluidIngredient) demand.content).ingredient().test(key.toStack(1)))
                    continue;
                long request = held + Math.min(remaining, stock.amount() - held);
                long taken = slot.extractAmount(request, simulate);
                if (taken <= held) continue;
                if (reserved != null) reserved[i] = taken;
                remaining -= taken - held;
            }
            if (remaining == 0) continue;
            if (left == null) left = new ObjectArrayList<>(demands.size());
            left.add(remaining == amount ? demand : demand.withAmount(remaining));
        }
        return left == null ? List.of() : left;
    }

    protected abstract void addStack(GenericStack stack);

    public static GenericStack copy(GenericStack stack) {
        return new GenericStack(stack.what(), stack.amount());
    }

    public static GenericStack copy(GenericStack stack, long amount) {
        return new GenericStack(stack.what(), amount);
    }
}
