package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.SimpleTieredMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

import static com.modularmc.gtpm.api.recipe.OverclockingLogic.*;
import static com.modularmc.gtpm.common.data.GTRecipeTypes.LARGE_CHEMICAL_RECIPES;

@EventBusSubscriber(modid = GTPM.MOD_ID)
public class OverclockLogicTest {

    static GTRecipeType LCR_RECIPE_TYPE;
    static GTRecipeType CR_RECIPE_TYPE;

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        LCR_RECIPE_TYPE = TestUtils.getRecipeType("overclock_logic_lcr_tests");
        CR_RECIPE_TYPE = TestUtils.getRecipeType("overclock_logic_cr_tests");

        LCR_RECIPE_TYPE.getAdditionHandler().beginStaging();
        CR_RECIPE_TYPE.getAdditionHandler().beginStaging();
        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_overclock_logic"))
                .inputItems(new ItemStack(Items.RED_BED))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.HV])
                .duration(20)
                // NBT has a schematic in it with an HV energy input hatch
                .build());
        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_overclock_logic_2"))
                .inputItems(new ItemStack(Items.STICK))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.LV])
                .duration(1)
                // NBT has a schematic in it with an HV energy input hatch
                .build());
        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_overclock_logic_3"))
                .inputItems(new ItemStack(Items.BROWN_BED))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.EV])
                .duration(1)
                // NBT has a schematic in it with an HV energy input hatch
                .build());
        CR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(CR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_overclock_logic_4"))
                .inputItems(new ItemStack(Items.RED_BED))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.V[GTValues.HV])
                .duration(16)
                // NBT has a schematic in it with an HV charged singleblock CR in it
                .build());
        CR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(CR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_overclock_logic_5"))
                .inputItems(new ItemStack(Items.BROWN_BED))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.V[GTValues.MV])
                .duration(16)
                // NBT has a schematic in it with an HV charged singleblock CR in it
                .build());
        LCR_RECIPE_TYPE.getAdditionHandler().completeStaging();
        CR_RECIPE_TYPE.getAdditionHandler().completeStaging();
    }

    private record BusHolder(ItemBusPartMachine inputBus1, ItemBusPartMachine inputBus2, ItemBusPartMachine outputBus1,
                             WorkableElectricMultiblockMachine controller) {}

    private static GTRecipe overclock(BusHolder bus, GTRecipe recipe, OverclockingLogic mode) {
        var machine = bus.controller;
        return mode.getModifier(machine, recipe, machine.getOverclockVoltage(), 0).apply(recipe);
    }

    /**
     * Retrieves the busses for this specific template and force a multiblock structure check
     *
     * @param helper the GameTestHelper
     * @return the busses, in the BusHolder record.
     */
    private static BusHolder getBussesAndForm(GameTestHelper helper) {
        WorkableElectricMultiblockMachine controller = helper.getBlockEntity(new BlockPos(1, 1, 0), WorkableElectricMultiblockMachine.class);
        TestUtils.formMultiblock(controller);
        controller.setRecipeType(LCR_RECIPE_TYPE);
        ItemBusPartMachine inputBus1 = helper.getBlockEntity(new BlockPos(2, 0, 0), ItemBusPartMachine.class);
        ItemBusPartMachine inputBus2 = helper.getBlockEntity(new BlockPos(2, 1, 0), ItemBusPartMachine.class);
        ItemBusPartMachine outputBus1 = helper.getBlockEntity(BlockPos.ZERO, ItemBusPartMachine.class);
        return new BusHolder(inputBus1, inputBus2, outputBus1, controller);
    }

    // Test for running HV recipe at HV
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic", setupTicks = 40, timeoutTicks = 200)
    public static void overclockLogicOnTierNothingChanges(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.RED_BED));
        // One tick to start, 20 for the recipe to run
        helper.succeedOnTickWhen(21, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
    }

    // Test for running LV 1t recipe at HV
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic", setupTicks = 40, timeoutTicks = 200)
    public static void overclockLogicTwoTiersAbove16Parallels(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.STICK, 64));
        // One tick to start, 4 for the recipe to run (16/t from ULV recipe to HV)
        helper.succeedOnTickWhen(5, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE, 64)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
    }

    // Test for running EV recipe at HV
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic", setupTicks = 40, timeoutTicks = 200)
    public static void overclockLogicOverTierNothingHappens(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        helper.onEachTick(() -> {
            helper.assertFalse(
                    ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getItem().equals(Blocks.STONE.asItem()),
                    "Item crafted at one tier over when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper, 200);
    }

    // Test for code wise calculating perfect OC
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic")
    public static void overclockLogicApplyPerfectOverclockTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        // An HV LCR can overclock an MV recipe once
        // We pass the controller because it is used to fetch .getMaxVoltageTier() and check input ingredients for
        // parallel
        GTRecipe recipeBeforeModifiers = LARGE_CHEMICAL_RECIPES
                .recipeBuilder(GTPM.id("test-multiblock-input-separation"))
                .id(GTPM.id("test-multiblock-input-separation"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE), new ItemStack(Blocks.ACACIA_WOOD))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.MV]).duration(100)
                .build();

        GTRecipe newRecipe = overclock(busHolder, recipeBeforeModifiers, PERFECT);
        helper.assertTrue(newRecipe != null, "Could not apply overclock to recipe");
        helper.assertTrue(newRecipe.duration == (recipeBeforeModifiers.duration / 4),
                "Perfect perfect overclock didn't cut recipe time by 4");
        helper.assertTrue(
                newRecipe.getInputEUt() ==
                        (recipeBeforeModifiers.getInputEUt() * 4),
                "Non perfect overclock didn't multiply EU by 4");
        helper.succeed();
    }

    // Test for code wise calculating non-perfect OC
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic")
    public static void overclockLogicApplyNonPerfectOverclockTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        // An HV LCR can overclock an MV recipe once
        // We pass the controller because it is used to fetch .getMaxVoltageTier() and check input ingredients for
        // parallel
        GTRecipe recipeBeforeModifiers = LARGE_CHEMICAL_RECIPES
                .recipeBuilder(GTPM.id("test-multiblock-overclock-test-npo"))
                .id(GTPM.id("test-multiblock-overclock-test-npo"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE), new ItemStack(Blocks.ACACIA_WOOD))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.MV]).duration(100)
                .build();

        GTRecipe newRecipe = overclock(busHolder, recipeBeforeModifiers, LOSSY);
        helper.assertTrue(newRecipe != null, "Could not apply overclock to recipe");
        helper.assertTrue(newRecipe.duration == (recipeBeforeModifiers.duration / 2),
                "Non perfect overclock didn't cut recipe time by 2");
        helper.assertTrue(
                newRecipe.getInputEUt() ==
                        (recipeBeforeModifiers.getInputEUt() * 4),
                "Non perfect overclock didn't multiply EU by 4");
        helper.succeed();
    }

    // Test for code wise calculating subtick perfect OC
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic")
    public static void overclockLogicApplyPerfectParallelOverclockTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        // An HV LCR can overclock an MV recipe once
        // We pass the controller because it is used to fetch .getMaxVoltageTier() and check input ingredients for
        // parallel
        GTRecipe recipeBeforeModifiers = LARGE_CHEMICAL_RECIPES
                .recipeBuilder(GTPM.id("test-multiblock-overclock-test-psto"))
                .id(GTPM.id("test-multiblock-overclock-test-psto"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.MV]).duration(1)
                .build();
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Blocks.COBBLESTONE, 64));

        GTRecipe newRecipe = overclock(busHolder, recipeBeforeModifiers, PERFECT_SUBTICK);

        helper.assertTrue(newRecipe != null, "Could not apply overclock to recipe");
        helper.assertTrue(newRecipe.subtickParallels == 4,
                "Perfect subtick overclock didn't multiply parallels by 4");
        helper.assertTrue(
                newRecipe.getInputEUt() ==
                        (recipeBeforeModifiers.getInputEUt() * 4),
                "Perfect subtick overclock didn't multiply EU by 4");
        helper.succeed();
    }

    // Test for code wise calculating subtick non-perfect OC
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic")
    public static void overclockLogicApplyNonPerfectParallelOverclockTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        // An HV LCR can overclock an MV recipe once
        // We pass the controller because it is used to fetch .getMaxVoltageTier() and check input ingredients for
        // parallel
        GTRecipe recipeBeforeModifiers = LARGE_CHEMICAL_RECIPES
                .recipeBuilder(GTPM.id("test-multiblock-overclock-test-npsto"))
                .id(GTPM.id("test-multiblock-overclock-test-npsto"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.MV]).duration(1)
                .build();
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Blocks.COBBLESTONE, 64));

        GTRecipe newRecipe = overclock(busHolder, recipeBeforeModifiers, LOSSY_SUBTICK);

        helper.assertTrue(newRecipe != null, "Could not apply overclock to recipe");
        helper.assertTrue(newRecipe.subtickParallels == 2,
                "Non-Perfect subtick overclock didn't multiply parallels by 2");
        helper.assertTrue(
                newRecipe.getInputEUt() ==
                        (recipeBeforeModifiers.getInputEUt() * 4),
                "Non-Perfect subtick overclock didn't multiply EU by 4");
        helper.succeed();
    }

    // Test for code wise calculating non-subtick non-perfect OC on a 1t recipe
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic")
    public static void overclockLogicApplyNonPerfectNonParallel1tOverclockTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        // An HV LCR can overclock an MV recipe once
        // We pass the controller because it is used to fetch .getMaxVoltageTier() and check input ingredients for
        // parallel
        GTRecipe recipeBeforeModifiers = LARGE_CHEMICAL_RECIPES
                .recipeBuilder(GTPM.id("test-multiblock-overclock-test-npsto"))
                .id(GTPM.id("test-multiblock-overclock-test-npsto"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.MV]).duration(1)
                .build();
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Blocks.COBBLESTONE, 64));

        GTRecipe newRecipe = overclock(busHolder, recipeBeforeModifiers, LOSSY);

        helper.assertTrue(newRecipe != null, "Could not apply overclock to recipe");
        helper.assertTrue(newRecipe.subtickParallels == 1,
                "Non-Perfect Non-subtick overclock overclocked when it shouldn't have");
        helper.assertTrue(
                newRecipe.getInputEUt() == recipeBeforeModifiers.getInputEUt(),
                "Non-Perfect Non-subtick overclock at 1t changed EU");
        helper.succeed();
    }

    // Test for code wise calculating an overclock on a recipe that can't be run
    @TestHolder
    @GameTest(template = "gtpm:lcr_input_separation", batch = "OverclockLogic")
    public static void overclockLogicEVRecipeHVMachineTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        // An HV LCR can overclock an MV recipe once
        // We pass the controller because it is used to fetch .getMaxVoltageTier() and check input ingredients for
        // parallel
        GTRecipe recipeBeforeModifiers = LARGE_CHEMICAL_RECIPES
                .recipeBuilder(GTPM.id("test-multiblock-overclock-test-ev-hv"))
                .id(GTPM.id("test-multiblock-overclock-test-ev-hv"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.EV]).duration(1)
                .build();
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Blocks.COBBLESTONE, 64));

        GTRecipe newRecipe = overclock(busHolder, recipeBeforeModifiers, LOSSY);

        helper.assertTrue(newRecipe == null, "Applied EV overclock to HV recipe when it shouldn't have");

        helper.succeed();
    }

    @TestHolder
    @GameTest(template = "gtpm:singleblock_charged_cr", batch = "OverclockLogic")
    public static void singleBlockSubtickUsesWholeSteps(GameTestHelper helper) {
        SimpleTieredMachine machine = helper.getBlockEntity(BlockPos.ZERO, SimpleTieredMachine.class);
        machine.setRecipeType(CR_RECIPE_TYPE);
        var recipe = CR_RECIPE_TYPE.recipeBuilder(GTPM.id("single_subtick"))
                .inputItems(Items.IRON_INGOT, 1).outputItems(Items.GOLD_INGOT, 1).EUt(16).duration(1).build();
        machine.importItems.storage.set(0, new ItemStack(Items.IRON_INGOT, 4));
        var full = machine.fullModifyRecipe(recipe);
        helper.assertTrue(full != null && full.duration == 1 && full.parallels == 1 && full.subtickParallels == 4 &&
                full.getTotalRuns() == 4 && full.getInputEUt() == 256, "Two spare steps should run four copies");
        machine.importItems.storage.set(0, new ItemStack(Items.IRON_INGOT, 3));
        var limited = machine.fullModifyRecipe(recipe);
        helper.assertTrue(limited != null && limited.subtickParallels == 2 && limited.getInputEUt() == 64,
                "A partial step must fall back in both output and power");
        machine.setOverclockTier(GTValues.LV);
        var base = machine.fullModifyRecipe(recipe);
        helper.assertTrue(base != null && base.getTotalRuns() == 1 && base.getInputEUt() == 16,
                "The voltage setting must still limit sub-tick copies");
        helper.succeed();
    }

    // Test for charge usage of a singleblock HV chemical reactor running an HV recipe
    @TestHolder
    @GameTest(template = "gtpm:singleblock_charged_cr", batch = "OverclockLogic")
    public static void overclockLogicHVPowerTest(GameTestHelper helper) {
        SimpleTieredMachine machine = helper.getBlockEntity(BlockPos.ZERO, SimpleTieredMachine.class);
        machine.setRecipeType(CR_RECIPE_TYPE);

        long originalCharge = GTValues.V[GTValues.HV] * 64L;
        machine.importItems.storage.set(0, new ItemStack(Items.RED_BED));
        helper.assertTrue(machine.energyContainer.getEnergyStored() == originalCharge,
                "Singleblock charged CR NBT changed, machine not fully charged anymore");

        // 1t to turn on, 16t to run the recipe
        helper.runAtTickTime(17, () -> {
            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(machine.exportItems, 0),
                    new ItemStack(Blocks.STONE, 1)),
                    "Singleblock CR didn't run recipe in correct time");
            long chargeUsed = originalCharge - machine.energyContainer.getEnergyStored();
            long chargeNeeded = GTValues.V[GTValues.HV] * 16L;
            helper.assertTrue(chargeUsed == chargeNeeded,
                    "Recipe didn't consume right amount, instead of " + chargeNeeded + " it used " + chargeUsed);

            helper.succeed();
        });
    }

    // Test for charge usage of a singleblock HV chemical reactor running an MV recipe
    @TestHolder
    @GameTest(template = "gtpm:singleblock_charged_cr", batch = "OverclockLogic")
    public static void overclockLogicMVPowerTest(GameTestHelper helper) {
        SimpleTieredMachine machine = helper.getBlockEntity(BlockPos.ZERO, SimpleTieredMachine.class);
        machine.setRecipeType(CR_RECIPE_TYPE);

        long originalCharge = GTValues.V[GTValues.HV] * 64L;
        machine.importItems.storage.set(0, new ItemStack(Items.BROWN_BED));
        helper.assertTrue(machine.energyContainer.getEnergyStored() == originalCharge,
                "Singleblock charged CR NBT changed, machine not fully charged anymore");

        // 1t to turn on, 8t to run the recipe (single overclock)
        helper.runAtTickTime(9, () -> {

            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(machine.exportItems, 0),
                    new ItemStack(Blocks.STONE, 1)),
                    "Singleblock CR didn't run recipe in correct time");
            long chargeUsed = originalCharge - machine.energyContainer.getEnergyStored();
            // One overclock ups EU/t by 4, decreases time by 2
            long chargeNeeded = GTValues.V[GTValues.MV] * 4 * 8;
            helper.assertTrue(chargeUsed == chargeNeeded,
                    "Recipe didn't consume right amount, instead of " + chargeNeeded + " it used " + chargeUsed);

            helper.succeed();
        });
    }
}
