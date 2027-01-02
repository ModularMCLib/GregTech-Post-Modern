package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.cover.filter.SimpleItemFilter;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.common.cover.data.FilterMode;
import com.modularmc.gtpm.common.data.GTDataComponents;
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

import java.util.List;

@ForEachTest(groups = "coverTests")
public class ItemFilterCoverTest {

    private static ItemStack makeDiamondFilter() {
        ItemStack stack = GTItems.ITEM_FILTER.asStack();
        SimpleItemFilter filter = new SimpleItemFilter(false, false, List.of(Items.DIAMOND.getDefaultInstance()));
        stack.set(GTDataComponents.SIMPLE_ITEM_FILTER, filter);
        return stack;
    }

    public static void setupCrates(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 0), GTMachines.BUFFER[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(0, 2, 0), GTMachines.BUFFER[GTValues.LV].getBlock());
    }

    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void installedFilterKeepsEditsAfterRemoval(GameTestHelper helper) {
        var pos = new BlockPos(0, 1, 0);
        helper.setBlock(pos, GTMachines.BUFFER[GTValues.LV].getBlock());
        var buffer = helper.getBlockEntity(pos, BufferMachine.class);
        var cover = (ConveyorCover) TestUtils.placeCover(helper, buffer, GTItems.CONVEYOR_MODULE_LV.asStack(),
                Direction.UP);
        var handler = cover.getFilterHandler();
        handler.setFilterItem(makeDiamondFilter());
        var filter = (SimpleItemFilter) handler.getFilter();
        filter.setBlackList(true);
        filter.setIgnoreNbt(true);
        var slot = (GTItemSlotElement) handler.createFilterSlotUI(0, 0);
        var removed = slot.getSlot().remove(1);
        helper.assertFalse(handler.isFilterPresent(), "Removing the filter should clear the slot");
        handler.setFilterItem(removed);
        var restored = (SimpleItemFilter) handler.getFilter();
        helper.assertTrue(restored.isBlackList() && restored.isIgnoreNbt(), "Removed filter lost its edited settings");
        helper.succeed();
    }

    // Test for seeing if conveyors pass filtered items correctly
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void conveyorTransfersFilteredItemsTest(GameTestHelper helper) {
        setupCrates(helper);
        BufferMachine crate1 = helper.getBlockEntity(new BlockPos(0, 1, 0), BufferMachine.class);
        BufferMachine crate2 = helper.getBlockEntity(new BlockPos(0, 2, 0), BufferMachine.class);
        crate1.getInventory().storage.set(0, new ItemStack(Items.FLINT, 8));
        crate1.getInventory().storage.set(1, new ItemStack(Items.DIAMOND, 16));
        // LV Cover
        ConveyorCover cover = (ConveyorCover) TestUtils.placeCover(helper, crate2, GTItems.CONVEYOR_MODULE_LV.asStack(),
                Direction.DOWN);
        // Set the cover to import from crate1 to crate2
        cover.setIo(IO.IN);
        // Filter to whitelist diamonds
        ItemFilterCover filterCover = (ItemFilterCover) TestUtils.placeCover(helper, crate1,
                makeDiamondFilter(), Direction.UP);
        filterCover.setFilterMode(FilterMode.FILTER_EXTRACT);

        helper.succeedWhen(() -> {
            TestUtils.assertEqual(helper, ItemUtil.getStack(crate2.getInventory(), 0), new ItemStack(Items.DIAMOND, 8));
            TestUtils.assertEqual(helper, ItemUtil.getStack(crate2.getInventory(), 1), ItemStack.EMPTY);
            helper.succeed();
        });
    }

    // Test for seeing if conveyors pass filtered items correctly
    // TODO this should use an actual structure instead of building it here
    @TestHolder
    @GameTest(template = "gtpm:empty_5x5", batch = "coverTests")
    public static void conveyorDoesntTransferFilteredItemsTest(GameTestHelper helper) {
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
        // Filter to whitelist diamonds
        ItemFilterCover filterCover = (ItemFilterCover) TestUtils.placeCover(helper, crate1, makeDiamondFilter(),
                Direction.UP);
        filterCover.setFilterMode(FilterMode.FILTER_INSERT); // filter is for insert only, so should block transfer

        helper.runAtTickTime(40, () -> {
            TestUtils.assertEqual(helper, ItemUtil.getStack(crate2.getInventory(), 0), ItemStack.EMPTY);
            TestUtils.assertEqual(helper, ItemUtil.getStack(crate2.getInventory(), 1), ItemStack.EMPTY);
            helper.succeed();
        });
    }
}
