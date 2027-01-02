package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.api.item.datacomponents.SimpleEnergyContent;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.item.datacomponents.TextLineList;
import com.modularmc.gtpm.common.item.modules.TextModuleBehaviour;
import com.modularmc.gtpm.common.machine.electric.BatteryBufferMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;
import com.modularmc.gtpm.common.machine.multiblock.part.DataAccessHatchMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

import java.util.List;
import java.util.function.Supplier;

@ForEachTest(groups = "coverTests")
public class WirelessTransmitterCoverTest {

    private static final long HV_BATTERY_CAPACITY = 1_800_000L;
    private static final String ENERGY_FORMAT = "Energy: {formatInt {energy}}/{formatInt {energyCapacity}} EU";

    private static ItemStack hvLithiumBattery(long charge) {
        ItemStack stack = GTItems.BATTERY_HV_LITHIUM.asStack();
        stack.set(GTDataComponents.ENERGY_CONTENT, new SimpleEnergyContent(HV_BATTERY_CAPACITY, charge));
        return stack;
    }

    private static ItemStack energyTextModule() {
        ItemStack module = GTItems.TEXT_MODULE.asStack();
        module.set(GTDataComponents.FORMAT_STRING_LIST,
                new TextLineList(List.of(Component.literal(ENERGY_FORMAT)), 1.0f));
        return module;
    }

    @TestHolder
    @GameTest(template = "gtpm:central_monitor", batch = "coverTests")
    public static void wirelessTransmitterCoverTest(GameTestHelper helper) {
        CentralMonitorMachine machine = helper.getBlockEntity(new BlockPos(1, 2, 2), CentralMonitorMachine.class);
        DataAccessHatchMachine dataHatch = helper.getBlockEntity(new BlockPos(1, 1, 2), DataAccessHatchMachine.class);
        BatteryBufferMachine batteryBuffer = helper.getBlockEntity(new BlockPos(2, 1, 3), BatteryBufferMachine.class);
        helper.assertTrue(machine != null, "Central monitor controller missing");
        TestUtils.formMultiblock(machine);
        batteryBuffer.getBatteryInventory().set(0, hvLithiumBattery(HV_BATTERY_CAPACITY));
        batteryBuffer.getBatteryInventory().set(1, hvLithiumBattery(HV_BATTERY_CAPACITY));
        batteryBuffer.getBatteryInventory().set(2, hvLithiumBattery(HV_BATTERY_CAPACITY));
        batteryBuffer.getBatteryInventory().set(3, hvLithiumBattery(0));
        WirelessTransmitterCover cover = (WirelessTransmitterCover) TestUtils.placeCover(helper, batteryBuffer,
                GTItems.COVER_WIRELESS_TRANSMITTER.asStack(), Direction.UP);
        MonitorGroup group = new MonitorGroup("test");
        group.add(helper.absolutePos(new BlockPos(2, 1, 2)));
        group.getItemStackHandler().set(0, energyTextModule());
        machine.getMonitorGroups().add(group);
        group.setTarget(dataHatch.getBlockPos());
        group.setDataSlot(0);
        Supplier<ItemStack> module = () -> ItemUtil.getStack(group.getItemStackHandler(), 0);
        ItemStack stack = GTItems.TOOL_DATA_STICK.asStack();
        // noinspection DataFlowIssue
        cover.onDataStickUse(helper.makeMockPlayer(GameType.CREATIVE), stack);
        dataHatch.importItems.storage.set(0, stack);
        TestUtils.assertEqual(helper, module.get(), GTItems.TEXT_MODULE.asStack());
        helper.runAtTickTime(80, () -> {
            TestUtils.assertEqual(helper, group.getTarget(helper.getLevel()),
                    helper.absolutePos(new BlockPos(2, 1, 3)));
            TestUtils.assertEqual(helper, new TextModuleBehaviour().getText(module.get()), "Energy: 5.40M/7.20M EU\n");
            helper.succeed();
        });
    }
}
