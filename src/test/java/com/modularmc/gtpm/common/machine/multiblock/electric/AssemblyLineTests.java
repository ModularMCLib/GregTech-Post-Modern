package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

@EventBusSubscriber(modid = GTPM.MOD_ID)
public class AssemblyLineTests {

    private static GTRecipeType ASSLINE_RECIPE_TYPE;

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        ASSLINE_RECIPE_TYPE = TestUtils.getRecipeType("assline_tests");
        var assLineHandler = ASSLINE_RECIPE_TYPE.getAdditionHandler();
        assLineHandler.beginStaging();

        assLineHandler.addRuntimeStaging(ASSLINE_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_assline"))
                .inputItems(new ItemStack(Blocks.COBBLESTONE), new ItemStack(Blocks.ACACIA_WOOD))
                .inputFluids(new FluidStack(Fluids.WATER, 1), new FluidStack(Fluids.LAVA, 1))
                .outputItems(new ItemStack(Blocks.STONE))
                .EUt(GTValues.VA[GTValues.HV]).duration(1)
                // NBT has a schematic in it with an EV energy input hatch
                .build());
        assLineHandler.completeStaging();
    }

    private record BusHolder(ItemBusPartMachine inputBus1, ItemBusPartMachine inputBus2,
                             ItemBusPartMachine inputBus3, ItemBusPartMachine inputBus4,
                             FluidHatchPartMachine inputHatch1, FluidHatchPartMachine inputHatch2,
                             FluidHatchPartMachine inputHatch3, FluidHatchPartMachine inputHatch4,
                             ItemBusPartMachine outputBus1, WorkableMultiblockMachine controller) {}

    /**
     * Retrieves the busses for this specific template and force a multiblock structure check
     *
     * @param helper the GameTestHelper
     * @return the busses, in the BusHolder record.
     */
    private static BusHolder getBussesAndForm(GameTestHelper helper) {
        WorkableMultiblockMachine controller = helper.getBlockEntity(new BlockPos(0, 2, 0), WorkableMultiblockMachine.class);
        assert controller != null;
        TestUtils.formMultiblock(controller);
        controller.setRecipeType(ASSLINE_RECIPE_TYPE);
        ItemBusPartMachine inputBus1 = helper.getBlockEntity(new BlockPos(0, 0, 1), ItemBusPartMachine.class);
        ItemBusPartMachine inputBus2 = helper.getBlockEntity(new BlockPos(1, 0, 1), ItemBusPartMachine.class);
        ItemBusPartMachine inputBus3 = helper.getBlockEntity(new BlockPos(2, 0, 1), ItemBusPartMachine.class);
        ItemBusPartMachine inputBus4 = helper.getBlockEntity(new BlockPos(3, 0, 1), ItemBusPartMachine.class);
        ItemBusPartMachine outputBus1 = helper.getBlockEntity(new BlockPos(4, 0, 1), ItemBusPartMachine.class);
        FluidHatchPartMachine inputHatch1 = helper.getBlockEntity(BlockPos.ZERO, FluidHatchPartMachine.class);
        FluidHatchPartMachine inputHatch2 = helper.getBlockEntity(new BlockPos(1, 0, 0), FluidHatchPartMachine.class);
        FluidHatchPartMachine inputHatch3 = helper.getBlockEntity(new BlockPos(2, 0, 0), FluidHatchPartMachine.class);
        FluidHatchPartMachine inputHatch4 = helper.getBlockEntity(new BlockPos(3, 0, 0), FluidHatchPartMachine.class);
        return new BusHolder(inputBus1, inputBus2, inputBus3, inputBus4,
                inputHatch1, inputHatch2, inputHatch3, inputHatch4, outputBus1, controller);
    }

    private static String describeState(BusHolder busHolder) {
        var logic = busHolder.controller.getRecipeLogic();
        var recipe = logic.getLastRecipe();
        return " state[status=" + logic.getStatus() +
                ", progress=" + logic.getProgress() + "/" + logic.getMaxProgress() +
                ", waiting=" + logic.getWaitingReason() +
                ", failures=" + logic.getFailureReasons() +
                ", lastRecipe=" + (recipe == null ? "null" : recipe.getId()) +
                ", input1=" + ItemUtil.getStack(busHolder.inputBus1.getInventory(), 0) +
                ", input2=" + ItemUtil.getStack(busHolder.inputBus2.getInventory(), 0) +
                ", fluid1=" + FluidUtil.getStack(busHolder.inputHatch1.tank, 0) +
                ", fluid2=" + FluidUtil.getStack(busHolder.inputHatch2.tank, 0) +
                ", outputStack=" + ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0) + "]";
    }

    private static void notifyInputsChanged(BusHolder busHolder) {
        busHolder.inputBus1.getInventory().onContentsChanged();
        busHolder.inputBus2.getInventory().onContentsChanged();
        busHolder.inputBus3.getInventory().onContentsChanged();
        busHolder.inputBus4.getInventory().onContentsChanged();
        busHolder.inputHatch1.tank.onContentsChanged();
        busHolder.inputHatch2.tank.onContentsChanged();
        busHolder.inputHatch3.tank.onContentsChanged();
        busHolder.inputHatch4.tank.onContentsChanged();
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeRunsTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch1.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.succeedOnTickWhen(2, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item didn't craft at the right tick with ok recipe" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName() +
                            describeState(busHolder));
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenItemsMovedByOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus3.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch1.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenFluidsMovedByOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch3.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenBothMovedByOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus3.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch3.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeRunsAndOnlyConsumesOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE, 2));
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD, 2));
        busHolder.inputHatch1.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 2));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 2));
        notifyInputsChanged(busHolder);
        helper.runAtTickTime(1, () -> {
            // All 4 inputs had 1 consumed
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.inputBus1.getInventory(), 0),
                            new ItemStack(Blocks.COBBLESTONE)),
                    "Assline consumed both items when it should have consumed one" + describeState(busHolder));
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.inputBus2.getInventory(), 0),
                            new ItemStack(Blocks.ACACIA_WOOD)),
                    "Assline consumed both items when it should have consumed one");
            helper.assertTrue(
                    TestUtils.isFluidStackEqual(FluidUtil.getStack(busHolder.inputHatch1.tank, 0),
                            new FluidStack(Fluids.WATER, 1)),
                    "Assline consumed both fluids when it should have consumed one");
            helper.assertTrue(
                    TestUtils.isFluidStackEqual(FluidUtil.getStack(busHolder.inputHatch2.tank, 0),
                            new FluidStack(Fluids.LAVA, 1)),
                    "Assline consumed both fluids when it should have consumed one");
        });
        helper.runAtTickTime(2, () -> {
            // First recipe finished
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item didn't craft at the right tick with ok recipe" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
            // All 4 inputs had the second one consumed
            helper.assertTrue(
                    ItemUtil.getStack(busHolder.inputBus1.getInventory(), 0).isEmpty(),
                    "Assline consumed didn't consume both items when it should have");
            helper.assertTrue(
                    ItemUtil.getStack(busHolder.inputBus2.getInventory(), 0).isEmpty(),
                    "Assline consumed didn't consume both items when it should have");
            helper.assertTrue(
                    FluidUtil.getStack(busHolder.inputHatch1.tank, 0).isEmpty(),
                    "Assline consumed didn't consume both fluids when it should have");
            helper.assertTrue(
                    FluidUtil.getStack(busHolder.inputHatch2.tank, 0).isEmpty(),
                    "Assline consumed didn't consume both fluids when it should have");
        });
        helper.runAtTickTime(3, () -> {
            // Recipe 2 has finished
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE, 2)),
                    "Item didn't craft at the right tick with ok recipe" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenItemsSwappedTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch1.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenFluidsSwappedTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch1.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenBothSwappedTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().storage.set(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus1.getInventory().storage.set(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.getStorages()[0].set(new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch1.tank.getStorages()[0].set(new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            ItemUtil.getStack(busHolder.outputBus1.getInventory(), 0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }
}
