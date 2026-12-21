package com.modularmc.gtpm.api.multiblock;

import com.modularmc.gtpm.api.block.IFilterType;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.common.block.CleanroomFilterType;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ToLongFunction;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

/** Typed pattern fact. Register effects once and keep their handles for the recipe path. */
@NullMarked
@RequiredArgsConstructor
public class StructureTier<T> {

    public static final CoilTier COIL = new CoilTier();
    public static final StructureTier<IFilterType> FILTER = new StructureTier<>(REGISTRATE, "FilterType",
            CleanroomFilterType.FILTER_CASING);

    private final GTRegistrate owner;
    @Getter
    private final String key;
    @Getter
    private final T fallback;
    private final ObjectArrayList<TierEffect<T>> effects = new ObjectArrayList<>();

    public EffectBuilder effect(String name, ToLongFunction<T> formula) {
        return new EffectBuilder(name, formula);
    }

    /** Blocks show their effects in registration order. Controllers select their own tips explicitly. */
    public void appendItemTips(T tier, List<Component> lines) {
        for (int i = 0; i < effects.size(); i++) {
            var effect = effects.get(i);
            var append = effect.itemTips();
            if (append != null) append.accept(tier, effect.valueOf(tier), lines);
        }
    }

    @RequiredArgsConstructor
    public final class EffectBuilder {

        private final String name;
        private final ToLongFunction<T> formula;
        private Function<MultiblockControllerMachine, @Nullable T> source = machine -> machine
                .getTier(StructureTier.this);
        private TipSpec tips = TipSpec.EMPTY;
        private @Nullable ItemTips<T> item;

        /** A named module must actually match before its effect can contribute. */
        public EffectBuilder structure(String structure) {
            source = machine -> machine.findTier(structure, StructureTier.this);
            return this;
        }

        public EffectBuilder tips(BiConsumer<TipSpec.Builder, TipSpec.Text> define) {
            tips = owner.tips(name, define);
            return this;
        }

        public EffectBuilder itemTips(ItemTips<T> append) {
            item = append;
            return this;
        }

        public TierEffect<T> register() {
            var effect = new TierEffect<>(source, formula, tips, item);
            effects.add(effect);
            return effect;
        }
    }

    /** Client hover callback registered with a tier effect. No machine instance is needed. */
    @FunctionalInterface
    public interface ItemTips<T> {

        /** Append lines for this block and its computed value. Do not retain the caller's list. */
        void accept(T tier, long value, List<Component> lines);
    }
}
