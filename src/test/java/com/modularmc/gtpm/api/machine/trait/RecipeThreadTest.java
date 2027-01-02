package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.multiblock.TierEffect;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.lookup.RecipeSearch;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.data.machines.GCYMMachines;
import com.modularmc.gtpm.common.machine.multiblock.part.HyperthreadHatchPartMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;

import java.util.List;

import static com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

@EventBusSubscriber(modid = GTPM.MOD_ID)
public class RecipeThreadTest {

    private static final BlockPos HOST = new BlockPos(1, 1, 1);

    private static BlockEntityCreationInfo placeMachine(GameTestHelper helper) {
        helper.setBlock(HOST, GCYMMachines.LARGE_CENTRIFUGE.getBlock());
        var block = helper.getBlockEntity(HOST, BlockEntity.class);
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
    @GameTest(template = "gtpm:empty_5x5", batch = "RecipeThreads")
    public static void hatchWakesIdleMachineAndCombinesWithStructure(GameTestHelper helper) {
        var info = placeMachine(helper);
        WorkableElectricMultiblockMachine host = helper.getBlockEntity(HOST, WorkableElectricMultiblockMachine.class);
        helper.setBlock(HOST.east(), GCYMMachines.HYPERTHREAD_HATCH[GTValues.UV].getBlock());
        HyperthreadHatchPartMachine hatch = helper.getBlockEntity(HOST.east(), HyperthreadHatchPartMachine.class);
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
    @GameTest(template = "gtpm:empty_5x5", batch = "RecipeThreads")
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
        host.input.storage.set(0, new ItemStack(Items.COAL, 2));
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
        host.input.storage.set(0, new ItemStack(Items.COAL));
        logic.setupRecipe(recipe);
        helper.assertTrue(!ItemUtil.getStack(host.input, 0).isEmpty(), "Draining job did not count against the new limit");
        logic.serverTick();
        helper.assertTrue(storage.scanAndMarkChanges(lookup), "Removal did not trigger a delta");
        mirror.getSyncDataHolder().applyClientNetworkUpdate(lookup, storage.collectClientNetworkChanges(lookup, false));
        helper.assertTrue(!logic.hasMultipleThreads() && !mirror.hasMultipleThreads(), "Stale extra jobs");
        helper.assertTrue(ItemUtil.getStack(host.output, 0).getCount() == 32, "Lost a paid job during downgrade");
        helper.succeed();
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "RecipeThreads")
    public static void duplicatePolicyAndPowerBudgetApplyBeforeConsumingInputs(GameTestHelper helper) {
        var machine = new TestMachine(helper, placeMachine(helper));
        helper.setBlock(HOST.east(), GCYMMachines.HYPERTHREAD_HATCH[GTValues.UV].getBlock());
        HyperthreadHatchPartMachine hatch = helper.getBlockEntity(HOST.east(), HyperthreadHatchPartMachine.class);
        form(machine, hatch);
        var logic = machine.getRecipeLogic();
        machine.input.storage.set(0, new ItemStack(Items.COAL, 4));
        var recipe = recipe(3);
        logic.setupRecipe(recipe);
        logic.setupRecipe(recipe.copy());
        helper.assertTrue(ItemUtil.getStack(machine.input, 0).getCount() == 3, "Duplicate consumed a second input");
        hatch.setAllowDuplicates(true);
        logic.setupRecipe(recipe);
        logic.setupRecipe(recipe);
        helper.assertTrue(logic.allocatedThreads() == 2 && ItemUtil.getStack(machine.input, 0).getCount() == 2,
                "Exceeded the shared 4 EU/t budget");
        logic.serverTick();
        helper.assertTrue(machine.energy.getEnergyStored() == 60, "Jobs did not draw from the same energy container");
        helper.succeed();
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "RecipeThreads")
    public static void downgradedJobDeliversOnlyRemainingOutputAfterReload(GameTestHelper helper) {
        var info = placeMachine(helper);
        var machine = new TestMachine(helper, info);
        form(machine);
        machine.setSections(2);
        var logic = machine.getRecipeLogic();
        var recipe = recipe(1);
        machine.input.storage.set(0, new ItemStack(Items.COAL, 2));
        logic.setupRecipe(recipe);
        logic.setupRecipe(recipe);
        machine.output.storage.set(0, new ItemStack(Items.IRON_INGOT, 44));
        logic.serverTick();
        helper.assertTrue(logic.thread(1).isWaiting() && ItemUtil.getStack(machine.output, 0).getCount() == 64,
                "Second job should have delivered four items");
        var lookup = helper.getLevel().registryAccess();
        var restored = new TestMachine(helper, info);
        try (var reporter = new ProblemReporter.ScopedCollector(restored.problemPath(), LogUtils.getLogger())) {
            restored.loadCustomOnly(TagValueInput.create(reporter, lookup, machine.saveCustomOnly(lookup)));
        }
        form(restored);
        var resumed = restored.getRecipeLogic();
        helper.assertTrue(resumed.threadCount() == 1 && resumed.thread(1).isWaiting(), "Missing pending output");
        resumed.serverTick();
        resumed.serverTick();
        helper.assertTrue(ItemUtil.getStack(restored.output, 0).getCount() == 12, "Replayed or lost the delivery");
        helper.assertTrue(resumed.allocatedThreads() == 1 && resumed.isIdle(), "Drained job was retained");
        helper.succeed();
    }

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        var type = TestUtils.getRecipeType("thread_dispatch");
        var recipes = type.getAdditionHandler();
        recipes.beginStaging();
        recipes.addRuntimeStaging(type.recipeBuilder("thread_coal")
                .inputItems(Items.COAL, 1).outputItems(Items.IRON_INGOT, 1).EUt(2).duration(4).build());
        recipes.addRuntimeStaging(type.recipeBuilder("thread_copper")
                .inputItems(Items.COPPER_INGOT, 1).outputItems(Items.IRON_INGOT, 2).EUt(2).duration(4).build());
        recipes.completeStaging();
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "RecipeThreads")
    public static void oneSearchAssignsDifferentMatchesWithoutConsumingDuringLookup(GameTestHelper helper) {
        var machine = new TestMachine(helper, placeMachine(helper));
        helper.setBlock(HOST.east(), GCYMMachines.HYPERTHREAD_HATCH[GTValues.UV].getBlock());
        HyperthreadHatchPartMachine hatch = helper.getBlockEntity(HOST.east(), HyperthreadHatchPartMachine.class);
        hatch.setAllowDuplicates(false);
        form(machine, hatch);
        machine.setRecipeType(TestUtils.getRecipeType("thread_dispatch"));
        machine.input.storage.set(0, new ItemStack(Items.COAL, 2));
        machine.input.storage.set(1, new ItemStack(Items.COPPER_INGOT));
        var logic = machine.getRecipeLogic();
        var search = RecipeSearch.open(machine);
        helper.assertTrue(search != null && search.next(false) != null, "Missing candidate");
        helper.assertTrue(!logic.isActive() && logic.allocatedThreads() == 1 &&
                ItemUtil.getStack(machine.input, 0).getCount() == 2 && ItemUtil.getStack(machine.input, 1).getCount() == 1,
                "Searching claimed a thread or consumed materials");

        machine.input.scans = 0;
        logic.findAndHandleRecipe();
        helper.assertTrue(machine.input.scans == 1, "Each job opened a new search");
        helper.assertTrue(logic.allocatedThreads() == 2 && ItemUtil.getStack(machine.input, 0).getCount() == 1 &&
                ItemUtil.getStack(machine.input, 1).isEmpty(), "Missing assignment");
        helper.assertFalse(logic.thread(0).getLastRecipe().id.equals(logic.thread(1).getLastRecipe().id),
                "The second job reused the first input");
        for (int tick = 0; tick < 4; tick++) logic.serverTick();
        helper.assertTrue(ItemUtil.getStack(machine.output, 0).getCount() == 3, "Wrong combined output");
        helper.succeed();
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "RecipeThreads")
    public static void repeatedMatchRechecksRemainingPowerAndStock(GameTestHelper helper) {
        var machine = new TestMachine(helper, placeMachine(helper));
        form(machine);
        machine.setRecipeType(TestUtils.getRecipeType("thread_dispatch"));
        machine.setSections(8);
        machine.input.storage.set(0, new ItemStack(Items.COAL, 3));
        var logic = machine.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(machine.input.scans == 1 && logic.allocatedThreads() == 2,
                "Two affordable jobs should take one search");
        helper.assertTrue(ItemUtil.getStack(machine.input, 0).getCount() == 1, "Overcommitted the power budget");
        for (int tick = 0; tick < 3; tick++) logic.serverTick();
        helper.assertTrue(machine.input.scans == 1, "A job's own input debit reopened the search");
        logic.serverTick();
        helper.assertTrue(machine.input.isEmpty() && logic.thread(0).isWorking() && !logic.thread(1).isWorking(),
                "A single remaining item started more than one job");
        helper.succeed();
    }

    private static final class CountingInput extends NotifiableItemStackHandler {

        private int scans;

        private CountingInput() {
            super(2, IO.IN);
        }

        @Override
        public List<Object> getContents() {
            scans++;
            return super.getContents();
        }
    }

    private static final class TestMachine extends WorkableElectricMultiblockMachine {

        private static final TierEffect<MultiblockControllerMachine> EXTRA_THREADS = TierEffect.whenFormed(
                DEFAULT_STRUCTURE, facts -> facts.getOrDefault("sections", 1L) - 1, TipSpec.EMPTY);

        private final NotifiableEnergyContainer energy = attachTrait(
                NotifiableEnergyContainer.receiverContainer(64, 4, 1));
        private final CountingInput input = attachTrait(new CountingInput());
        private final NotifiableItemStackHandler output = attachTrait(new NotifiableItemStackHandler(1, IO.OUT));

        private TestMachine(GameTestHelper helper, BlockEntityCreationInfo info) {
            super(info);
            setLevel(helper.getLevel());
            energy.setEnergyStored(64);
            setRecipeType(GTRecipeTypes.DUMMY_RECIPES);
        }

        private void setSections(long count) {
            getMultiblockState(DEFAULT_STRUCTURE).getFacts().set("sections", count);
            getRecipeLogic().refreshThreads();
        }

        @Override
        public long getMaxThreads() {
            return EXTRA_THREADS.addTo(super.getMaxThreads(), this);
        }

        @Override
        protected boolean allowsDuplicatesWithoutHatch() {
            return true;
        }
    }
}
