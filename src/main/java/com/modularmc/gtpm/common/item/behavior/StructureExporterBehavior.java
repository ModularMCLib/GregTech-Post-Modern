package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHelper;
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolder;
import com.modularmc.gtpm.api.item.component.IAddInformation;
import com.modularmc.gtpm.api.item.component.IItemUIFactory;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder;
import com.modularmc.gtpm.api.sync_system.managed.SyncItem;
import com.modularmc.gtpm.client.gui.multiblock.export.StructureExportPage;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** The held stack remembers the selected source. Resource files are written only by the local player's UI. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.export",
               value = {
                       @Variant(id = "bind",
                                source = "Right-click a controller to inspect its definition.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "右键多方块主机查看结构定义。")),
                       @Variant(id = "corners",
                                source = "Sneak-right-click two opposite corners to select a region.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "潜行右键两个对角方块选定区域。")),
                       @Variant(id = "clear",
                                source = "Sneak-right-click in the air to clear the selection.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "潜行对空右键清除选区。")),
                       @Variant(id = "first",
                                source = "A  %s  ·  Sneak-right-click the opposite corner.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "已选 A 点 %s，潜行右键另一角。")),
                       @Variant(id = "second",
                                source = "B  %s  ·  %s × %s × %s  ·  Right-click in the air to inspect.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "已选 B 点 %s，范围 %s × %s × %s，对空右键查看。")),
                       @Variant(id = "cleared",
                                source = "Selection cleared.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已清除选区。")),
                       @Variant(id = "open",
                                source = "Right-click in the air to open the exporter.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "对空右键打开导出器。")),
               })
public final class StructureExporterBehavior extends ItemSyncHolder
                                             implements IItemUIFactory, IAddInformation, SyncItem {

    @SaveField
    private @Nullable ResourceLocation machineId;
    @SaveField
    private @Nullable ResourceLocation dimension;
    @SaveField
    private @Nullable BlockPos controller;
    @SaveField
    private @Nullable BlockPos first;
    @SaveField
    private @Nullable BlockPos second;
    @SaveField
    private boolean scanSelected;

    /** Immutable snapshot of the stack's positions, in one dimension. No world or machine references escape. */
    public record Selection(@Nullable ResourceLocation dimension, @Nullable BlockPos controller,
                            @Nullable BlockPos first, @Nullable BlockPos second, boolean scanSelected) {}

    public Selection selection() {
        return new Selection(dimension, controller, first, second, scanSelected);
    }

    public StructureExporterBehavior() {
        this(ItemStack.EMPTY, RegistryAccess.EMPTY);
    }

    private StructureExporterBehavior(ItemStack stack, RegistryAccess registries) {
        super(stack, registries);
    }

    @Override
    public StructureExporterBehavior createSyncHolder(ItemStack stack, RegistryAccess registries) {
        return new StructureExporterBehavior(stack, registries);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("gtpm.multiblock.export.bind").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("gtpm.multiblock.export.corners").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("gtpm.multiblock.export.open").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("gtpm.multiblock.export.clear").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isSpectator()) return InteractionResult.PASS;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer server) {
                var state = (StructureExporterBehavior) ItemSyncHolder.create(stack, server.registryAccess());
                state.selectCorner(server, pos.immutable());
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(MetaMachine.getMachine(level, pos) instanceof MultiblockControllerMachine controller)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            var state = (StructureExporterBehavior) ItemSyncHolder.create(stack, server.registryAccess());
            state.enterDimension(level);
            state.machineId = controller.getDefinition().getId();
            state.controller = pos.immutable();
            state.scanSelected = false;
            state.saveToStack();
            if (!HeldItemUIHelper.open(server, context.getHand())) return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void enterDimension(Level level) {
        ResourceLocation current = level.dimension().location();
        if (current.equals(dimension)) return;
        dimension = current;
        first = second = controller = null;
    }

    private void selectCorner(ServerPlayer player, BlockPos pos) {
        enterDimension(player.level());
        scanSelected = true;
        if (first == null || second != null) {
            first = pos;
            second = null;
            player.displayClientMessage(Component.translatable("gtpm.multiblock.export.first", pos.toShortString()),
                    true);
        } else {
            second = pos;
            var delta = second.subtract(first);
            player.displayClientMessage(Component.translatable("gtpm.multiblock.export.second", pos.toShortString(),
                    Math.abs(delta.getX()) + 1, Math.abs(delta.getY()) + 1, Math.abs(delta.getZ()) + 1), true);
        }
        saveToStack();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(ItemStack stack, Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return IItemUIFactory.super.use(stack, level, player, hand);
        if (player instanceof ServerPlayer server && !server.isSpectator()) {
            var state = (StructureExporterBehavior) ItemSyncHolder.create(stack, server.registryAccess());
            state.first = state.second = null;
            state.scanSelected = false;
            state.saveToStack();
            server.displayClientMessage(Component.translatable("gtpm.multiblock.export.cleared"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean canCreateUI(HeldItemUIHolder holder, Player player) {
        return !player.isSpectator() && holder.getSyncHolder() == this;
    }

    @Override
    public boolean isUIStillValid(HeldItemUIHolder holder, Player player) {
        return !player.isSpectator() && holder.isHoldingOpenedStack();
    }

    @Override
    public UI createUI(HeldItemUIHolder holder, Player player) {
        if (player instanceof ServerPlayer) return UI.of(UITemplate.setBounds(new UIElement(), 0, 0, 300, 200));
        return StructureExportPage.create(machineId, selection());
    }
}
