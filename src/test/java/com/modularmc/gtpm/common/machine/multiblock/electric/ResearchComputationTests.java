package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.block.PipeBlock;
import com.modularmc.gtpm.api.capability.GTCapability;
import com.modularmc.gtpm.api.computation.ComputationPort;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.trait.ComputationPortTrait;
import com.modularmc.gtpm.api.machine.trait.DirectComputationPortTrait;
import com.modularmc.gtpm.api.machine.trait.NetworkedComputationContainer;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.blockentity.OpticalPipeBlockEntity;
import com.modularmc.gtpm.common.computation.ComputationSolver;
import com.modularmc.gtpm.common.data.GTBlocks;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.data.machines.GTResearchMachines;
import com.modularmc.gtpm.common.machine.multiblock.electric.research.DataBankMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.research.HPCAMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.research.ResearchStationMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ObjectHolderMachine;
import com.modularmc.gtpm.common.machine.storage.CreativeComputationProviderMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;

import java.util.concurrent.atomic.AtomicBoolean;

import static com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

/**
 * Tests for the Research Station / HPCA computation system.
 * The structures used here are:
 * {@code research_computer} - a Research Station fed by a Creative Computation Provider over an optical pipe.
 * {@code hpca} - a standalone HPCA (4 + 16 = 20 CWU/t) with a Computation Transmitter Hatch.
 * {@code research_computer_and_hpca} - a Research Station drawing computation from a real HPCA over optical pipes.
 */
@EventBusSubscriber(modid = GTPM.MOD_ID)
public class ResearchComputationTests {

    private static GTRecipeType RESEARCH_RECIPE_TYPE;

    // HPCA in the schematic creates 20 CWU/t
    private static final int RECIPE_CWUT = 16;

    // BlockPos's for the pipes to force a tick
    private static final BlockPos[] RESEARCH_COMPUTER_PIPES = { new BlockPos(7, 2, 1) };
    private static final BlockPos[] RESEARCH_COMPUTER_AND_HPCA_PIPES = { new BlockPos(7, 2, 1), new BlockPos(8, 2, 1) };

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        RESEARCH_RECIPE_TYPE = TestUtils.getRecipeType("research_computation_tests");
        var handler = RESEARCH_RECIPE_TYPE.getAdditionHandler();
        handler.beginStaging();
        // Research a data stick into a data orb so completion is observable in the object holder's data slot.
        handler.addRuntimeStaging(RESEARCH_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_research"))
                .inputItems(GTItems.TOOL_DATA_STICK.asStack())
                .outputItems(GTItems.TOOL_DATA_ORB.asStack())
                .EUt(GTValues.VA[GTValues.EV])
                .CWUt(RECIPE_CWUT)
                .totalCWU(48)
                .build());
        handler.completeStaging();
    }

    /**
     * Registers the optical pipe nodes into the level's pipe network.
     * <p>
     * When a structure template is placed in a GameTest world the pipe blocks are restored, but the scheduled block
     * tick that normally adds each pipe to the {@code LevelOpticalPipeNet} (queued by {@code onPlace}) never runs, so
     * the network is missing and computation cannot route through it. Calling the pipe block's tick directly performs
     * the same node addition, building the network exactly as it would form in-world.
     */
    private static void formOpticalPipeNet(GameTestHelper helper, BlockPos... pipePositions) {
        ServerLevel level = helper.getLevel();
        for (BlockPos rel : pipePositions) {
            BlockPos pos = helper.absolutePos(rel);
            BlockState state = level.getBlockState(pos);
            helper.assertTrue(state.getBlock() instanceof PipeBlock<?, ?, ?>,
                    "Expected an optical pipe at " + rel + " but found " + state.getBlock());
            ((PipeBlock<?, ?, ?>) state.getBlock()).tick(state, level, pos, level.getRandom());
        }
    }

    private static ResearchStationMachine formResearchStation(GameTestHelper helper) {
        ResearchStationMachine researchStation = helper.getBlockEntity(new BlockPos(4, 3, 1), ResearchStationMachine.class);
        helper.assertTrue(researchStation != null, "Research Station controller not found");
        TestUtils.formMultiblock(researchStation);
        researchStation.setRecipeType(RESEARCH_RECIPE_TYPE);
        return researchStation;
    }

    private static ObjectHolderMachine getObjectHolder(GameTestHelper helper) {
        ObjectHolderMachine holder = helper.getBlockEntity(new BlockPos(1, 3, 1), ObjectHolderMachine.class);
        helper.assertTrue(holder != null, "Object Holder not found");
        return holder;
    }

    private static IMultiPart dataPort(GameTestHelper helper, int x, int y, boolean transmitter) {
        var def = transmitter ? GTResearchMachines.DATA_HATCH_TRANSMITTER : GTResearchMachines.DATA_HATCH_RECEIVER;
        var pos = new BlockPos(x, y, 2);
        helper.setBlock(pos, def.getBlock().defaultBlockState()
                .setValue(def.getRotationState().property, transmitter ? Direction.EAST : Direction.WEST));
        return (IMultiPart) helper.getBlockEntity(pos, BlockEntity.class);
    }

    private static DataBankMachine bank(GameTestHelper helper, int x, IMultiPart... ports) {
        var pos = new BlockPos(x, 1, 1);
        helper.setBlock(pos, GTResearchMachines.DATA_BANK.getBlock());
        helper.setBlock(pos.above(), GTMachines.MAINTENANCE_HATCH.getBlock());
        DataBankMachine bank = helper.getBlockEntity(pos, DataBankMachine.class);
        var parts = new ObjectLinkedOpenHashSet<>(ports);
        parts.add((IMultiPart) helper.getBlockEntity(pos.above(), BlockEntity.class));
        var state = bank.getMultiblockState(DEFAULT_STRUCTURE);
        state.getFacts().set("parts", parts);
        state.setError(null);
        bank.formStructure(DEFAULT_STRUCTURE);
        bank.getWorkLogic().setStatus(WorkLogic.Status.WORKING);
        return bank;
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ResearchComputation")
    public static void chainedResearchFollowsDirectionAndLosesDisconnectedSources(GameTestHelper helper) {
        var id = GTPM.id("chained_research");
        var data = new BlockPos(4, 1, 3);
        helper.setBlock(data, GTResearchMachines.CREATIVE_DATA_ACCESS_HATCH.getBlock());
        // A -> B over a single cable, B -> C and C -> A via facing hatches.
        bank(helper, 1, (IMultiPart) helper.getBlockEntity(data, BlockEntity.class),
                dataPort(helper, 1, 1, true), dataPort(helper, 2, 3, false));
        var middle = bank(helper, 2, dataPort(helper, 3, 1, false), dataPort(helper, 1, 2, true));
        var end = bank(helper, 3, dataPort(helper, 2, 2, false), dataPort(helper, 1, 3, true));
        var pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, GTBlocks.OPTICAL_PIPES[0].get());
        OpticalPipeBlockEntity pipe = helper.getBlockEntity(pos, OpticalPipeBlockEntity.class);
        pipe.setConnection(Direction.WEST, true, false);
        pipe.setConnection(Direction.EAST, true, false);
        formOpticalPipeNet(helper, pos);
        var level = helper.getLevel();
        var west = level.getCapability(GTCapability.CAPABILITY_DATA_ACCESS, helper.absolutePos(pos), Direction.WEST);
        var east = level.getCapability(GTCapability.CAPABILITY_DATA_ACCESS, helper.absolutePos(pos), Direction.EAST);
        helper.assertFalse(west.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "Receiver sent data backwards");
        helper.assertTrue(east.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "Wrong cached cable direction");
        helper.assertTrue(end.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "Failed to forward through a bank");
        middle.setWorkingEnabled(false);
        helper.assertFalse(end.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "An offline bank still forwarded research");
        middle.setWorkingEnabled(true);
        middle.getWorkLogic().setStatus(WorkLogic.Status.WORKING);
        helper.assertTrue(end.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "Restored bank did not reconnect");
        pipe.setConnection(Direction.WEST, false, false);
        helper.assertFalse(end.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "Disconnected source was retained");
        pipe.setConnection(Direction.WEST, true, false);
        helper.assertTrue(end.isRecipeAvailable(RESEARCH_RECIPE_TYPE, id), "Cable did not reconnect");
        helper.succeed();
    }

    private static boolean researchFinished(ObjectHolderMachine holder) {
        // On completion the Research Station replaces the data slot's item with the recipe output (a data orb).
        return TestUtils.isItemStackEqual(holder.getDataItem(false), GTItems.TOOL_DATA_ORB.asStack());
    }

    private static void succeedWhenResearchFinished(GameTestHelper helper, ObjectHolderMachine holder) {
        helper.onEachTick(() -> {
            if (researchFinished(holder)) {
                helper.succeed();
            } else if (helper.getTick() >= 180) {
                helper.fail("Research recipe did not complete");
            }
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:research_computer_and_hpca", batch = "ResearchComputation", setupTicks = 40,
              timeoutTicks = 200)
    public static void ResearchStationAndHPCAWholeSystemResearchCompletesTest(GameTestHelper helper) {
        formOpticalPipeNet(helper, RESEARCH_COMPUTER_AND_HPCA_PIPES);
        HPCAMachine hpca = helper.getBlockEntity(new BlockPos(13, 1, 2), HPCAMachine.class);
        helper.assertTrue(hpca != null, "HPCA controller not found");
        TestUtils.formMultiblock(hpca);

        formResearchStation(helper);
        ObjectHolderMachine holder = getObjectHolder(helper);
        holder.setDataItem(GTItems.TOOL_DATA_STICK.asStack());

        succeedWhenResearchFinished(helper, holder);
    }

    @TestHolder
    @GameTest(template = "gtpm:research_computer_and_hpca", batch = "ResearchComputation", setupTicks = 40,
              timeoutTicks = 200)
    public static void ResearchStationAndHPCAWholeSystemFailsWithoutHpcaComputationTest(GameTestHelper helper) {
        formOpticalPipeNet(helper, RESEARCH_COMPUTER_AND_HPCA_PIPES);
        HPCAMachine hpca = helper.getBlockEntity(new BlockPos(13, 1, 2), HPCAMachine.class);
        helper.assertTrue(hpca != null, "HPCA controller not found");
        TestUtils.formMultiblock(hpca);
        // Turn the HPCA off, so it can no longer provide any computation.
        hpca.setWorkingEnabled(false);

        formResearchStation(helper);
        ObjectHolderMachine holder = getObjectHolder(helper);
        holder.setDataItem(GTItems.TOOL_DATA_STICK.asStack());

        helper.onEachTick(() -> helper.assertFalse(researchFinished(holder),
                "Research recipe completed even though the HPCA was disabled"));
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ResearchComputation")
    public static void researchSkipsUnaffordableMinimumAndSharesSurplus(GameTestHelper helper) {
        var source = new BlockPos(1, 1, 3);
        helper.setBlock(source, GTMachines.CREATIVE_COMPUTATION_PROVIDER.getBlock());
        CreativeComputationProviderMachine creative = helper.getBlockEntity(source, CreativeComputationProviderMachine.class);
        creative.setMaxCWUt(6_000_000_000L);
        creative.setActive(true);
        var inputs = new NetworkedComputationContainer[3];
        long[] minimum = { 7_000_000_000L, 3_000_000_000L, 2_000_000_000L };
        var supply = creative.getTrait(ComputationPortTrait.TYPE);
        var ports = new ObjectArrayList<ComputationPort>();
        ports.add(supply);
        ports.add(supply);
        for (int i = 0; i < minimum.length; i++) {
            var pos = new BlockPos(i + 1, 1, 1);
            helper.setBlock(pos, GTResearchMachines.RESEARCH_STATION.getBlock());
            ResearchStationMachine station = helper.getBlockEntity(pos, ResearchStationMachine.class);
            inputs[i] = station.getImportComputation();
            ports.add(new DirectComputationPortTrait(station, false, null, inputs[i]));
            var recipe = RESEARCH_RECIPE_TYPE.recipeBuilder("computation_budget")
                    .CWUt(minimum[i]).totalCWU(Long.MAX_VALUE).build();
            station.getRecipeLogic().thread(0).start(recipe, false);
        }
        var network = new ComputationSolver(ports);
        network.solve();
        helper.assertTrue(network.getTotalOfferedCWUt() == 6_000_000_000L, "Duplicate ports multiplied supply");
        helper.assertTrue(inputs[0].getReceivedCWUt() == 0 && inputs[1].getReceivedCWUt() == 4_000_000_000L &&
                inputs[2].getReceivedCWUt() == 2_000_000_000L, "Minimum grants must precede research acceleration");
        ResearchStationMachine station = helper.getBlockEntity(new BlockPos(2, 1, 1), ResearchStationMachine.class);
        var job = station.getRecipeLogic().thread(0);
        helper.assertTrue(job.useComputation(minimum[1], false), "Missing research grant");
        job.advance();
        helper.assertTrue(job.getProgress() == 4_000_000_000L && job.getDuration() == Long.MAX_VALUE,
                "Research progress lost precision");
        helper.assertFalse(job.useComputation(minimum[1], false), "Grant spent twice");
        helper.succeed();
    }

    @TestHolder
    @GameTest(template = "gtpm:research_computer", batch = "ResearchComputation", setupTicks = 40, timeoutTicks = 200)
    public static void opticalPortAndPipeShareLongComputationBudget(GameTestHelper helper) {
        formOpticalPipeNet(helper, RESEARCH_COMPUTER_PIPES);
        var level = helper.getLevel();
        var source = new BlockPos(8, 2, 1);
        CreativeComputationProviderMachine creative = helper.getBlockEntity(source, CreativeComputationProviderMachine.class);
        creative.setMaxCWUt(5_000_000_000L);
        creative.setActive(true);
        helper.runAfterDelay(4, () -> {
            var direct = level.getCapability(GTCapability.CAPABILITY_COMPUTATION_PROVIDER, helper.absolutePos(source),
                    Direction.WEST);
            var cable = level.getCapability(GTCapability.CAPABILITY_COMPUTATION_PROVIDER,
                    helper.absolutePos(RESEARCH_COMPUTER_PIPES[0]), Direction.WEST);
            helper.assertTrue(direct != null && cable != null, "Missing computation capability");
            helper.assertTrue(cable.requestCWUt(Long.MAX_VALUE, true) == 5_000_000_000L, "Truncated offer");
            helper.assertTrue(direct.requestCWUt(3_000_000_000L, false) == 3_000_000_000L, "Preview spent computation");
            helper.assertTrue(cable.requestCWUt(Long.MAX_VALUE, false) == 2_000_000_000L, "Duplicated supply");
            helper.assertTrue(direct.requestCWUt(1, true) == 0, "Budget exceeded");
            helper.succeed();
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:research_computer", batch = "ResearchComputation", setupTicks = 40, timeoutTicks = 200)
    public static void ResearchStationConsumesCreativeComputationTest(GameTestHelper helper) {
        formOpticalPipeNet(helper, RESEARCH_COMPUTER_PIPES);
        formResearchStation(helper);
        ObjectHolderMachine holder = getObjectHolder(helper);
        holder.setDataItem(GTItems.TOOL_DATA_STICK.asStack());

        succeedWhenResearchFinished(helper, holder);
    }

    @TestHolder
    @GameTest(template = "gtpm:research_computer", batch = "ResearchComputation", setupTicks = 40, timeoutTicks = 200)
    public static void ResearchStationFailsWithoutCreativeComputationTest(GameTestHelper helper) {
        formOpticalPipeNet(helper, RESEARCH_COMPUTER_PIPES);
        CreativeComputationProviderMachine creative = helper.getBlockEntity(new BlockPos(8, 2, 1), CreativeComputationProviderMachine.class);
        helper.assertTrue(creative != null, "Creative Computation Provider not found");
        creative.setActive(false);

        formResearchStation(helper);
        ObjectHolderMachine holder = getObjectHolder(helper);
        holder.setDataItem(GTItems.TOOL_DATA_STICK.asStack());

        helper.onEachTick(() -> helper.assertFalse(researchFinished(holder),
                "Research recipe completed even though no computation was being provided"));
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:hpca", batch = "ResearchComputation", setupTicks = 40, timeoutTicks = 200)
    public static void HPCAProvidesComputationTest(GameTestHelper helper) {
        HPCAMachine hpca = helper.getBlockEntity(new BlockPos(5, 0, 1), HPCAMachine.class);
        helper.assertTrue(hpca != null, "HPCA controller not found");
        TestUtils.formMultiblock(hpca);

        // The HPCA only offers computation once it has powered on (energy stored), which takes a few ticks.
        helper.succeedWhen(() -> {
            helper.assertTrue(hpca.getOfferedCWUt() == 20,
                    "HPCA should offer 20 CWU/t, got " + hpca.getOfferedCWUt());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:hpca", batch = "ResearchComputation", setupTicks = 40, timeoutTicks = 200)
    public static void HPCAProvidesNoComputationWhenDisabledTest(GameTestHelper helper) {
        HPCAMachine hpca = helper.getBlockEntity(new BlockPos(5, 0, 1), HPCAMachine.class);
        helper.assertTrue(hpca != null, "HPCA controller not found");
        TestUtils.formMultiblock(hpca);
        hpca.setWorkingEnabled(false);

        helper.onEachTick(() -> {
            helper.assertTrue(hpca.getOfferedCWUt() == 0,
                    "Disabled HPCA should offer 0 CWU/t, got " + hpca.getOfferedCWUt());
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:hpca", batch = "ResearchComputation", setupTicks = 40, timeoutTicks = 3000)
    public static void HPCAOverheatsWithInsufficientCoolingTest(GameTestHelper helper) {
        // Replace a heat sink in the 3x3 component grid with a basic computation component before forming.
        // This makes 1x16 + 2x4 = 24 CWU, with 1x4 + 2x2 = 8 cooling required, but only 6 coolers.
        var component = GTResearchMachines.HPCA_COMPUTATION_COMPONENT;
        helper.setBlock(new BlockPos(2, 1, 1), component.getBlock().defaultBlockState()
                .setValue(component.getRotationState().property, Direction.SOUTH));

        HPCAMachine hpca = helper.getBlockEntity(new BlockPos(5, 0, 1), HPCAMachine.class);
        helper.assertTrue(hpca != null, "HPCA controller not found");
        TestUtils.formMultiblock(hpca);

        // Only succeed once we have actually seen the full 24 CWU/t (confirming the swap took effect and the HPCA
        // powered on), and then watched overheating damage drop it below 24 - so the test can't pass vacuously.
        AtomicBoolean sawFullComputation = new AtomicBoolean(false);
        helper.onEachTick(() -> {
            // keep the HPCA under full computational load so it heats up
            hpca.applyProducedCWUt(Long.MAX_VALUE);
            long offeredCWUt = hpca.getOfferedCWUt();
            if (offeredCWUt == 24) {
                sawFullComputation.set(true);
            }
            if (sawFullComputation.get() && offeredCWUt < 24) {
                helper.succeed();
            }
        });
    }
}
