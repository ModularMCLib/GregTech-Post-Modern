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
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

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
                       @Variant(id = "open",
                                source = "Right-click in the air to open the exporter.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "对空右键打开导出器。")),
               })
public final class StructureExporterBehavior extends ItemSyncHolder
                                             implements IItemUIFactory, IAddInformation, SyncItem {

    @SaveField
    private @Nullable ResourceLocation machineId;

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
        tips.add(Component.translatable("gtpm.multiblock.export.open").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isSpectator()) return InteractionResult.PASS;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!(MetaMachine.getMachine(level, pos) instanceof MultiblockControllerMachine controller)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            var state = (StructureExporterBehavior) ItemSyncHolder.create(stack, server.registryAccess());
            state.machineId = controller.getDefinition().getId();
            state.saveToStack();
            if (!HeldItemUIHelper.open(server, context.getHand())) return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        return StructureExportPage.create(machineId);
    }
}
