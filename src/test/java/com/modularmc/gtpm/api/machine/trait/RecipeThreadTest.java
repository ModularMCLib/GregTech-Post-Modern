package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.data.machines.GCYMMachines;
import com.modularmc.gtpm.common.machine.multiblock.part.HyperthreadHatchPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;

import static com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTPM.MOD_ID)
public class RecipeThreadTest {

    private static final BlockPos HOST = new BlockPos(1, 1, 1);

    private static BlockEntityCreationInfo placeMachine(GameTestHelper helper) {
        helper.setBlock(HOST, GCYMMachines.LARGE_CENTRIFUGE.getBlock());
        var block = helper.getBlockEntity(HOST);
        return new BlockEntityCreationInfo(block.getType(), block.getBlockPos(), block.getBlockState());
    }

    private static void form(WorkableElectricMultiblockMachine machine, IMultiPart... parts) {
        var state = machine.getMultiblockState(DEFAULT_STRUCTURE);
        state.getFacts().set("parts", new ObjectLinkedOpenHashSet<>(parts));
        state.setError(null);
        machine.formStructure(DEFAULT_STRUCTURE);
    }

    private static GTRecipe recipe(int duration) {
        return GTRecipeTypes.CENTRIFUGE_RECIPES.recipeBuilder(GTPM.id("thread_test"))
                .inputItems(Items.COAL, 1).outputItems(Items.IRON_INGOT, 16).EUt(2).duration(duration).build();
    }

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "RecipeThreads")
    public static void hatchWakesIdleMachineAndCombinesWithStructure(GameTestHelper helper) {
        var info = placeMachine(helper);
        WorkableElectricMultiblockMachine host = helper.getBlockEntity(HOST);
        helper.setBlock(HOST.east(), GCYMMachines.HYPERTHREAD_HATCH[GTValues.UV].getBlock());
        HyperthreadHatchPartMachine hatch = helper.getBlockEntity(HOST.east());
        form(host, hatch);
        var logic = host.getRecipeLogic();
        helper.assertTrue(logic.threadCount() == 4 && logic.allocatedThreads() == 1, "Idle hatch allocated jobs");
        hatch.setThreadCount(1);
        logic.serverTick();
        helper.assertTrue(!logic.hasMultipleThreads(), "Single thread kept the scheduler");
        hatch.setThreadCount(3);
        helper.assertTrue(logic.threadCount() == 3, "Changing the hatch required reforming the machine");

        var machine = new TestMachine(helper, info);
        form(machine, hatch);
        machine.setSections(3);
        helper.assertTrue(machine.getRecipeLogic().threadCount() == 5, "Machine lost its two extra sections");
        form(machine);
        helper.assertTrue(machine.getRecipeLogic().threadCount() == 3, "Removed hatch still supplied threads");
        helper.succeed();
    }

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "RecipeThreads")
    public static void growingAndShrinkingPreservesFirstJobAndSyncsOnlyAllocatedSlots(GameTestHelper helper) {
        var info = placeMachine(helper);
        var host = new TestMachine(helper, info);
        var client = new TestMachine(helper, info);
        var lookup = helper.getLevel().registryAccess();
        form(host);
        var logic = host.getRecipeLogic();
        var mirror = client.getRecipeLogic();
        var storage = logic.getSyncDataHolder();
        var first = logic.thread(0);
        var recipe = recipe(4);
        host.input.setStackInSlot(0, new ItemStack(Items.COAL, 2));
        helper.assertTrue(logic.threadCount() == 1 && logic.allocatedThreads() == 1, "Unexpected default limit");
        logic.setupRecipe(recipe);
        logic.serverTick();
        mirror.getSyncDataHolder().applyClientNetworkUpdate(lookup, storage.collectClientNetworkChanges(lookup, true),
                true);

        host.setSections(3_000_000_000L);
        helper.assertTrue(logic.threadCount() == 3_000_000_000L && logic.allocatedThreads() == 1, "Eager allocation");
        logic.setupRecipe(recipe);
        helper.assertTrue(logic.thread(0) == first && first.getProgress() == 1, "First job was restarted");
        helper.assertTrue(storage.scanAndMarkChanges(lookup), "Growth did not trigger a delta");
        mirror.getSyncDataHolder().applyClientNetworkUpdate(lookup, storage.collectClientNetworkChanges(lookup, false));
        helper.assertTrue(mirror.allocatedThreads() == 2 && mirror.thread(1).isWorking(), "Missing second job");

        host.setSections(1);
        for (int tick = 0; tick < 3; tick++) logic.serverTick();
        host.input.setStackInSlot(0, new ItemStack(Items.COAL));
        logic.setupRecipe(recipe);
        helper.assertTrue(!host.input.getStackInSlot(0).isEmpty(), "Draining job did not count against the new limit");
        logic.serverTick();
        helper.assertTrue(storage.scanAndMarkChanges(lookup), "Removal did not trigger a delta");
        mirror.getSyncDataHolder().applyClientNetworkUpdate(lookup, storage.collectClientNetworkChanges(lookup, false));
        helper.assertTrue(!logic.hasMultipleThreads() && !mirror.hasMultipleThreads(), "Stale extra jobs");
        helper.assertTrue(host.output.getStackInSlot(0).getCount() == 32, "Lost a paid job during downgrade");
        helper.succeed();
    }

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "RecipeThreads")
    public static void duplicatePolicyAndPowerBudgetApplyBeforeConsumingInputs(GameTestHelper helper) {
        var machine = new TestMachine(helper, placeMachine(helper));
        helper.setBlock(HOST.east(), GCYMMachines.HYPERTHREAD_HATCH[GTValues.UV].getBlock());
        HyperthreadHatchPartMachine hatch = helper.getBlockEntity(HOST.east());
        form(machine, hatch);
        var logic = machine.getRecipeLogic();
        machine.input.setStackInSlot(0, new ItemStack(Items.COAL, 4));
        var recipe = recipe(3);
        logic.setupRecipe(recipe);
        logic.setupRecipe(recipe.copy());
        helper.assertTrue(machine.input.getStackInSlot(0).getCount() == 3, "Duplicate consumed a second input");
        hatch.setAllowDuplicates(true);
        logic.setupRecipe(recipe);
        logic.setupRecipe(recipe);
        helper.assertTrue(logic.allocatedThreads() == 2 && machine.input.getStackInSlot(0).getCount() == 2,
                "Exceeded the shared 4 EU/t budget");
        logic.serverTick();
        helper.assertTrue(machine.energy.getEnergyStored() == 60, "Jobs did not draw from the same energy container");
        helper.succeed();
    }

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "RecipeThreads")
    public static void downgradedJobDeliversOnlyRemainingOutputAfterReload(GameTestHelper helper) {
        var info = placeMachine(helper);
        var machine = new TestMachine(helper, info);
        form(machine);
        machine.setSections(2);
        var logic = machine.getRecipeLogic();
        var recipe = recipe(1);
        machine.input.setStackInSlot(0, new ItemStack(Items.COAL, 2));
        logic.setupRecipe(recipe);
        logic.setupRecipe(recipe);
        machine.output.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 44));
        logic.serverTick();
        helper.assertTrue(logic.thread(1).isWaiting() && machine.output.getStackInSlot(0).getCount() == 64,
                "Second job should have delivered four items");
        var lookup = helper.getLevel().registryAccess();
        var restored = new TestMachine(helper, info);
        restored.loadWithComponents(machine.saveCustomOnly(lookup), lookup);
        form(restored);
        var resumed = restored.getRecipeLogic();
        helper.assertTrue(resumed.threadCount() == 1 && resumed.thread(1).isWaiting(), "Missing pending output");
        resumed.serverTick();
        resumed.serverTick();
        helper.assertTrue(restored.output.getStackInSlot(0).getCount() == 12, "Replayed or lost the delivery");
        helper.assertTrue(resumed.allocatedThreads() == 1 && resumed.isIdle(), "Drained job was retained");
        helper.succeed();
    }

    private static final class TestMachine extends WorkableElectricMultiblockMachine {

        private final NotifiableEnergyContainer energy = attachTrait(
                NotifiableEnergyContainer.receiverContainer(64, 4, 1));
        private final NotifiableItemStackHandler input = attachTrait(new NotifiableItemStackHandler(1, IO.IN));
        private final NotifiableItemStackHandler output = attachTrait(new NotifiableItemStackHandler(1, IO.OUT));

        private TestMachine(GameTestHelper helper, BlockEntityCreationInfo info) {
            super(info);
            setLevel(helper.getLevel());
            energy.setEnergyStored(64);
        }

        private void setSections(long count) {
            getMultiblockState(DEFAULT_STRUCTURE).getFacts().set("sections", count);
            getRecipeLogic().refreshThreads();
        }

        @Override
        public long modifyThreadCount(long supplied) {
            long sections = getMultiblockState(DEFAULT_STRUCTURE).getFacts().getOrDefault("sections", 1L);
            return supplied + (sections - 1);
        }

        @Override
        public boolean allowsDuplicateRecipes() {
            return true;
        }

        @Override
        public GTRecipeType getRecipeType() {
            return GTRecipeTypes.DUMMY_RECIPES;
        }
    }
}
