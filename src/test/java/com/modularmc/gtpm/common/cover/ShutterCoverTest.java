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
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

@ForEachTest(groups = "coverTests")
public class ShutterCoverTest {

    public static void setupCrates(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BUFFER[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.BUFFER[GTValues.LV].getBlock());
    }

    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void shutterCoverBlocksTransferTest(GameTestHelper helper) {
        setupCrates(helper);
        BufferMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), BufferMachine.class);
        BufferMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), BufferMachine.class);
        crate1.getInventory().storage.set(0, new ItemStack(Items.FLINT, 16));
        crate1.getInventory().storage.set(1, new ItemStack(Items.DIAMOND, 16));
        // LV Cover
        ConveyorCover cover = (ConveyorCover) TestUtils.placeCover(helper, crate2, GTItems.CONVEYOR_MODULE_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate1 to crate2
        cover.setIo(IO.IN);
        TestUtils.placeCover(helper, crate1, GTItems.COVER_SHUTTER.asStack(), Direction.UP);

        helper.runAtTickTime(40, () -> {
            TestUtils.assertEqual(helper, ItemUtil.getStack(crate2.getInventory(), 0), ItemStack.EMPTY);
            TestUtils.assertEqual(helper, ItemUtil.getStack(crate2.getInventory(), 1), ItemStack.EMPTY);
            helper.succeed();
        });
    }
}
