package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.machine.multiblock.part.DataAccessHatchMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.FluidHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;
import com.modularmc.gtpm.utils.ResearchManager;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTPM.MOD_ID)
public class AssemblyLineTests {

    private static final int INPUT_COLOR = 0xAA2211;
    private static GTRecipeType ASSLINE_RECIPE_TYPE;

    @BeforeBatch(batch = "Assline")
    public static void prepare(ServerLevel level) {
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
        assLineHandler.addRuntimeStaging(ASSLINE_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_assline_running"))
                .inputItems(new ItemStack(Items.IRON_BLOCK))
                .outputItems(new ItemStack(Items.DIAMOND, 2))
                .perTick(true).inputFluids(new FluidStack(Fluids.WATER, 1)).perTick(false)
                .EUt(GTValues.V[GTValues.EV]).duration(20)
                .build());
        assLineHandler.completeStaging();
    }

    private record BusHolder(ItemBusPartMachine inputBus1, ItemBusPartMachine inputBus2,
                             ItemBusPartMachine inputBus3, ItemBusPartMachine inputBus4,
                             FluidHatchPartMachine inputHatch1, FluidHatchPartMachine inputHatch2,
                             FluidHatchPartMachine inputHatch3, FluidHatchPartMachine inputHatch4,
                             ItemBusPartMachine outputBus1, AssemblyLineMachine controller) {}

    /**
     * Retrieves the busses for this specific template and force a multiblock structure check
     *
     * @param helper the GameTestHelper
     * @return the busses, in the BusHolder record.
     */
    private static BusHolder getBussesAndForm(GameTestHelper helper) {
        AssemblyLineMachine controller = (AssemblyLineMachine) helper.getBlockEntity(new BlockPos(0, 3, 0));
        assert controller != null;
        TestUtils.formMultiblock(controller);
        controller.setRecipeType(ASSLINE_RECIPE_TYPE);
        ItemBusPartMachine inputBus1 = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(0, 1, 1));
        ItemBusPartMachine inputBus2 = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(1, 1, 1));
        ItemBusPartMachine inputBus3 = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(2, 1, 1));
        ItemBusPartMachine inputBus4 = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(3, 1, 1));
        ItemBusPartMachine outputBus1 = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(4, 1, 1));
        FluidHatchPartMachine inputHatch1 = (FluidHatchPartMachine) helper.getBlockEntity(new BlockPos(0, 1, 0));
        FluidHatchPartMachine inputHatch2 = (FluidHatchPartMachine) helper.getBlockEntity(new BlockPos(1, 1, 0));
        FluidHatchPartMachine inputHatch3 = (FluidHatchPartMachine) helper.getBlockEntity(new BlockPos(2, 1, 0));
        FluidHatchPartMachine inputHatch4 = (FluidHatchPartMachine) helper.getBlockEntity(new BlockPos(3, 1, 0));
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
                ", input1=" + busHolder.inputBus1.getInventory().getStackInSlot(0) +
                ", input2=" + busHolder.inputBus2.getInventory().getStackInSlot(0) +
                ", fluid1=" + busHolder.inputHatch1.tank.getFluidInTank(0) +
                ", fluid2=" + busHolder.inputHatch2.tank.getFluidInTank(0) +
                ", outputStack=" + busHolder.outputBus1.getInventory().getStackInSlot(0) + "]";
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

    @TestHolder()
    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeRunsTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.succeedOnTickWhen(2, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item didn't craft at the right tick with ok recipe" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName() +
                            describeState(busHolder));
        });
    }

    @TestHolder()
    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenItemsMovedByOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus3.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenFluidsMovedByOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch3.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenBothMovedByOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus3.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch3.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeRunsAndOnlyConsumesOneTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 2));
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD, 2));
        busHolder.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 2));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 2));
        notifyInputsChanged(busHolder);
        helper.runAtTickTime(1, () -> {
            // All 4 inputs had 1 consumed
            helper.assertTrue(
                    TestUtils.isItemStackEqual(busHolder.inputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.COBBLESTONE)),
                    "Assline consumed both items when it should have consumed one" + describeState(busHolder));
            helper.assertTrue(
                    TestUtils.isItemStackEqual(busHolder.inputBus2.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.ACACIA_WOOD)),
                    "Assline consumed both items when it should have consumed one");
            helper.assertTrue(
                    TestUtils.isFluidStackEqual(busHolder.inputHatch1.tank.getFluidInTank(0),
                            new FluidStack(Fluids.WATER, 1)),
                    "Assline consumed both fluids when it should have consumed one");
            helper.assertTrue(
                    TestUtils.isFluidStackEqual(busHolder.inputHatch2.tank.getFluidInTank(0),
                            new FluidStack(Fluids.LAVA, 1)),
                    "Assline consumed both fluids when it should have consumed one");
        });
        helper.runAtTickTime(2, () -> {
            // First recipe finished
            helper.assertTrue(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item didn't craft at the right tick with ok recipe" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
            // All 4 inputs had the second one consumed
            helper.assertTrue(
                    busHolder.inputBus1.getInventory().getStackInSlot(0).isEmpty(),
                    "Assline consumed didn't consume both items when it should have");
            helper.assertTrue(
                    busHolder.inputBus2.getInventory().getStackInSlot(0).isEmpty(),
                    "Assline consumed didn't consume both items when it should have");
            helper.assertTrue(
                    busHolder.inputHatch1.tank.getFluidInTank(0).isEmpty(),
                    "Assline consumed didn't consume both fluids when it should have");
            helper.assertTrue(
                    busHolder.inputHatch2.tank.getFluidInTank(0).isEmpty(),
                    "Assline consumed didn't consume both fluids when it should have");
        });
        helper.runAtTickTime(3, () -> {
            // Recipe 2 has finished
            helper.assertTrue(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE, 2)),
                    "Item didn't craft at the right tick with ok recipe" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenItemsSwappedTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenFluidsSwappedTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void AsslineRecipeDoesntRunWhenBothSwappedTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus2.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        busHolder.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.ACACIA_WOOD));
        busHolder.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1));
        busHolder.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1));
        notifyInputsChanged(busHolder);
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(busHolder.outputBus1.getInventory().getStackInSlot(0),
                            new ItemStack(Blocks.STONE)),
                    "Item crafted with inputs moved" +
                            busHolder.outputBus1.getInventory().getStackInSlot(0).getDisplayName());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void MissingTickInputsDoNotConsumeStartupItems(GameTestHelper helper) {
        var buses = getBussesAndForm(helper);
        var logic = buses.controller.getRecipeLogic();
        var energy = buses.controller.getEnergyContainer();
        energy.removeEnergy(energy.getEnergyStored());
        buses.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 32));
        buses.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_BLOCK));
        notifyInputsChanged(buses);
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isIdle() && buses.inputBus1.getInventory().getStackInSlot(0).getCount() == 1,
                "Missing EU consumed startup items" + describeState(buses));
        helper.assertTrue(buses.inputHatch1.tank.getFluidInTank(0).getAmount() == 32,
                "Missing EU consumed tick fluid");

        buses.inputHatch1.tank.setFluidInTank(0, FluidStack.EMPTY);
        energy.changeEnergy(energy.getEnergyCapacity());
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isIdle() && buses.inputBus1.getInventory().getStackInSlot(0).getCount() == 1,
                "Missing tick fluid consumed startup items" + describeState(buses));

        buses.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 32));
        logic.findAndHandleRecipe();
        GTRecipe recipe = assertStarted(helper, buses);
        long before = energy.getEnergyStored();
        logic.handleRecipeWorking();
        helper.assertTrue(logic.getProgress() == 1 && energy.getEnergyStored() == before - recipe.getInputEUt() &&
                buses.inputHatch1.tank.getFluidInTank(0).getAmount() == 31 &&
                buses.inputBus1.getInventory().getStackInSlot(0).isEmpty(),
                "Powered recipe did not consume the expected startup item, tick fluid and EU" + describeState(buses));
        helper.succeed();
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void RunningRecipeResumesWithSavedGroup(GameTestHelper helper) {
        assertRunningRecipeSurvivesReload(helper, false);
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void RunningRecipeResumesFromLegacySave(GameTestHelper helper) {
        assertRunningRecipeSurvivesReload(helper, true);
    }

    private static void assertRunningRecipeSurvivesReload(GameTestHelper helper, boolean legacy) {
        var buses = getBussesAndForm(helper);
        if (!legacy) {
            buses.inputBus1.setPaintingColor(INPUT_COLOR);
            buses.inputHatch1.setPaintingColor(INPUT_COLOR);
        }
        startRunningRecipe(buses, 1);
        GTRecipe recipe = assertStarted(helper, buses);
        buses.controller.getRecipeLogic().handleRecipeWorking();
        helper.assertTrue(buses.controller.getRecipeLogic().getProgress() == 1 &&
                buses.inputBus1.getInventory().getStackInSlot(0).isEmpty(),
                "Expected active progress after consuming the only startup item" + describeState(buses));

        var level = helper.getLevel();
        var pos = buses.controller.getBlockPos();
        var state = buses.controller.getBlockState();
        var tag = buses.controller.saveWithFullMetadata(level.registryAccess());
        var syncData = tag.getCompound(GTPM.MOD_ID + "_sync_data");
        String groupKey = SyncFieldData.key("activeRecipeGroup").toString();
        helper.assertTrue(syncData.contains(groupKey), "Active group metadata was not saved");
        if (legacy) syncData.remove(groupKey);
        level.removeBlockEntity(pos);
        var restored = BlockEntity.loadStatic(pos, state, tag, level.registryAccess());
        helper.assertTrue(restored instanceof AssemblyLineMachine, "Failed to restore the assembly line block entity");
        level.setBlockEntity(restored);
        var reloaded = getBussesAndForm(helper);
        var logic = reloaded.controller.getRecipeLogic();
        var energy = reloaded.controller.getEnergyContainer();
        long before = energy.getEnergyStored();
        helper.assertTrue(logic.isWorking() && logic.getProgress() == 1,
                "Active recipe progress did not survive the block entity load" + describeState(reloaded));

        if (!legacy) {
            reloaded.inputBus1.setPaintingColor(0x2255BB);
            reloaded.inputHatch1.setPaintingColor(0x2255BB);
            reloaded.inputHatch2.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 32));
            logic.handleRecipeWorking();
            helper.assertTrue(logic.isWaiting() && logic.getProgress() == 1 && energy.getEnergyStored() == before &&
                    reloaded.inputHatch2.tank.getFluidInTank(0).getAmount() == 32,
                    "A missing saved group consumed resources from another group" + describeState(reloaded));
            reloaded.inputBus1.setPaintingColor(INPUT_COLOR);
            reloaded.inputHatch1.setPaintingColor(INPUT_COLOR);
        }

        logic.handleRecipeWorking();
        helper.assertTrue(logic.isWorking() && logic.getProgress() == 2 &&
                energy.getEnergyStored() == before - recipe.getInputEUt() &&
                reloaded.inputHatch1.tank.getFluidInTank(0).getAmount() == 62 &&
                reloaded.inputBus1.getInventory().getStackInSlot(0).isEmpty(),
                "Restored recipe did not resume against its original inputs" + describeState(reloaded));
        helper.succeed();
    }

    @GameTest(template = "ass_line_4aev_4in", batch = "Assline")
    public static void BlockedOutputsFinishOnceAfterSpaceIsAvailable(GameTestHelper helper) {
        var buses = getBussesAndForm(helper);
        startRunningRecipe(buses, 2);
        var recipe = assertStarted(helper, buses);
        var expectedOutput = new ItemStack(Items.DIAMOND, 2);
        var recipeOutputs = RecipeHelper.getOutputItems(recipe);
        helper.assertTrue(recipeOutputs.size() == 1 &&
                TestUtils.isItemStackEqual(recipeOutputs.getFirst(), expectedOutput),
                "The active recipe must produce two diamonds");
        var logic = buses.controller.getRecipeLogic();
        var output = buses.outputBus1.getInventory();
        // Fill the data hatch too: its recipe inventory supports output as well as input.
        var dataHatch = (DataAccessHatchMachine) helper.getBlockEntity(new BlockPos(1, 3, 0));
        var researchData = GTItems.TOOL_DATA_STICK.asStack();
        researchData.set(GTDataComponents.RESEARCH_ITEM,
                new ResearchManager.ResearchItem("blocked_output_test", ASSLINE_RECIPE_TYPE));
        for (int slot = 0; slot < dataHatch.importItems.getSlots(); slot++) {
            dataHatch.importItems.setStackInSlot(slot, researchData.copy());
        }
        output.setStackInSlot(0, new ItemStack(Items.DIAMOND, 63));
        for (int slot = 1; slot < output.getSlots(); slot++) {
            output.setStackInSlot(slot, new ItemStack(Items.OBSIDIAN, 64));
        }
        helper.assertFalse(RecipeHelper.matchRecipeOutputs(buses.controller, recipe).isSuccess(),
                "The fixture still has enough capacity to finish the recipe");

        var definition = buses.controller.getDefinition();
        var previous = definition.getAfterWorking();
        int[] callbacks = { 0 };
        definition.setAfterWorking(machine -> {
            previous.accept(machine);
            if (machine == buses.controller) {
                helper.assertTrue(output.getStackInSlot(0).isEmpty(), "Completion callback ran after output insertion");
                callbacks[0]++;
            }
        });
        try {
            int duration = logic.getDuration();
            for (int tick = 0; tick < duration + 3; tick++) logic.serverTick();
            helper.assertTrue(logic.isWaiting() && logic.getProgress() == duration &&
                    logic.getConsecutiveRecipes() == 0 && callbacks[0] == 0 &&
                    output.getStackInSlot(0).getCount() == 63,
                    "A blocked finish triggered callbacks, counted a recipe or inserted partial output" +
                            describeState(buses));

            output.setStackInSlot(0, ItemStack.EMPTY);
            logic.serverTick();
            helper.assertTrue(logic.isWorking() && logic.getProgress() == 0 && logic.getConsecutiveRecipes() == 1 &&
                    callbacks[0] == 1 && TestUtils.isItemStackEqual(output.getStackInSlot(0), expectedOutput),
                    "An unblocked finish did not commit exactly one recipe" + describeState(buses));
        } finally {
            definition.setAfterWorking(previous);
        }
        helper.succeed();
    }

    private static void startRunningRecipe(BusHolder buses, int startupItems) {
        var energy = buses.controller.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
        buses.inputHatch1.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 64));
        buses.inputBus1.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, startupItems));
        notifyInputsChanged(buses);
        buses.controller.getRecipeLogic().findAndHandleRecipe();
    }

    private static GTRecipe assertStarted(GameTestHelper helper, BusHolder buses) {
        var logic = buses.controller.getRecipeLogic();
        var recipe = logic.getLastRecipe();
        helper.assertTrue(logic.isWorking() && recipe != null && logic.getDuration() > 1,
                "Expected a multi-tick recipe to start" + describeState(buses));
        return recipe;
    }
}
