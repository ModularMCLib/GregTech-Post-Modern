package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.machine.storage.BufferMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

@SuppressWarnings("DataFlowIssue")
@ForEachTest(groups = "coverTests")
public class PumpCoverTest {

    public static void setupCrates(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BUFFER[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.BUFFER[GTValues.LV].getBlock());
    }

    // Test for seeing if pumps pass fluids
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void pumpTransfersFluidsTest(GameTestHelper helper) {
        setupCrates(helper);
        BufferMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), BufferMachine.class);
        BufferMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), BufferMachine.class);
        crate1.getTank().getStorages()[0].set(new FluidStack(Fluids.WATER, 1000));
        // LV Cover
        PumpCover cover = (PumpCover) TestUtils.placeCover(helper, crate2, GTItems.ELECTRIC_PUMP_LV.asStack(),
                Direction.DOWN);
        cover.setIo(IO.IN);

        helper.succeedWhen(() -> helper.assertTrue(
                TestUtils.isFluidStackEqual(
                        FluidUtil.getStack(crate2.getFluidHandlerCap(Direction.NORTH, false), 0),
                        new FluidStack(Fluids.WATER, 1000)),
                "Pump transferred didn't transfer fluid"));
        TestUtils.succeedAfterTest(helper);
    }

    // Test for seeing if conveyors don't pass items if set to the wrong direction
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void pumpTransfersFluidsWrongDirectionTest(GameTestHelper helper) {
        setupCrates(helper);
        BufferMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), BufferMachine.class);
        BufferMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), BufferMachine.class);
        crate1.getTank().getStorages()[0].set(new FluidStack(Fluids.WATER, 1000));
        // LV Cover
        PumpCover cover = (PumpCover) TestUtils.placeCover(helper, crate2, GTItems.ELECTRIC_PUMP_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate2 to crate1
        // This shouldn't do anything, as the items fluids in crate1
        cover.setIo(IO.OUT);

        helper.onEachTick(() -> helper.assertFalse(
                TestUtils.isFluidStackEqual(
                        FluidUtil.getStack(crate2.getFluidHandlerCap(Direction.NORTH, false), 0),
                        new FluidStack(Fluids.WATER, 1000)),
                "Pump transferred when it shouldn't have"));
        TestUtils.succeedAfterTest(helper);
    }

    // Test for seeing if pumps transfer items
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void pumpDoesntTransferItemsTest(GameTestHelper helper) {
        setupCrates(helper);
        BufferMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), BufferMachine.class);
        BufferMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), BufferMachine.class);
        crate1.getInventory().storage.set(0, new ItemStack(Items.FLINT, 16));
        // LV Cover
        PumpCover cover = (PumpCover) TestUtils.placeCover(helper, crate2, GTItems.ELECTRIC_PUMP_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate1 to crate2
        cover.setIo(IO.IN);

        helper.onEachTick(() -> helper.assertFalse(
                TestUtils.isItemStackEqual(ItemUtil.getStack(crate2.getInventory(), 0), new ItemStack(Items.FLINT, 16)),
                "Pump transferred when it shouldn't have"));
        TestUtils.succeedAfterTest(helper);
    }
}
