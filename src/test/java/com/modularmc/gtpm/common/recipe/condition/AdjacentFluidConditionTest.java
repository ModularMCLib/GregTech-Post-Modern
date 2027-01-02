package com.modularmc.gtpm.common.recipe.condition;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.SimpleTieredMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

@EventBusSubscriber(modid = GTPM.MOD_ID)
public class AdjacentFluidConditionTest {

    private static GTRecipeType ROCK_BREAKER_RECIPE_TYPE;

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        ROCK_BREAKER_RECIPE_TYPE = TestUtils.getRecipeType("adjacent_fluid_conditions_tests");
        ROCK_BREAKER_RECIPE_TYPE.getAdditionHandler().beginStaging();
        ROCK_BREAKER_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(ROCK_BREAKER_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_adjacent_fluid_conditions"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE))
                .outputItems(new ItemStack(Blocks.STONE))
                .adjacentFluids(FluidTags.WATER)
                .EUt(GTValues.VA[GTValues.HV])
                .duration(8)
                .build());

        ROCK_BREAKER_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(ROCK_BREAKER_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_adjacent_fluid_conditions_multiple_fluids"))
                .inputItems(new ItemStack(Blocks.OAK_WOOD))
                .outputItems(new ItemStack(Items.CHARCOAL))
                .adjacentFluids(FluidTags.WATER, FluidTags.LAVA)
                .EUt(GTValues.VA[GTValues.HV])
                .duration(8)
                .build());
        ROCK_BREAKER_RECIPE_TYPE.getAdditionHandler().completeStaging();
    }

    // Test for checking if the rock breaker works when the condition is fulfilled
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionCorrectFluidPresentTest(GameTestHelper helper) {
        // Machine is at 1,1,1 so 0,1,1 is next to it
        helper.setBlock(new BlockPos(0, 0, 1), Blocks.WATER);

        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.COBBLESTONE));
        // 1t to turn on, 8t to run the recipe
        helper.succeedOnTickWhen(9, () -> {
            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(itemOut, 0),
                    new ItemStack(Blocks.STONE, 1)),
                    "Singleblock Rock Breaker didn't run recipe in correct time");
        });
    }

    // Test for checking if the rock breaker works when there are no fluids
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionNoFluidPresentTest(GameTestHelper helper) {
        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.COBBLESTONE));
        helper.onEachTick(() -> {
            helper.assertTrue(
                    itemOut.isEmpty(),
                    "Singleblock Rock Breaker ran recipe without fluid present");
        });
        TestUtils.succeedAfterTest(helper);
    }

    // Test for checking if the rock breaker works when there is the wrong fluids
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionWrongFluidPresentTest(GameTestHelper helper) {
        // Machine is at 1,1,1 so 0,1,1 is next to it
        helper.setBlock(new BlockPos(0, 0, 1), Blocks.LAVA);
        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.COBBLESTONE));
        // 1t to turn on, 8t to run the recipe
        helper.onEachTick(() -> {
            helper.assertTrue(
                    itemOut.isEmpty(),
                    "Singleblock Rock Breaker ran recipe with wrong fluid present");
        });
        TestUtils.succeedAfterTest(helper);
    }

    // Test for checking if the rock breaker works when two fluids are present
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionTwoFluidCorrectFluidsPresentTest(GameTestHelper helper) {
        // Machine is at 1,1,1 so 0,1,1 and 1,1,0 are next to it
        helper.setBlock(new BlockPos(0, 0, 1), Blocks.LAVA);
        helper.setBlock(new BlockPos(1, 0, 0), Blocks.WATER);
        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.OAK_WOOD));
        // 1t to turn on, 8t to run the recipe
        helper.succeedOnTickWhen(9, () -> {
            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(itemOut, 0),
                    new ItemStack(Items.CHARCOAL, 1)),
                    "Singleblock Rock Breaker didn't run recipe in correct time");
        });
    }

    // Test for checking if the rock breaker works when one of the two fluids are present
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionTwoFluidNr1FluidPresentTest(GameTestHelper helper) {
        // Machine is at 1,1,1 so 0,1,1 and 1,1,0 are next to it
        helper.setBlock(new BlockPos(1, 0, 0), Blocks.WATER);
        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.OAK_WOOD));
        helper.onEachTick(() -> {
            helper.assertTrue(
                    itemOut.isEmpty(),
                    "Singleblock Rock Breaker ran with only 1 of 2 fluids present");
        });
        TestUtils.succeedAfterTest(helper);
    }

    // Test for checking if the rock breaker works when one of the two fluids are present
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionTwoFluidNr2FluidPresentTest(GameTestHelper helper) {
        // Machine is at 1,1,1 so 0,1,1 and 1,1,0 are next to it
        helper.setBlock(new BlockPos(1, 0, 0), Blocks.LAVA);
        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.OAK_WOOD));
        helper.onEachTick(() -> {
            helper.assertTrue(
                    itemOut.isEmpty(),
                    "Singleblock Rock Breaker ran with only 1 of 2 fluids present");
        });
        TestUtils.succeedAfterTest(helper);
    }

    // Test for checking if the rock breaker works when one of the two fluids are present
    @TestHolder
    @GameTest(template = "gtpm:charged_hv_rock_breaker", batch = "AdjacentFluidCondition")
    public static void adjacentFluidConditionTwoFluidNoFluidPresentTest(GameTestHelper helper) {
        SimpleTieredMachine machine = helper.getBlockEntity(new BlockPos(1, 0, 1), SimpleTieredMachine.class);

        machine.setRecipeType(ROCK_BREAKER_RECIPE_TYPE);
        NotifiableItemStackHandler itemIn = machine.importItems;
        NotifiableItemStackHandler itemOut = machine.exportItems;

        itemIn.storage.set(0, new ItemStack(Items.OAK_WOOD));
        helper.onEachTick(() -> {
            helper.assertTrue(
                    itemOut.isEmpty(),
                    "Singleblock Rock Breaker ran with no fluids present");
        });
        TestUtils.succeedAfterTest(helper);
    }
}
