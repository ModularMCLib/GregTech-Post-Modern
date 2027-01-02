package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.parts.encoding.PatternEncodingTerminalPart;

import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@ForEachTest
@EventBusSubscriber(modid = GTPM.MOD_ID)
public class PatternBufferTest {

    private static GTRecipeType LCR_RECIPE_TYPE;

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        LCR_RECIPE_TYPE = TestUtils.getRecipeTypeAndInsertRecipe("pattern_buffer_tests");

        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_recipe_pattern_buffer"))
                .id(GTPM.id("test_recipe_pattern_buffer"))
                .inputItems(new ItemStack(Items.RED_BED))
                .outputItems(new ItemStack(Blocks.BROWN_BED))
                .EUt(GTValues.V[GTValues.EV])
                .duration(1).build());
        LCR_RECIPE_TYPE.getAdditionHandler().completeStaging();
    }

    private record BusHolder(ItemBusPartMachine inputBus1, ItemBusPartMachine inputBus2, ItemBusPartMachine outputBus1,
                             FluidHatchPartMachine outputHatch1, MEPatternBufferPartMachine patternBuffer,
                             WorkableMultiblockMachine controller) {}

    /**
     * Retrieves the busses for this specific template and force a multiblock structure check
     *
     * @param helper the GameTestHelper
     * @return the busses, in the BusHolder record.
     */
    private static BusHolder getBussesAndForm(GameTestHelper helper) {
        WorkableMultiblockMachine controller = helper.getBlockEntity(new BlockPos(1, 1, 0), WorkableMultiblockMachine.class);
        assert controller != null;
        TestUtils.formMultiblock(controller);
        controller.setRecipeType(LCR_RECIPE_TYPE);
        ItemBusPartMachine inputBus1 = helper.getBlockEntity(new BlockPos(2, 0, 0), ItemBusPartMachine.class);
        ItemBusPartMachine inputBus2 = helper.getBlockEntity(new BlockPos(2, 1, 0), ItemBusPartMachine.class);
        ItemBusPartMachine outputBus1 = helper.getBlockEntity(BlockPos.ZERO, ItemBusPartMachine.class);
        FluidHatchPartMachine outputHatch1 = helper.getBlockEntity(new BlockPos(0, 1, 0), FluidHatchPartMachine.class);
        MEPatternBufferPartMachine patternBuffer = helper.getBlockEntity(new BlockPos(2, 1, 1), MEPatternBufferPartMachine.class);
        return new BusHolder(inputBus1, inputBus2, outputBus1, outputHatch1, patternBuffer, controller);
    }

    // Test for putting ingredient on the normal input bus when the pattern buffer exists on machine
    @TestHolder
    @GameTest(template = "gtpm:patternbuffertest", batch = "PatternBuffer", setupTicks = 40, timeoutTicks = 200)
    public static void patternBufferNormalInputBusTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.patternBuffer.onPatternChange(0); // Jank forced pattern update, likely needed because of NBT
                                                    // placement structure bug
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Blocks.COBBLESTONE));
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Crafting items in same bus failed, expected STONE but was " +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
    }

    // Test for checking if pattern buffers work at all
    @TestHolder
    @GameTest(template = "gtpm:patternbuffertest", batch = "PatternBuffer", setupTicks = 40, timeoutTicks = 200)
    public static void patternBufferBasicRequestTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.patternBuffer.onPatternChange(0); // Jank forced pattern update, likely needed because of NBT
                                                    // placement structure bug

        IGrid grid = busHolder.patternBuffer.getGrid();

        ICraftingService craftingService = grid.getCraftingService();

        CableBusBlockEntity cbbe = helper.getBlockEntity(new BlockPos(3, 1, 1), CableBusBlockEntity.class);
        PatternEncodingTerminalPart terminal = (PatternEncodingTerminalPart) cbbe.getCableBus()
                .getPart(Direction.NORTH);

        Future<ICraftingPlan> plan = craftingService.beginCraftingCalculation(
                helper.getLevel(),
                () -> IActionSource.ofMachine(terminal),
                AEItemKey.of(Items.STONE),
                1,
                CalculationStrategy.REPORT_MISSING_ITEMS);

        helper.runAfterDelay(40, () -> {
            ICraftingPlan job;
            try {
                job = plan.get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                helper.fail("Job didn't get queued in 40 ticks");
                throw new RuntimeException("Oopsie, could not get job to start craft");
            }
            ICraftingSubmitResult result = craftingService.submitJob(job, null, null, true, IActionSource.empty());

            helper.assertTrue(result.successful(), "Could not queue crafting job");

            helper.succeedWhen(() -> {
                helper.assertTrue(
                        TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                                new ItemStack(Blocks.STONE)),
                        "Crafting items in same bus failed, expected STONE but was " +
                                ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
            });
        });
    }

    // Test for checking if pattern buffers work if you set distinct
    @TestHolder
    @GameTest(template = "gtpm:patternbuffertest", batch = "PatternBuffer", setupTicks = 40, timeoutTicks = 200)
    public static void patternBufferDistinctDoesNothingTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.patternBuffer.onPatternChange(0); // Jank forced pattern update, likely needed because of NBT
                                                    // placement structure bug
        busHolder.patternBuffer.setDistinct(true);

        IGrid grid = busHolder.patternBuffer.getGrid();
        ICraftingService craftingService = grid.getCraftingService();

        CableBusBlockEntity cbbe = helper.getBlockEntity(new BlockPos(3, 1, 1), CableBusBlockEntity.class);
        PatternEncodingTerminalPart terminal = (PatternEncodingTerminalPart) cbbe.getCableBus()
                .getPart(Direction.NORTH);

        Future<ICraftingPlan> plan = craftingService.beginCraftingCalculation(
                helper.getLevel(),
                () -> IActionSource.ofMachine(terminal),
                AEItemKey.of(Items.STONE),
                1,
                CalculationStrategy.REPORT_MISSING_ITEMS);

        helper.runAfterDelay(40, () -> {
            ICraftingPlan job;
            try {
                job = plan.get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                helper.fail("Job didn't get queued in 40 ticks");
                throw new RuntimeException("Oopsie, could not get job to start craft");
            }
            ICraftingSubmitResult result = craftingService.submitJob(job, null, null, true,
                    IActionSource.ofMachine(terminal));

            helper.assertTrue(result.successful(), "Could not queue crafting job");

            helper.succeedWhen(() -> {
                helper.assertTrue(
                        TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                                new ItemStack(Blocks.STONE)),
                        "Crafting items in same bus failed, expected STONE but was " +
                                ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
            });
        });
    }

    // Test for checking if pattern buffers work if you dye them
    @TestHolder
    @GameTest(template = "gtpm:patternbuffertest", batch = "PatternBuffer", setupTicks = 40, timeoutTicks = 200)
    public static void patternBufferDyeingDoesNothingTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.patternBuffer.onPatternChange(0); // Jank forced pattern update, likely needed because of NBT
                                                    // placement structure bug
        busHolder.patternBuffer.setPaintingColor(0xff);

        IGrid grid = busHolder.patternBuffer.getGrid();
        ICraftingService craftingService = grid.getCraftingService();

        CableBusBlockEntity cbbe = helper.getBlockEntity(new BlockPos(3, 1, 1), CableBusBlockEntity.class);
        PatternEncodingTerminalPart terminal = (PatternEncodingTerminalPart) cbbe.getCableBus()
                .getPart(Direction.NORTH);

        Future<ICraftingPlan> plan = craftingService.beginCraftingCalculation(
                helper.getLevel(),
                () -> IActionSource.ofMachine(terminal),
                AEItemKey.of(Items.STONE),
                1,
                CalculationStrategy.REPORT_MISSING_ITEMS);

        helper.runAfterDelay(40, () -> {
            ICraftingPlan job;
            try {
                job = plan.get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                helper.fail("Job didn't get queued in 40 ticks");
                throw new RuntimeException("Oopsie, could not get job to start craft");
            }
            ICraftingSubmitResult result = craftingService.submitJob(job, null, null, true, IActionSource.empty());

            helper.assertTrue(result.successful(), "Could not queue crafting job");

            helper.succeedWhen(() -> {
                helper.assertTrue(
                        TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                                new ItemStack(Blocks.STONE)),
                        "Crafting items in same bus failed, expected STONE but was " +
                                ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
            });
        });
    }
}
