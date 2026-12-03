package com.modularmc.gtpm.data.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.ItemMaterialData;
import com.modularmc.gtpm.api.data.chemical.material.stack.ItemMaterialInfo;
import com.modularmc.gtpm.api.data.chemical.material.stack.MaterialStack;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.data.GTRecipes;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static com.modularmc.gtpm.api.GTValues.M;

@GameTestHolder(GTPM.MOD_ID)
@PrefixGameTestTemplate(false)
public class RecyclingReloadTest {

    private static final ResourceLocation TOOL_HEAD_RECIPE = GTPM.id("crafting/replace_tool_head");
    private static final ResourceLocation DRILL_ARC_RECIPE = GTPM.id("arc_furnace/arc_ev_diamond_drill");
    private static final ResourceLocation TEST_ARC_RECIPE = GTPM.id("arc_furnace/arc_repeating_command_block");

    private static final Item INTERMEDIATE = Items.COMMAND_BLOCK;
    private static final Item LATE_INPUT = Items.CHAIN_COMMAND_BLOCK;
    private static final Item RESULT = Items.REPEATING_COMMAND_BLOCK;
    private static final Item ABANDONED = Items.JIGSAW;

    @GameTest(template = "empty")
    public static void recyclingRebuildsMaterialInfo(GameTestHelper helper) {
        var previousInfos = new HashMap<>(ItemMaterialData.ITEM_MATERIAL_INFO);
        var config = GTPMConfigHolder.INSTANCE.recipes;
        boolean previousArc = config.enableArcRecycling;
        float previousYield = config.arcRecyclingYield;
        boolean previousResearch = GTPMConfigHolder.INSTANCE.machines.enableResearch;
        var seed = steelInfo(M);
        ItemMaterialData.registerMaterialInfo(INTERMEDIATE, seed);
        config.enableArcRecycling = true;
        config.arcRecyclingYield = 1;
        GTPMConfigHolder.INSTANCE.machines.enableResearch = false;
        try {
            var first = generate(helper, RecyclingReloadTest::addTestRecipes);
            long intermediateAmount = M + (2 * M + 1) * 2 / 3;
            List<MaterialStack> expected = steelInfo(intermediateAmount * 3 / 2).getMaterials();
            helper.assertTrue(first.containsKey(DRILL_ARC_RECIPE), "Expected the generated EV diamond drill recipe");
            helper.assertTrue(first.containsKey(TEST_ARC_RECIPE), "Expected the nested recycling recipe");
            var info = ItemMaterialData.getMaterialInfo(RESULT);
            helper.assertTrue(info != null && info.getMaterials().equals(expected),
                    "Nested material info must apply the input and output counts at each recipe");
            helper.assertTrue(ItemMaterialData.ITEM_MATERIAL_INFO.get(RESULT) == info,
                    "Direct readers must see the resolved material info");
            helper.assertTrue(seed.getMaterials().equals(steelInfo(M).getMaterials()),
                    "Resolving the recipe must leave the registered seed unchanged");

            var second = generate(helper, RecyclingReloadTest::addTestRecipes);
            helper.assertTrue(first.equals(second), "The same generation must produce identical recycling recipes");
            info = ItemMaterialData.getMaterialInfo(RESULT);
            helper.assertTrue(info != null && info.getMaterials().equals(expected),
                    "The second generation must not count the previous material info again");

            var failure = new IllegalStateException("abort test recipe generation");
            try {
                generate(helper, output -> {
                    GTRecipeTypes.ASSEMBLER_RECIPES.recipeBuilder("recycling_reload_abandoned")
                            .inputItems(LATE_INPUT).outputItems(ABANDONED).duration(1).EUt(1)
                            .addMaterialInfo(true).save(output);
                    ItemMaterialData.registerMaterialInfo(LATE_INPUT, steelInfo(2 * M + 1));
                    throw failure;
                });
                helper.fail("Expected the generation to fail");
            } catch (IllegalStateException e) {
                if (e != failure) throw e;
            }
            helper.assertTrue(ItemMaterialData.UNRESOLVED_ITEM_MATERIAL_INFO.isEmpty(),
                    "A failed generation must discard pending inputs");

            var third = generate(helper, output -> {});
            helper.assertFalse(third.containsKey(TEST_ARC_RECIPE), "Removed derivation must not generate recycling");
            helper.assertTrue(ItemMaterialData.getMaterialInfo(RESULT) == null &&
                    ItemMaterialData.getMaterialInfo(ABANDONED) == null &&
                    ItemMaterialData.getMaterialInfo(LATE_INPUT) == null, "Expired material info must not survive");
            helper.assertTrue(ItemMaterialData.getMaterialInfo(INTERMEDIATE) == seed,
                    "Explicit registrations must survive recipe generation");
        } finally {
            config.enableArcRecycling = previousArc;
            config.arcRecyclingYield = previousYield;
            GTPMConfigHolder.INSTANCE.machines.enableResearch = previousResearch;
            ItemMaterialData.clearMaterialInfo(INTERMEDIATE);
            ItemMaterialData.ITEM_MATERIAL_INFO.clear();
            ItemMaterialData.ITEM_MATERIAL_INFO.putAll(previousInfos);
        }
        helper.succeed();
    }

    private static void addTestRecipes(RecipeOutput output) {
        GTRecipeTypes.ASSEMBLER_RECIPES.recipeBuilder("recycling_reload_intermediate")
                .inputItems(LATE_INPUT, 2).outputItems(INTERMEDIATE, 3).duration(1).EUt(1)
                .addMaterialInfo(true).save(output);
        GTRecipeTypes.ASSEMBLER_RECIPES.recipeBuilder("recycling_reload_result")
                .inputItems(INTERMEDIATE, 3).outputItems(RESULT, 2).duration(1).EUt(1)
                .addMaterialInfo(true).save(output);
        ItemMaterialData.registerMaterialInfo(LATE_INPUT, steelInfo(2 * M + 1));
    }

    private static ItemMaterialInfo steelInfo(long amount) {
        return new ItemMaterialInfo(new MaterialStack(GTMaterials.Steel, amount));
    }

    private static Map<ResourceLocation, JsonElement> generate(GameTestHelper helper, Consumer<RecipeOutput> inject) {
        var result = new HashMap<ResourceLocation, JsonElement>();
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        GTRecipes.recipeAddition(new RecipeOutput() {

            @Override
            public Advancement.@NotNull Builder advancement() {
                return Advancement.Builder.recipeAdvancement();
            }

            @Override
            public void accept(@NotNull ResourceLocation id, @NotNull Recipe<?> recipe,
                               @Nullable AdvancementHolder advancement, ICondition @NotNull... conditions) {
                if (id.equals(TOOL_HEAD_RECIPE)) {
                    inject.accept(this);
                }
                if (id.equals(DRILL_ARC_RECIPE) || id.equals(TEST_ARC_RECIPE)) {
                    helper.assertFalse(result.containsKey(id), "Duplicate recycling recipe " + id);
                    result.put(id, Recipe.CODEC.encodeStart(ops, recipe).getOrThrow());
                }
            }
        }, Set.of());
        return result;
    }
}
