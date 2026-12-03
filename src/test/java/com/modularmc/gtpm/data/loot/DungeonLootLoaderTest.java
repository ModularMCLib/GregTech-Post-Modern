package com.modularmc.gtpm.data.loot;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.core.mixins.LootPoolAccessor;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ScoreboardValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.apache.commons.lang3.mutable.MutableInt;

import java.util.Optional;
import java.util.Set;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTPM.MOD_ID)
public class DungeonLootLoaderTest {

    private static final JsonElement BONUS_CHEST = JsonParser.parseString("""
            {
              "type": "minecraft:chest",
              "pools": [
                {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:wooden_axe"}]},
                {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:wooden_pickaxe"}]},
                {"rolls": 3, "entries": [{"type": "minecraft:item", "name": "minecraft:apple"}]},
                {"rolls": 4, "entries": [{"type": "minecraft:item", "name": "minecraft:oak_planks"}]}
              ]
            }
            """);

    @GameTest(template = "empty", batch = "dungeonLoot")
    public static void testIndexedPoolAndReload(GameTestHelper helper) {
        var key = BuiltInLootTables.SPAWN_BONUS_CHEST;
        try {
            DungeonLootLoader.init(true, true);
            var first = load(helper, key, BONUS_CHEST);
            helper.assertTrue(first.getPool("main") == null, "The unnamed multi-pool table must use indexed names");
            helper.assertValueEqual(entryCount(first.getPool("pool2")), 2, "food pool entries");
            for (var name : new String[] { "pool0", "pool1", "pool3" }) {
                var pool = first.getPool(name);
                helper.assertValueEqual(entryCount(pool), 1, name + " entries");
                helper.assertValueEqual(pool.getRolls(), ConstantValue.exactly(name.equals("pool3") ? 4 : 1),
                        name + " rolls");
            }

            DungeonLootLoader.init(true, true);
            var second = load(helper, key, BONUS_CHEST);
            helper.assertValueEqual(encode(helper, second), encode(helper, first), "same table after a second reload");

            DungeonLootLoader.init(false, true);
            var rollsOnly = load(helper, key, BONUS_CHEST).getPool("pool2");
            helper.assertValueEqual(entryCount(rollsOnly), 1, "food pool entries after disabling additions");
            helper.assertValueEqual(rollsOnly.getRolls(), first.getPool("pool2").getRolls(), "rolls still enabled");

            DungeonLootLoader.init(true, false);
            var entriesOnly = load(helper, key, BONUS_CHEST).getPool("pool2");
            helper.assertValueEqual(entryCount(entriesOnly), 2, "food pool entries after disabling extra rolls");
            helper.assertValueEqual(entriesOnly.getRolls(), ConstantValue.exactly(3), "original food pool rolls");
        } finally {
            DungeonLootLoader.init();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "dungeonLoot")
    public static void testAdditionalRollsWithContextAndCodec(GameTestHelper helper) {
        var level = helper.getLevel();
        var scoreboard = level.getScoreboard();
        var objective = scoreboard.addObjective("gtpm_test_loot", ObjectiveCriteria.DUMMY, Component.empty(),
                ObjectiveCriteria.RenderType.INTEGER, false, null);
        try {
            var entity = new ArmorStand(EntityType.ARMOR_STAND, level);
            scoreboard.getOrCreatePlayerScore(entity, objective).set(7);
            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.THIS_ENTITY, entity)
                    .withLuck(2)
                    .create(LootContextParamSets.CHEST);

            var original = ScoreboardValue.fromScoreboard(LootContext.EntityTarget.THIS, objective.getName(), 0.5F);
            var source = LootTable.lootTable().setParamSet(LootContextParamSets.CHEST)
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.STICK)))
                    .withPool(LootPool.lootPool().name("main").setRolls(original)
                            .setBonusRolls(ConstantValue.exactly(0.5F)).add(LootItem.lootTableItem(Items.APPLE)))
                    .build();
            DungeonLootLoader.init(false, true);
            var table = load(helper, BuiltInLootTables.DESERT_PYRAMID, encode(helper, source));
            helper.assertValueEqual(table.getPool("pool0").getRolls(), ConstantValue.exactly(1), "secondary pool rolls");

            var decoded = LootTable.DIRECT_CODEC.parse(level.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                    encode(helper, table)).getOrThrow();
            var pool = decoded.getPool("main");
            helper.assertValueEqual(pool.getRolls().getReferencedContextParams(), Set.of(LootContextParams.THIS_ENTITY),
                    "rolls context after encoding and decoding");
            var extra = UniformGenerator.between(2, 4);
            for (long seed = 1; seed <= 16; seed++) {
                var expectedContext = new LootContext.Builder(params).withOptionalRandomSeed(seed).create(Optional.empty());
                int expected = original.getInt(expectedContext) + extra.getInt(expectedContext) + 1;
                var context = new LootContext.Builder(params).withOptionalRandomSeed(seed).create(Optional.empty());
                var count = new MutableInt();
                pool.addRandomItems(stack -> count.increment(), context);
                helper.assertValueEqual(count.intValue(), expected, "loot draws including scoreboard rolls and luck");
            }
        } finally {
            scoreboard.removeObjective(objective);
            DungeonLootLoader.init();
        }
        helper.succeed();
    }

    private static LootTable load(GameTestHelper helper, ResourceKey<LootTable> key, JsonElement json) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return LootDataType.TABLE.deserialize(key.location(), ops, json).orElseThrow();
    }

    private static JsonElement encode(GameTestHelper helper, LootTable table) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return LootTable.DIRECT_CODEC.encodeStart(ops, table).getOrThrow();
    }

    private static int entryCount(LootPool pool) {
        return ((LootPoolAccessor) pool).getEntries().size();
    }
}
