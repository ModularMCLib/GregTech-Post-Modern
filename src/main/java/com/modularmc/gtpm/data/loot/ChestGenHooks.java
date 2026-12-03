package com.modularmc.gtpm.data.loot;

import com.modularmc.gtpm.core.mixins.LootPoolAccessor;

import com.modularmc.mmclutils.api.inventory.ItemStackStrategy;
import com.modularmc.mmclutils.utils.ArrayUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import com.google.common.base.Preconditions;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class ChestGenHooks {

    private static volatile LootChanges lootChanges = new LootChanges();

    private static final List<LootItemCondition> NO_CONDITIONS = List.of();

    private ChestGenHooks() {}

    public static void init() {
        NeoForge.EVENT_BUS.register(ChestGenHooks.class);
        RandomWeightLootFunction.init();
        AdditionalRolls.init();
    }

    @SubscribeEvent
    public static void onWorldLoad(@NotNull LootTableLoadEvent event) {
        LootChanges changes = lootChanges;
        ResourceLocation name = event.getName();
        List<GTLootEntryItem> items = changes.items.get(name);
        NumberProvider extraRolls = changes.extraRolls.get(name);
        if (items == null && extraRolls == null) return;

        LootPool mainPool = findMainPool(event.getTable(), name);
        if (mainPool == null) return;

        if (items != null) {
            LootPoolAccessor accessor = (LootPoolAccessor) mainPool;
            List<LootPoolEntryContainer> existing = accessor.getEntries();
            List<LootPoolEntryContainer> entries = new ArrayList<>(existing.size() + items.size());
            entries.addAll(existing);
            entries.addAll(items);
            accessor.setEntries(entries);
        }

        if (extraRolls != null) {
            mainPool.setRolls(new AdditionalRolls(mainPool.getRolls(), extraRolls));
        }
    }

    private static LootPool findMainPool(LootTable table, ResourceLocation name) {
        LootPool pool = table.getPool("main");
        if (pool != null) return pool;

        // NeoForge names unnamed pools by index in multi-pool tables. Target food in the bonus chest
        // and ordinary supplies in the dungeon and mineshaft, leaving their specialized pools alone.
        if (name.equals(BuiltInLootTables.SPAWN_BONUS_CHEST.location())) {
            pool = table.getPool("pool2");
        } else if (name.equals(BuiltInLootTables.SIMPLE_DUNGEON.location()) ||
                name.equals(BuiltInLootTables.ABANDONED_MINESHAFT.location())) {
            pool = table.getPool("pool1");
        }
        return pool != null ? pool : table.getPool("pool0");
    }

    static void setLootChanges(LootChanges changes) {
        lootChanges = changes;
    }

    static final class LootChanges {

        private final Map<ResourceLocation, List<GTLootEntryItem>> items = new Object2ObjectOpenHashMap<>();
        private final Map<ResourceLocation, NumberProvider> extraRolls = new Object2ObjectOpenHashMap<>();

        void addItem(ResourceKey<LootTable> lootTable, ItemStack stack, int minAmount, int maxAmount, int weight) {
            RandomWeightLootFunction lootFunction = new RandomWeightLootFunction(stack, minAmount, maxAmount);
            String modid = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
            String entryName = createEntryName(stack, modid, weight, lootFunction);
            GTLootEntryItem itemEntry = new GTLootEntryItem(stack, weight, lootFunction, entryName);
            items.computeIfAbsent(lootTable.location(), $ -> new ArrayList<>()).add(itemEntry);
        }

        void addRolls(ResourceKey<LootTable> lootTable, int minAdd, int maxAdd) {
            extraRolls.put(lootTable.location(), UniformGenerator.between(minAdd, maxAdd));
        }
    }

    private static final ItemStackStrategy HASH_STRATEGY = ItemStackStrategy.comparingAllButCount();

    private static @NotNull String createEntryName(@NotNull ItemStack stack, @NotNull String modid, int weight,
                                                   @NotNull RandomWeightLootFunction function) {
        int hashCode = ArrayUtils.hashInts(HASH_STRATEGY.hashCode(stack), modid.hashCode(), weight,
                function.getMinAmount(),
                function.getMaxAmount());
        return String.format("#%s:loot_%s", modid, hashCode);
    }

    private static class GTLootEntryItem extends LootItem {

        private final ItemStack stack;
        private final String entryName;

        public GTLootEntryItem(@NotNull ItemStack stack, int weight, LootItemFunction lootFunction,
                               @NotNull String entryName) {
            super(stack.getItemHolder(), weight, 1, NO_CONDITIONS, List.of(lootFunction));
            this.stack = stack;
            this.entryName = entryName;
        }

        public void createItemStack(Consumer<ItemStack> stackConsumer, @NotNull LootContext lootContext) {
            stackConsumer.accept(this.stack.copy());
        }

        @Override
        public @NotNull String toString() {
            return "GTLootEntryItem{name=" + entryName + ", stack=" + stack.toString() + '}';
        }
    }

    public static class RandomWeightLootFunction extends LootItemConditionalFunction implements LootItemFunction {

        public static final MapCodec<RandomWeightLootFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        ItemStack.CODEC.fieldOf("stack").forGetter(val -> val.stack),
                        ExtraCodecs.NON_NEGATIVE_INT.fieldOf("min").forGetter(val -> val.minAmount),
                        ExtraCodecs.NON_NEGATIVE_INT.fieldOf("max").forGetter(val -> val.maxAmount))
                .apply(instance, RandomWeightLootFunction::new));

        public static final LootItemFunctionType<RandomWeightLootFunction> TYPE = REGISTRATE
                .registryEntry("random_weight", BuiltInRegistries.LOOT_FUNCTION_TYPE)
                .definition(new LootItemFunctionType<>(CODEC))
                .register();

        private final ItemStack stack;
        @Getter
        private final int minAmount;
        @Getter
        private final int maxAmount;

        public RandomWeightLootFunction(@NotNull ItemStack stack, int minAmount, int maxAmount) {
            super(NO_CONDITIONS);
            Preconditions.checkArgument(minAmount <= maxAmount, "minAmount must be <= maxAmount");
            this.stack = stack;
            this.minAmount = minAmount;
            this.maxAmount = maxAmount;
        }

        public static void init() {}

        @Override
        public @NotNull LootItemFunctionType<RandomWeightLootFunction> getType() {
            return TYPE;
        }

        @Override
        protected @NotNull ItemStack run(@NotNull ItemStack itemStack, @NotNull LootContext context) {
            if (stack.getDamageValue() != 0) {
                itemStack.setDamageValue(stack.getDamageValue());
            }
            if (!stack.isComponentsPatchEmpty()) {
                itemStack.applyComponents(stack.getComponentsPatch());
            }

            if (minAmount == maxAmount) {
                itemStack.setCount(minAmount);
                return itemStack;
            }

            int count = Math.min(minAmount + context.getRandom().nextInt(maxAmount - minAmount + 1),
                    stack.getMaxStackSize());
            itemStack.setCount(count);
            return itemStack;
        }
    }
}
