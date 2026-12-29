package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.api.blockentity.ICopyable;
import com.modularmc.gtpm.api.item.component.IAddInformation;
import com.modularmc.gtpm.api.item.component.IInteractionItem;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.*;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.item.datacomponents.MachineConfigCopyData;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;
import com.modularmc.gtpm.utils.GTTransferUtils;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import com.mojang.serialization.Codec;
import joptsimple.internal.Strings;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@TransVariants(keyPrefix = "behaviour",
               value = {
                       @Variant(id = "memory_card.client_msg.cleared",
                                source = "Stored configuration cleared",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已清除存储的配置")),
                       @Variant(id = "memory_card.client_msg.copied",
                                source = "Copied machine configuration",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已复制机器配置")),
                       @Variant(id = "memory_card.client_msg.missing_items",
                                source = "Missing items required to paste configuration",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "缺少粘贴配置所需要的物品")),
                       @Variant(id = "memory_card.client_msg.pasted",
                                source = "Applied machine configuration",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已应用机器配置")),
                       @Variant(id = "memory_card.copy_target",
                                source = "Copying: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "复制源：%s")),
                       @Variant(id = "memory_card.disabled",
                                source = "§cDisabled§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§c已禁用§r")),
                       @Variant(id = "memory_card.enabled",
                                source = "§aEnabled§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§a已启用§r")),
                       @Variant(id = "memory_card.tooltip.copy",
                                source = "§7Sneak + R-Click to copy configuration, or clear stored data if a block other than a machine or pipe is targeted.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§7潜行+右键单击机器或管道复制配置，单击其他方块则会清除数据")),
                       @Variant(id = "memory_card.tooltip.items_to_paste",
                                source = "The following items are needed to paste this configuration:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "应用此配置需要以下物品：")),
                       @Variant(id = "memory_card.tooltip.paste",
                                source = "§7R-Click to paste machine configuration",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7右键单击以粘贴机器配置")),
                       @Variant(id = "memory_card.tooltip.view_stored",
                                source = "§8<Sneak to view stored configuration>",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§8<潜行以查看存储的配置>")),
                       @Variant(id = "setting.tooltip.allow_input",
                                source = "§2Allow Input§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§2允许输入§r")),
                       @Variant(id = "setting.tooltip.auto_output",
                                source = "§2Auto Output§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§2自动输出§r")),
                       @Variant(id = "setting.tooltip.auto_output_allow_input",
                                source = "§2Auto Output/Allow Input§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§2自动输出/允许输入§r")),
                       @Variant(id = "setting.tooltip.circuit_config",
                                source = "Programmed Circuit: ",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "编程电路：")),
                       @Variant(id = "setting.tooltip.fluid_io",
                                source = "Fluid Output: %s (%s)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "流体输出：%s（%s）")),
                       @Variant(id = "setting.tooltip.item_io",
                                source = "Item Output: %s (%s)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "物品输出：%s（%s）")),
                       @Variant(id = "setting.tooltip.muffled",
                                source = "Muffling %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "静音%s")),
                       @Variant(id = "setting.tooltip.pipe_blocked_connections",
                                source = "Pipe shuttered sides: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "管道禁入：%s")),
                       @Variant(id = "setting.tooltip.pipe_connections",
                                source = "Pipe connections: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "管道连接：%s")),
               })
public class MachineConfigCopyBehaviour implements IInteractionItem, IAddInformation {

    private static final String NONE_DIRECTION = "null";
    private static final Component ENABLED = Component.translatable("behaviour.memory_card.enabled");
    private static final Component DISABLED = Component.translatable("behaviour.memory_card.disabled");
    private static final String[] DIRECTION_STRINGS = { "§eDown§r", "§eUp§r", "§eNorth§r", "§eSouth§r", "§eWest§r",
            "§eEast§r" };

    public static String directionToString(@Nullable Direction direction) {
        if (direction == null) return NONE_DIRECTION;
        return direction.getName();
    }

    public static @Nullable Direction stringToDirection(@Nullable String str) {
        if (Strings.isNullOrEmpty(str) || NONE_DIRECTION.equalsIgnoreCase(str)) return null;
        return Direction.byName(str);
    }

    public static Component directionListComponent(int directions) {
        List<String> dirStrings = new ArrayList<>();
        if ((directions & (1)) > 0) dirStrings.add(DIRECTION_STRINGS[0]);
        if ((directions & (1 << 1)) > 0) dirStrings.add(DIRECTION_STRINGS[1]);
        if ((directions & (1 << 2)) > 0) dirStrings.add(DIRECTION_STRINGS[2]);
        if ((directions & (1 << 3)) > 0) dirStrings.add(DIRECTION_STRINGS[3]);
        if ((directions & (1 << 4)) > 0) dirStrings.add(DIRECTION_STRINGS[4]);
        if ((directions & (1 << 5)) > 0) dirStrings.add(DIRECTION_STRINGS[5]);
        return Component.literal(String.join(", ", dirStrings));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var blockEntity = context.getLevel().getBlockEntity(context.getClickedPos());
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        if (context.isSecondaryUseActive()) {
            if (blockEntity instanceof ICopyable copyable) {
                if (!MachineInteractions.canUseItem(context, MachineAction.VIEW) ||
                        blockEntity instanceof MetaMachine machine &&
                                !MachineInteractions.canCopyLinks(player, machine, null))
                    return InteractionResult.FAIL;
                var source = new ItemStack(blockEntity.getBlockState().getBlock().asItem()).getDisplayName()
                        .getString();
                stack.set(GTDataComponents.DATA_COPY_TAG,
                        new MachineConfigCopyData(source, copyable.getItemsRequiredToPaste(),
                                copyable.copyConfig(context.getLevel().registryAccess())));
            } else {
                stack.remove(GTDataComponents.DATA_COPY_TAG);
                player.displayClientMessage(Component.translatable("behaviour.memory_card.client_msg.cleared"), true);
                return InteractionResult.SUCCESS;
            }

            player.displayClientMessage(Component.translatable("behaviour.memory_card.client_msg.copied"), true);

        } else {
            MachineConfigCopyData copiedData = stack.get(GTDataComponents.DATA_COPY_TAG);
            if (copiedData == null || !(blockEntity instanceof ICopyable copyable)) return InteractionResult.PASS;
            if (!MachineInteractions.canUseItem(context, MachineAction.CONFIGURE) ||
                    blockEntity instanceof MetaMachine machine &&
                            !MachineInteractions.canCopyLinks(player, machine, copiedData.config()))
                return InteractionResult.FAIL;

            if (!player.isCreative() && !GTTransferUtils.extractItemsFromPlayerInv(player, copiedData.itemsToPaste(),
                    true)) {
                player.displayClientMessage(Component.translatable("behaviour.memory_card.client_msg.missing_items"),
                        true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) GTTransferUtils.extractItemsFromPlayerInv(player, copiedData.itemsToPaste(),
                    false);

            copyable.pasteConfig(player, context.getLevel().registryAccess(), copiedData.config());

            player.displayClientMessage(Component.translatable("behaviour.memory_card.client_msg.pasted"), true);

        }

        return InteractionResult.SUCCESS;
    }

    //// Logic for actual config options

    // NBT keys for machine config values
    private static final String PIPE_CONNECTIONS = "pipe_connections";
    private static final String PIPE_BLOCKED_CONNECTIONS = "pipe_blocked_connections";

    private static final String COVER = "cover";
    private static final String FACING_DIR = "front_facing";

    private static final String ITEM_OUTPUT_SIDE = "output_direction_item";
    private static final String ITEM_AUTO_OUTPUT = "item_auto_output";
    private static final String ALLOW_ITEM_IN_FROM_OUT = "allow_input_from_output_item";

    private static final String FLUID_OUTPUT_SIDE = "output_direction_fluid";
    private static final String FLUID_AUTO_OUTPUT = "fluid_auto_output";
    private static final String ALLOW_FLUID_IN_FROM_OUT = "allow_input_from_output_fluid";

    private static final String MUFFLED = "muffled";
    private static final String CIRCUIT = "circuit_config";

    private static void addConfigTooltips(List<Component> tooltip, MachineConfigCopyData data,
                                          Item.TooltipContext context) {
        if (context.level() == null) return;

        tooltip.add(Component.translatable("behaviour.memory_card.copy_target", data.source()));
        tooltip.add(Component.empty());

        Integer pipeConnections = getInt(data.config(), PIPE_CONNECTIONS);
        if (pipeConnections != null && pipeConnections != 0)
            tooltip.add(Component.translatable("behaviour.setting.tooltip.pipe_connections",
                    directionListComponent(pipeConnections)));
        Integer pipeBlockedConnections = getInt(data.config(), PIPE_BLOCKED_CONNECTIONS);
        if (pipeBlockedConnections != null && pipeBlockedConnections != 0)
            tooltip.add(Component.translatable("behaviour.setting.tooltip.pipe_blocked_connections",
                    directionListComponent(pipeBlockedConnections)));

        String itemOutputSide = getString(data.config(), ITEM_OUTPUT_SIDE);
        Boolean itemAutoOutput = getBoolean(data.config(), ITEM_AUTO_OUTPUT);
        Boolean allowItemInputFromOut = getBoolean(data.config(), ALLOW_ITEM_IN_FROM_OUT);
        if (itemOutputSide != null && itemAutoOutput != null && allowItemInputFromOut != null) {
            Component outputMode;
            if (itemAutoOutput && allowItemInputFromOut)
                outputMode = Component.translatable("behaviour.setting.tooltip.auto_output_allow_input");
            else if (itemAutoOutput)
                outputMode = Component.translatable("behaviour.setting.tooltip.auto_output");
            else if (allowItemInputFromOut)
                outputMode = Component.translatable("behaviour.setting.tooltip.allow_input");
            else outputMode = Component.empty();

            Direction dir = stringToDirection(itemOutputSide);
            if (dir == null) return;

            tooltip.add(Component.translatable("behaviour.setting.tooltip.item_io",
                    Component.literal(DIRECTION_STRINGS[dir.ordinal()]), outputMode));
        }

        String fluidOutputSide = getString(data.config(), FLUID_OUTPUT_SIDE);
        Boolean fluidAutoOutput = getBoolean(data.config(), FLUID_AUTO_OUTPUT);
        Boolean allowFluidInputFromOut = getBoolean(data.config(), ALLOW_FLUID_IN_FROM_OUT);
        if (fluidOutputSide != null && fluidAutoOutput != null && allowFluidInputFromOut != null) {
            Component outputMode;
            if (fluidAutoOutput && allowFluidInputFromOut)
                outputMode = Component.translatable("behaviour.setting.tooltip.auto_output_allow_input");
            else if (fluidAutoOutput)
                outputMode = Component.translatable("behaviour.setting.tooltip.auto_output");
            else if (allowFluidInputFromOut)
                outputMode = Component.translatable("behaviour.setting.tooltip.allow_input");
            else outputMode = Component.empty();

            Direction dir = stringToDirection(fluidOutputSide);
            if (dir == null) return;

            tooltip.add(Component.translatable("behaviour.setting.tooltip.fluid_io",
                    Component.literal(DIRECTION_STRINGS[dir.ordinal()]), outputMode));
        }

        Boolean muffled = getBoolean(data.config(), MUFFLED);
        if (muffled != null) tooltip.add(Component.translatable("behaviour.setting.tooltip.muffled",
                muffled ? ENABLED : DISABLED));
        Integer circuit = getInt(data.config(), CIRCUIT);
        if (circuit != null) tooltip.add(Component.translatable("behaviour.setting.tooltip.circuit_config")
                .append(Component.literal(Integer.toString(circuit)).withStyle(ChatFormatting.YELLOW)));

        if (!data.itemsToPaste().isEmpty()) {

            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("behaviour.memory_card.tooltip.items_to_paste"));

            for (var item : data.itemsToPaste()) {
                tooltip.add(Component.literal("- " + item.getCount() + "x ").append(item.getDisplayName())
                        .withStyle(ChatFormatting.DARK_GREEN));
            }
        }
    }

    private static <T> @Nullable T getField(SyncFieldData config, String key, Codec<T> codec) {
        return config.read(SyncFieldData.key(key), codec);
    }

    private static @Nullable Integer getInt(SyncFieldData config, String key) {
        return getField(config, key, Codec.INT);
    }

    private static @Nullable Boolean getBoolean(SyncFieldData config, String key) {
        return getField(config, key, Codec.BOOL);
    }

    private static @Nullable String getString(SyncFieldData config, String key) {
        return getField(config, key, Codec.STRING);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        tooltipComponents.add(Component.translatable("behaviour.memory_card.tooltip.copy"));
        tooltipComponents.add(Component.translatable("behaviour.memory_card.tooltip.paste"));
        MachineConfigCopyData data = stack.get(GTDataComponents.DATA_COPY_TAG);
        if (data == null) return;
        if (Screen.hasShiftDown()) {
            tooltipComponents.add(CommonComponents.EMPTY);
            addConfigTooltips(tooltipComponents, data, context);
        } else {
            tooltipComponents.add(Component.translatable("behaviour.memory_card.tooltip.view_stored"));
        }
    }
}
