package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.misc.EnergyContainerList;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.ItemBusPartMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

import java.util.List;
import java.util.Optional;

import static com.modularmc.gtpm.api.GTValues.*;

@EventBusSubscriber(modid = GTPM.MOD_ID)
public class MultipleEnergyHatchTest {

    // This class tests the overclock logic:
    // 1x 2a ev + 1x 2a mv: run ev with 0x oc, don't run iv
    // 1x 2a ev + 1x 2a hv: run ev with 0x oc, don't run iv
    // 2x 2a ev: run ev with 1x oc, run iv with 0x oc
    // 1x 4a ev: run ev with 1x oc, don't run iv
    // 1x 16a ev: run ev with 2x oc, don't run iv
    // 1x 16a ev: run ev with 2x oc, don't run iv
    // 1x 16a ev + 1x 4a ev: run ev with 2x oc, run iv with 1x oc
    // 1x 2a iv + 1x 16a ev: run iv recipe with 0x oc, don't run LuV

    private static GTRecipeType LCR_RECIPE_TYPE;

    @SubscribeEvent
    public static void prepare(ServerStartedEvent event) {
        LCR_RECIPE_TYPE = TestUtils.getRecipeType("multiple_energy_hatch_lcr_tests");

        LCR_RECIPE_TYPE.getAdditionHandler().beginStaging();
        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_multiple_energy_hatch_ev"))
                .inputItems(new ItemStack(Items.CYAN_BED))
                .outputItems(new ItemStack(Items.CYAN_BED))
                .EUt(GTValues.V[EV])
                .duration(16)
                .build());

        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_multiple_energy_hatch_iv"))
                .inputItems(new ItemStack(Items.BROWN_BED))
                .outputItems(new ItemStack(Items.BROWN_BED))
                .EUt(GTValues.V[GTValues.IV])
                .duration(16)
                .build());

        LCR_RECIPE_TYPE.getAdditionHandler().addRuntimeStaging(LCR_RECIPE_TYPE
                .recipeBuilder(GTPM.id("test_multiple_energy_hatch_iv"))
                .inputItems(new ItemStack(Items.GREEN_BED))
                .outputItems(new ItemStack(Items.GREEN_BED))
                .EUt(GTValues.V[GTValues.LuV])
                .duration(16)
                .build());
        LCR_RECIPE_TYPE.getAdditionHandler().completeStaging();
    }

    private record BusHolder(ItemBusPartMachine inputBus, ItemBusPartMachine outputBus,
                             WorkableElectricMultiblockMachine controller,
                             EnergyHatchPartMachine energyHatch1, Optional<EnergyHatchPartMachine> energyHatch2) {}

    /**
     * Retrieves the busses for this specific template and force a multiblock structure check
     *
     * @param helper the GameTestHelper
     * @return the busses, in the BusHolder record.
     */
    private static BusHolder getBussesAndForm(GameTestHelper helper) {
        WorkableElectricMultiblockMachine controller = helper.getBlockEntity(new BlockPos(1, 1, 0), WorkableElectricMultiblockMachine.class);
        assert controller != null;
        TestUtils.formMultiblock(controller);
        controller.setRecipeType(LCR_RECIPE_TYPE);
        ItemBusPartMachine inputBus = helper.getBlockEntity(new BlockPos(2, 0, 0), ItemBusPartMachine.class);
        ItemBusPartMachine outputBus = helper.getBlockEntity(BlockPos.ZERO, ItemBusPartMachine.class);
        EnergyHatchPartMachine energyHatch = helper.getBlockEntity(new BlockPos(1, 2, 0), EnergyHatchPartMachine.class);
        // Some instances don't have a second energy hatch
        var hatch2BE = helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(1, 2, 1)));
        if (hatch2BE instanceof EnergyHatchPartMachine hatch2MMBE) {
            return new BusHolder(inputBus, outputBus, controller, energyHatch,
                    Optional.of(hatch2MMBE));
        }

        return new BusHolder(inputBus, outputBus, controller, energyHatch, Optional.empty());
    }

    private record Hatch(int tier, int amps, long EU) {

        public Hatch(int tier, int amps) {
            this(tier, amps, V[tier]);
        }
    }

    private static void checkContainerList(GameTestHelper helper, BusHolder busHolder, List<Hatch> hatches) {
        long totalEUt = 0;
        for (var hatch : hatches) {
            totalEUt += hatch.EU * hatch.amps;
        }
        EnergyContainerList containerList = busHolder.controller.getEnergyContainer();

        helper.assertTrue(totalEUt == containerList.getTotalEUt(),
                "Hatches on multiblock didn't match expected input EU/t");
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_ev_mv", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void EvPlusMvHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(MV, 2), new Hatch(EV, 2)));

        EnergyContainerList containerList = busHolder.controller.getEnergyContainer();
        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 16 for the recipe to run
        helper.succeedOnTickWhen(17, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_ev_mv", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void EvPlusMvHatchCannotDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(MV, 2), new Hatch(EV, 2)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item crafted when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_ev_hv", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void EvPlusHvHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(HV, 2), new Hatch(EV, 2)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 16 for the recipe to run
        helper.succeedOnTickWhen(17, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_ev_hv", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void EvPlusHvHatchCannotIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(HV, 2), new Hatch(EV, 2)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        // One tick to start, 16 for the recipe to run
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item crafted when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_2x_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void DoubleEVHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 2), new Hatch(EV, 2)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 4 for the recipe to run
        helper.succeedOnTickWhen(5, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_2x_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void DoubleEVHatchCanDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 2), new Hatch(EV, 2)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        // One tick to start, 16 for the recipe to run
        helper.succeedOnTickWhen(17, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item didn't craft at the right tick with an 1-above-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_4a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void FourAEVHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 4)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 4 for the recipe to run
        helper.succeedOnTickWhen(5, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_4a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void FourAEVHatchCanNotDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 4)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item crafted when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_16a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAEVHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 16)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 1 for the recipe to run
        helper.succeedOnTickWhen(2, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_16a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAEVHatchCanNotDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 16)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item crafted when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_16a_ev_hv", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAEVPlus2AHVHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(HV, 2), new Hatch(EV, 16)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 1 for the recipe to run
        helper.succeedOnTickWhen(2, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_16a_ev_hv", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAEVPlus2AHVHatchCanNotDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(HV, 2), new Hatch(EV, 16)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item crafted when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_16a_4a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAPlus4AEVHatchCanDoEVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 16), new Hatch(EV, 4)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.CYAN_BED));
        // One tick to start, 1 for the recipe to run
        helper.succeedOnTickWhen(2, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.CYAN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_16a_4a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAPlus4AEVHatchCanDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(EV, 16), new Hatch(EV, 4)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        // One tick to start, 4 for the recipe to run
        helper.succeedOnTickWhen(5, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_iv_16a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAEVPlus2AIVHatchCanDoIVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(IV, 2), new Hatch(EV, 16)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.BROWN_BED));
        // One tick to start, 4 for the recipe to run
        helper.succeedOnTickWhen(5, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.BROWN_BED)),
                    "Item didn't craft at the right tick with an on-tier recipe" +
                            ItemUtil.getStack(busHolder.outputBus.getInventory(), 0).getHoverName().getString());
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:energy/lcr_iv_16a_ev", batch = "MultipleEnergyHatch", setupTicks = 10)
    public static void SixteenAEVPlus2AIVHatchCannotDoLuVRecipeTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        checkContainerList(helper, busHolder, List.of(new Hatch(IV, 2), new Hatch(EV, 16)));

        busHolder.inputBus.getInventory().storage.set(0, new ItemStack(Items.GREEN_BED));
        helper.onEachTick(() -> {
            helper.assertFalse(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(busHolder.outputBus.getInventory(), 0),
                            new ItemStack(Items.GREEN_BED)),
                    "Item crafted when it shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }
}
