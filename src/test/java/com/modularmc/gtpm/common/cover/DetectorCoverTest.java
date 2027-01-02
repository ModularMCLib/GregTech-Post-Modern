package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

public class DetectorCoverTest {

    @TestHolder
    @GameTest(template = "gtpm:electrolyzer", batch = "coverTests")
    public static void testActivityDetectorCover(GameTestHelper helper) {
        helper.pullLever(new BlockPos(2, 1, 2));
        MetaMachine machine = (helper.getBlockEntity(new BlockPos(1, 1, 1), MetaMachine.class));
        TestUtils.placeCover(helper, machine, GTItems.COVER_ACTIVITY_DETECTOR.asStack(), Direction.WEST);
        helper.runAtTickTime(40, () -> {
            TestUtils.assertLampOn(helper, new BlockPos(0, 1, 1));
            helper.succeed();
        });
    }

    @TestHolder
    @GameTest(template = "gtpm:electrolyzer", batch = "coverTests", timeoutTicks = 60)
    public static void testFluidDetectorCover(GameTestHelper helper) {
        var lamp = new BlockPos(0, 1, 1);
        TestUtils.assertLampOff(helper, lamp);
        helper.pullLever(new BlockPos(2, 1, 2));
        MetaMachine machine = helper.getBlockEntity(new BlockPos(1, 1, 1), MetaMachine.class);
        TestUtils.placeCover(helper, machine, GTItems.COVER_FLUID_DETECTOR.asStack(), Direction.WEST);
        // Allow one full detector cycle after the electrolyzer has accumulated fluid.
        helper.runAtTickTime(40, () -> helper.succeedWhen(() -> TestUtils.assertLampOn(helper, lamp)));
    }

    @TestHolder
    @GameTest(template = "gtpm:electrolyzer", batch = "coverTests")
    public static void testItemDetectorCover(GameTestHelper helper) {
        helper.pullLever(new BlockPos(2, 1, 2));
        MetaMachine machine = (helper.getBlockEntity(new BlockPos(1, 1, 1), MetaMachine.class));
        TestUtils.placeCover(helper, machine, GTItems.COVER_ITEM_DETECTOR.asStack(), Direction.WEST);
        helper.runAtTickTime(40, () -> {
            TestUtils.assertLampOff(helper, new BlockPos(0, 1, 1));
            helper.succeed();
        });
    }
}
