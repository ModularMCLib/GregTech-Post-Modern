package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.common.cover.data.TransferMode;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.machine.storage.CrateMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

@ForEachTest(groups = "coverTests")
public class RobotArmTest {

    public static void setupCrates(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.BRONZE_CRATE.getBlock());
    }

    // Test for seeing if robot arm transfers more than keepExact's limit
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void robotArmKeepExactTest(GameTestHelper helper) {
        setupCrates(helper);
        CrateMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        CrateMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), CrateMachine.class);
        crate1.inventory.storage.set(0, new ItemStack(Items.FLINT, 16));
        // LV Cover
        RobotArmCover cover = (RobotArmCover) TestUtils.placeCover(helper, crate2, GTItems.ROBOT_ARM_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate1 to crate2 exactly 7 items
        cover.setIo(IO.IN);
        cover.setTransferMode(TransferMode.KEEP_EXACT);
        cover.setGlobalTransferLimit(7);

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(crate2.inventory, 0), new ItemStack(Items.FLINT, 7)),
                    "Conveyor didn't transfer right amount of items");
            helper.succeed();
        });
    }

    // Test for seeing if robot arm transfers correct amount when using transfer exact
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void robotArmTransferExactTest(GameTestHelper helper) {
        setupCrates(helper);
        CrateMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        CrateMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), CrateMachine.class);
        crate1.inventory.storage.set(0, new ItemStack(Items.FLINT, 16));
        // LV Cover
        RobotArmCover cover = (RobotArmCover) TestUtils.placeCover(helper, crate2, GTItems.ROBOT_ARM_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate1 to crate2 exactly 7 items 2 times
        cover.setIo(IO.IN);
        cover.setTransferMode(TransferMode.TRANSFER_EXACT);
        cover.setGlobalTransferLimit(7);

        helper.runAtTickTime(40, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(crate2.inventory, 0), new ItemStack(Items.FLINT, 14)),
                    "Conveyor didn't transfer right amount of items");
            helper.succeed();
        });
    }

    // Test for seeing if robot arm transfers all items when using transfer any
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void robotArmTransferAnyTest(GameTestHelper helper) {
        setupCrates(helper);
        CrateMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        CrateMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), CrateMachine.class);
        crate1.inventory.storage.set(0, new ItemStack(Items.FLINT, 16));
        // LV Cover
        RobotArmCover cover = (RobotArmCover) TestUtils.placeCover(helper, crate2, GTItems.ROBOT_ARM_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate1 to crate2 all items
        cover.setIo(IO.IN);
        cover.setTransferMode(TransferMode.TRANSFER_ANY);
        cover.setGlobalTransferLimit(13); // arbitrary amount, if the cover works correctly it shouldn't matter

        helper.runAtTickTime(40, () -> {
            helper.assertTrue(
                    TestUtils.isItemStackEqual(ItemUtil.getStack(crate2.inventory, 0), new ItemStack(Items.FLINT, 16)),
                    "Conveyor didn't transfer right amount of items");
            helper.succeed();
        });
    }
}
