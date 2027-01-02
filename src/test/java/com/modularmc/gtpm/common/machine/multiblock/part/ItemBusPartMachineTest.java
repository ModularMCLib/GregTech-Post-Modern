package com.modularmc.gtpm.common.machine.multiblock.part;

import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.machine.storage.CrateMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

public class ItemBusPartMachineTest {

    // Test for input busses auto importing
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ItemBusPartMachine")
    public static void ItemBusPartMachineAutoImportTest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.ITEM_IMPORT_BUS[1].getBlock());
        CrateMachine crate = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        ItemBusPartMachine itemBus = helper.getBlockEntity(new BlockPos(0, 2, 0), ItemBusPartMachine.class);
        itemBus.setFrontFacing(Direction.DOWN);
        crate.inventory.storage.set(0, new ItemStack(Blocks.STONE, 16));
        helper.succeedWhen(() -> {
            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(itemBus.getInventory(), 0),
                    new ItemStack(Blocks.STONE, 16)), "Input bus didn't automatically import");
        });
    }

    // Test for input busses not auto importing when off
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ItemBusPartMachine")
    public static void ItemBusPartMachineAutoImportFalseWhenOffTest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.ITEM_IMPORT_BUS[1].getBlock());
        CrateMachine crate = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        ItemBusPartMachine itemBus = helper.getBlockEntity(new BlockPos(0, 2, 0), ItemBusPartMachine.class);
        itemBus.setFrontFacing(Direction.DOWN);
        itemBus.setWorkingEnabled(false);
        crate.inventory.storage.set(0, new ItemStack(Blocks.STONE, 16));
        helper.onEachTick(() -> {
            helper.assertFalse(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(itemBus.getInventory(), 0),
                    new ItemStack(Blocks.STONE, 16)), "Input bus automatically imported when off");
        });
        TestUtils.succeedAfterTest(helper);
    }

    // Test for output busses auto exporting
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ItemBusPartMachine")
    public static void ItemBusPartMachineAutoExportTest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.ITEM_EXPORT_BUS[1].getBlock());
        CrateMachine crate = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        ItemBusPartMachine itemBus = helper.getBlockEntity(new BlockPos(0, 2, 0), ItemBusPartMachine.class);
        itemBus.setFrontFacing(Direction.DOWN);
        itemBus.getInventory().storage.set(0, new ItemStack(Blocks.STONE, 16));
        helper.succeedWhen(() -> {
            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(crate.inventory, 0),
                    new ItemStack(Blocks.STONE, 16)), "Input bus didn't automatically export");
        });
    }

    // Test for export busses not auto export when off
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ItemBusPartMachine")
    public static void ItemBusPartMachineAutoExportFalseWhenOffTest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.ITEM_EXPORT_BUS[1].getBlock());
        CrateMachine crate = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        ItemBusPartMachine itemBus = helper.getBlockEntity(new BlockPos(0, 2, 0), ItemBusPartMachine.class);
        itemBus.setFrontFacing(Direction.DOWN);
        itemBus.setWorkingEnabled(false);
        itemBus.getInventory().storage.set(0, new ItemStack(Blocks.STONE, 16));
        helper.onEachTick(() -> {
            helper.assertFalse(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(crate.inventory, 0),
                    new ItemStack(Blocks.STONE, 16)), "Export bus automatically exported when off");
        });
        TestUtils.succeedAfterTest(helper);
    }

    // Test for passthrough busses auto passthrough'ing
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ItemBusPartMachine")
    public static void ItemBusPartMachineAutoPassthroughTest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.ITEM_PASSTHROUGH_HATCH[1].getBlock());
        helper.setBlock(new BlockPos(0, 3, 0), GTMachines.BRONZE_CRATE.getBlock());
        CrateMachine crate = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        ItemBusPartMachine itemBus = helper.getBlockEntity(new BlockPos(0, 2, 0), ItemBusPartMachine.class);
        CrateMachine crate2 = helper.getBlockEntity(new BlockPos(0, 3, 0), CrateMachine.class);
        itemBus.setFrontFacing(Direction.DOWN);
        crate.inventory.storage.set(0, new ItemStack(Blocks.STONE, 16));
        helper.succeedWhen(() -> {
            helper.assertTrue(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(crate2.inventory, 0),
                    new ItemStack(Blocks.STONE, 16)), "Passthrough bus didn't automatically export");
        });
    }

    // Test for passthrough busses not auto passthrough when off
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "ItemBusPartMachine")
    public static void ItemBusPartMachineAutoPassthroughFalseWhenOffTest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BRONZE_CRATE.getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.ITEM_PASSTHROUGH_HATCH[1].getBlock());
        helper.setBlock(new BlockPos(0, 3, 0), GTMachines.BRONZE_CRATE.getBlock());
        CrateMachine crate = helper.getBlockEntity(new BlockPos(0, 1, 0), CrateMachine.class);
        ItemBusPartMachine itemBus = helper.getBlockEntity(new BlockPos(0, 2, 0), ItemBusPartMachine.class);
        CrateMachine crate2 = helper.getBlockEntity(new BlockPos(0, 3, 0), CrateMachine.class);
        itemBus.setFrontFacing(Direction.DOWN);
        itemBus.setWorkingEnabled(false);
        crate.inventory.storage.set(0, new ItemStack(Blocks.STONE, 16));
        helper.onEachTick(() -> {
            helper.assertFalse(TestUtils.isItemStackEqual(
                    ItemUtil.getStack(crate2.inventory, 0),
                    new ItemStack(Blocks.STONE, 16)),
                    "Passthrough bus automatically exported when they shouldn't have");
        });
        TestUtils.succeedAfterTest(helper);
    }
}
