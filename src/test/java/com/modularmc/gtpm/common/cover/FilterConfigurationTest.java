package com.modularmc.gtpm.common.cover;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.cover.filter.SimpleFluidFilter;
import com.modularmc.gtpm.api.cover.filter.SimpleItemFilter;
import com.modularmc.gtpm.api.gui.element.GTPhantomFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTPhantomItemSlotElement;
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolderContext;
import com.modularmc.gtpm.common.cover.data.TransferMode;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.gametest.util.TestUtils;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.function.Consumer;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTPM.MOD_ID)
@ForEachTest(groups = "coverTests")
public class FilterConfigurationTest {

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void robotArmRestoresFilterCountAfterTransferAny(GameTestHelper helper) {
        var machine = TestUtils.setMachine(helper, new BlockPos(0, 1, 0), GTMachines.BUFFER[GTValues.LV]);
        var cover = (RobotArmCover) TestUtils.placeCover(helper, machine, GTItems.ROBOT_ARM_LV.asStack(),
                Direction.DOWN);
        cover.setTransferMode(TransferMode.TRANSFER_EXACT);
        var filterItem = GTItems.ITEM_FILTER.asStack();
        cover.getFilterHandler().setFilterItem(filterItem);
        var filter = (SimpleItemFilter) cover.getFilterHandler().getFilter();
        var slot = firstSlot(filter.openConfigurator(0, 0), GTPhantomItemSlotElement.class);
        var diamonds = new ItemStack(Items.DIAMOND, 23);
        slot.setItem(diamonds);
        helper.assertValueEqual(filter.testItemCount(diamonds), 23, "exact mode matches the edited count");

        cover.setTransferMode(TransferMode.TRANSFER_ANY);
        helper.assertValueEqual(filter.testItemCount(diamonds), 1, "transfer any caps the matched count");
        helper.assertValueEqual(slot.getValue().getCount(), 1, "transfer any caps the displayed count");
        filter.setIgnoreNbt(true);
        helper.assertValueEqual(SimpleItemFilter.loadFilter(filterItem).getMatches()[0].getCount(), 23,
                "editing another option preserves the configured count");

        var reloaded = (RobotArmCover) reloadCover(helper, cover);
        var reloadedFilter = reloaded.getFilterHandler().getFilter();
        helper.assertValueEqual(reloadedFilter.testItemCount(diamonds), 1, "reloaded transfer any caps the count");
        reloaded.setTransferMode(TransferMode.TRANSFER_EXACT);
        cover.setTransferMode(TransferMode.TRANSFER_EXACT);
        helper.assertValueEqual(reloadedFilter.testItemCount(diamonds), 23, "reloaded exact mode restores the count");
        helper.assertValueEqual(filter.testItemCount(diamonds), 23, "exact mode restores the match count in place");
        helper.assertValueEqual(slot.getValue().getCount(), 23, "exact mode restores the displayed count in place");
        helper.succeed();
    }

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void fluidRegulatorRestoresFilterAmountAfterTransferAny(GameTestHelper helper) {
        var machine = TestUtils.setMachine(helper, new BlockPos(0, 1, 0), GTMachines.BUFFER[GTValues.LV]);
        var cover = (FluidRegulatorCover) TestUtils.placeCover(helper, machine, GTItems.FLUID_REGULATOR_LV.asStack(),
                Direction.DOWN);
        cover.setTransferMode(TransferMode.KEEP_EXACT);
        var filterItem = GTItems.FLUID_FILTER.asStack();
        cover.filterHandler.setFilterItem(filterItem);
        var filter = (SimpleFluidFilter) cover.filterHandler.getFilter();
        var slot = firstSlot(filter.openConfigurator(0, 0), GTPhantomFluidSlotElement.class);
        var water = new FluidStack(Fluids.WATER, 3_100);
        slot.setFluid(water);
        helper.assertValueEqual(filter.testFluidAmount(water), 3_100, "exact mode matches the edited amount");

        cover.setTransferMode(TransferMode.TRANSFER_ANY);
        helper.assertValueEqual(filter.testFluidAmount(water), 1, "transfer any caps the matched amount");
        helper.assertValueEqual(slot.getFluid().getAmount(), 1, "transfer any caps the displayed amount");
        slot.setFluid(water);
        helper.assertValueEqual(SimpleFluidFilter.loadFilter(filterItem).getMatches()[0].getAmount(), 3_100,
                "setting the same visible fluid at the cap preserves the configured amount");
        filter.setIgnoreNbt(true);
        helper.assertValueEqual(SimpleFluidFilter.loadFilter(filterItem).getMatches()[0].getAmount(), 3_100,
                "editing another option preserves the configured amount");

        var reloaded = (FluidRegulatorCover) reloadCover(helper, cover);
        var reloadedFilter = reloaded.filterHandler.getFilter();
        helper.assertValueEqual(reloadedFilter.testFluidAmount(water), 1, "reloaded transfer any caps the amount");
        reloaded.setTransferMode(TransferMode.KEEP_EXACT);
        cover.setTransferMode(TransferMode.KEEP_EXACT);
        helper.assertValueEqual(reloadedFilter.testFluidAmount(water), 3_100, "reloaded exact mode restores the amount");
        helper.assertValueEqual(filter.testFluidAmount(water), 3_100, "exact mode restores the match amount in place");
        helper.assertValueEqual(slot.getFluid().getAmount(), 3_100, "exact mode restores the displayed amount in place");
        helper.succeed();
    }

    @TestHolder
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5", batch = "coverTests")
    public static void heldFilterMenusInvalidateAfterEqualStackSwap(GameTestHelper helper) {
        assertHeldFilterInvalidatesAfterSwap(helper, InteractionHand.MAIN_HAND, GTItems.ITEM_FILTER.asStack(),
                ui -> ui.getElementsByType(GTPhantomItemSlotElement.class).getFirst()
                        .setItem(new ItemStack(Items.DIAMOND)));
        assertHeldFilterInvalidatesAfterSwap(helper, InteractionHand.OFF_HAND, GTItems.FLUID_FILTER.asStack(),
                ui -> ui.getElementsByType(GTPhantomFluidSlotElement.class).getFirst()
                        .setFluid(new FluidStack(Fluids.WATER, 1)));
        helper.succeed();
    }

    private static CoverBehavior reloadCover(GameTestHelper helper, CoverBehavior cover) {
        var registries = helper.getLevel().registryAccess();
        var saved = cover.getSyncDataHolder().serializeToSaveFieldData(registries);
        var reloaded = cover.coverDefinition.createCoverBehavior(cover.coverHolder, cover.attachedSide);
        reloaded.getSyncDataHolder().deserializeFieldData(registries, saved, false);
        return reloaded;
    }

    private static <T extends UIElement> T firstSlot(UIElement configurator, Class<T> type) {
        return configurator.allChildrenStream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private static void assertHeldFilterInvalidatesAfterSwap(GameTestHelper helper, InteractionHand hand,
                                                            ItemStack original, Consumer<ModularUI> edit) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(hand, original);
        var holder = new HeldItemUIHolderContext(player, hand);
        var menu = holder.createMenu(1, player.getInventory(), player);
        helper.assertTrue(menu.stillValid(player), "newly opened filter menu is valid");
        edit.accept(menu.getModularUI());
        helper.assertFalse(ItemStack.matches(original, holder.getOpenedStack()),
                "editing the menu writes the filter component to the original stack");
        helper.assertTrue(menu.stillValid(player), "editing the original filter keeps its menu valid");
        player.setItemInHand(hand, original.copy());
        helper.assertFalse(menu.stillValid(player), "an equal but distinct filter stack invalidates the old menu");
    }
}
