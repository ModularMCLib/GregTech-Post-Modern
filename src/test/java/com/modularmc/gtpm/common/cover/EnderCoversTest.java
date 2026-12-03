package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.misc.virtualregistry.EntryTypes;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEnderRegistry;
import com.modularmc.gtpm.common.cover.ender.AbstractEnderLinkCover.Permissions;
import com.modularmc.gtpm.common.cover.ender.EnderFluidLinkCover;
import com.modularmc.gtpm.common.cover.ender.EnderItemLinkCover;
import com.modularmc.gtpm.common.cover.ender.EnderRedstoneLinkCover;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.machine.storage.QuantumChestMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine;
import com.modularmc.gtpm.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.HexFormat;
import java.util.UUID;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTPM.MOD_ID)
@ForEachTest(groups = "coverTests")
public class EnderCoversTest {

    @TestHolder()
    // TODO this should use an actual structure instead of building it here
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void fluidLinkCoverTest(GameTestHelper helper) {
        QuantumTankMachine tank1 = (QuantumTankMachine) TestUtils.setMachine(helper, new BlockPos(1, 1, 1),
                GTMachines.SUPER_TANK[1]);
        QuantumTankMachine tank2 = (QuantumTankMachine) TestUtils.setMachine(helper, new BlockPos(1, 1, 3),
                GTMachines.SUPER_TANK[1]);
        EnderFluidLinkCover cover1 = (EnderFluidLinkCover) TestUtils.placeCover(helper, tank1,
                GTItems.COVER_ENDER_FLUID_LINK.asStack(), Direction.UP);
        EnderFluidLinkCover cover2 = (EnderFluidLinkCover) TestUtils.placeCover(helper, tank2,
                GTItems.COVER_ENDER_FLUID_LINK.asStack(), Direction.UP);
        cover1.setIo(IO.IN);
        cover2.setIo(IO.OUT);
        tank1.getFluidHandlerCap(Direction.UP, false).fill(new FluidStack(Fluids.WATER, 1000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(TestUtils.isFluidStackEqual(
                    tank2.getFluidHandlerCap(null, false).getFluidInTank(0),
                    new FluidStack(Fluids.WATER, 1000)),
                    "ender fluid link cover didn't transfer fluid");
            helper.succeed();
        });
    }

    @TestHolder()
    // TODO this should use an actual structure instead of building it here
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void itemLinkCoverTest(GameTestHelper helper) {
        QuantumChestMachine chest1 = (QuantumChestMachine) TestUtils.setMachine(helper, new BlockPos(1, 1, 1),
                GTMachines.SUPER_CHEST[1]);
        QuantumChestMachine chest2 = (QuantumChestMachine) TestUtils.setMachine(helper, new BlockPos(1, 1, 3),
                GTMachines.SUPER_CHEST[1]);
        EnderItemLinkCover cover1 = (EnderItemLinkCover) TestUtils.placeCover(helper, chest1,
                GTItems.COVER_ENDER_ITEM_LINK.asStack(), Direction.UP);
        EnderItemLinkCover cover2 = (EnderItemLinkCover) TestUtils.placeCover(helper, chest2,
                GTItems.COVER_ENDER_ITEM_LINK.asStack(), Direction.UP);
        cover1.setIo(IO.IN);
        cover2.setIo(IO.OUT);
        ItemStack stack = new ItemStack(Items.DIAMOND, 64);
        chest1.getItemHandlerCap(Direction.UP, false).insertItem(0, stack, false);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(
                    ItemStack.isSameItem(chest2.getStored(), stack) && chest2.getStoredAmount() == stack.getCount(),
                    "ender item link cover didn't transfer items");
            helper.succeed();
        });
    }

    @TestHolder()
    // TODO this should use an actual structure instead of building it here
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void redstoneLinkCoverTest(GameTestHelper helper) {
        QuantumTankMachine tank1 = (QuantumTankMachine) TestUtils.setMachine(helper, new BlockPos(1, 1, 1),
                GTMachines.SUPER_TANK[1]);
        QuantumTankMachine tank2 = (QuantumTankMachine) TestUtils.setMachine(helper, new BlockPos(1, 1, 3),
                GTMachines.SUPER_TANK[1]);
        EnderRedstoneLinkCover cover1 = (EnderRedstoneLinkCover) TestUtils.placeCover(helper, tank1,
                GTItems.COVER_ENDER_REDSTONE_LINK.asStack(), Direction.UP);
        EnderRedstoneLinkCover cover2 = (EnderRedstoneLinkCover) TestUtils.placeCover(helper, tank2,
                GTItems.COVER_ENDER_REDSTONE_LINK.asStack(), Direction.UP);
        cover1.setIo(IO.IN);
        cover2.setIo(IO.OUT);
        helper.setBlock(new BlockPos(1, 2, 1),
                Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.REDSTONE_LAMP);
        helper.pullLever(new BlockPos(1, 2, 1));

        helper.onEachTick(() -> {
            if (helper.getTick() < 10) return;
            TestUtils.assertLampOn(helper, new BlockPos(1, 2, 3));
        });
        helper.runAtTickTime(20, helper::succeed);
    }

    @TestHolder()
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void redstoneLinkCoverRebindTest(GameTestHelper helper) {
        var level = helper.getLevel();
        var tank = TestUtils.setMachine(helper, new BlockPos(1, 1, 1), GTMachines.SUPER_TANK[1]);
        var cover = (EnderRedstoneLinkCover) TestUtils.placeCover(helper, tank,
                GTItems.COVER_ENDER_REDSTONE_LINK.asStack(), Direction.UP);
        var colors = HexFormat.of().withUpperCase();
        int colorSeed = UUID.randomUUID().hashCode();
        String color = colors.toHexDigits(colorSeed);
        String nextColor = colors.toHexDigits(colorSeed + 1);
        String channelName = "ERLink#" + color;
        String nextChannelName = "ERLink#" + nextColor;
        var owner = UUID.randomUUID();
        var registry = VirtualEnderRegistry.getInstance();
        var type = EntryTypes.ENDER_REDSTONE;

        cover.setChannelName(color);
        cover.setIo(IO.IN);
        var channel = registry.getEntry(null, type, channelName);
        helper.assertTrue(channel != null && channel.getMembers().size() == 1 && channel.getSignal() == 0,
                "new redstone link must start with one unpowered member");
        var member = channel.getMembers().keySet().iterator().next();
        var snapshot = tank.saveWithFullMetadata(level.registryAccess());
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.REDSTONE_BLOCK);

        helper.runAtTickTime(10, () -> {
            helper.assertTrue(channel.getMembers().getShort(member) == 15, "redstone input was not sampled");

            // Reload the existing cover, then reload a new cover from an older block snapshot.
            tank.setRemoved();
            tank.clearRemoved();
            helper.assertTrue(channel.getMembers().getShort(member) == 15,
                    "rebinding the same cover reset its signal before the next sample");

            BlockPos pos = tank.getBlockPos();
            level.removeBlockEntity(pos);
            var reloaded = (QuantumTankMachine) BlockEntity.loadStatic(pos, tank.getBlockState(), snapshot,
                    level.registryAccess());
            helper.assertTrue(reloaded != null, "saved tank could not be loaded");
            level.setBlockEntity(reloaded);
            var reloadedCover = (EnderRedstoneLinkCover) reloaded.getCoverContainer().getCoverAtSide(Direction.UP);
            helper.assertTrue(reloadedCover != null && reloadedCover != cover &&
                    channel.getMembers().size() == 1 && channel.getMembers().getShort(member) == 15,
                    "loading a stale block snapshot reset or duplicated the shared channel member");

            reloaded.setOwnerUUID(owner);
            reloadedCover.setPermission(Permissions.PRIVATE);
            var privateChannel = registry.getEntry(owner, type, channelName);
            helper.assertTrue(channel.getMembers().isEmpty() && !registry.hasEntry(null, type, channelName),
                    "permission change left the old public binding registered");
            helper.assertTrue(privateChannel != null && privateChannel.getMembers().containsKey(member) &&
                    privateChannel.getSignal() == 0, "new private membership did not start unpowered");

            reloadedCover.setChannelName(nextColor);
            helper.assertTrue(privateChannel.getMembers().isEmpty() && !registry.hasEntry(owner, type, channelName),
                    "channel change left the old private binding registered");
        });

        helper.runAtTickTime(20, () -> {
            var finalChannel = registry.getEntry(owner, type, nextChannelName);
            helper.assertTrue(finalChannel != null && finalChannel.getMembers().getShort(member) == 15,
                    "reloaded cover did not publish to its new channel");
            var reloaded = (QuantumTankMachine) level.getBlockEntity(tank.getBlockPos());
            helper.assertTrue(reloaded.getCoverContainer().removeCover(false, Direction.UP, null),
                    "reloaded cover could not be removed");
            helper.assertTrue(finalChannel.getMembers().isEmpty() && !registry.hasEntry(owner, type, nextChannelName),
                    "cover removal left a registered signal");
            helper.succeed();
        });
    }
}
