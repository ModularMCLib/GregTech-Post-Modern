package com.modularmc.gtpm.utils.input;

import com.modularmc.gtpm.GTPM;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

import com.mojang.blaze3d.platform.InputConstants;

public final class SyncedKeyMappings {

    // 原版按键
    public static final SyncedKeyMapping VANILLA_JUMP = SyncedKeyMapping
            .createFromMC(() -> () -> Minecraft.getInstance().options.keyJump);
    public static final SyncedKeyMapping VANILLA_SNEAK = SyncedKeyMapping
            .createFromMC(() -> () -> Minecraft.getInstance().options.keyShift);
    public static final SyncedKeyMapping VANILLA_FORWARD = SyncedKeyMapping
            .createFromMC(() -> () -> Minecraft.getInstance().options.keyUp);
    public static final SyncedKeyMapping VANILLA_BACKWARD = SyncedKeyMapping
            .createFromMC(() -> () -> Minecraft.getInstance().options.keyDown);
    public static final SyncedKeyMapping VANILLA_LEFT = SyncedKeyMapping
            .createFromMC(() -> () -> Minecraft.getInstance().options.keyLeft);
    public static final SyncedKeyMapping VANILLA_RIGHT = SyncedKeyMapping
            .createFromMC(() -> () -> Minecraft.getInstance().options.keyRight);

    // GTPM 按键
    @TransKey("gtpm.key.armor_mode_switch")
    @EnUS("Armor Mode Switch")
    @ZhCN("切换盔甲模式")
    public static final SyncedKeyMapping ARMOR_MODE_SWITCH = SyncedKeyMapping.createConfigurable(
            "gtpm.key.armor_mode_switch", KeyConflictContext.IN_GAME, InputConstants.KEY_M);

    @TransKey("gtpm.key.armor_hover")
    @EnUS("Armor Hover Toggle")
    @ZhCN("切换盔甲悬浮模式")
    public static final SyncedKeyMapping ARMOR_HOVER = SyncedKeyMapping.createConfigurable(
            "gtpm.key.armor_hover", KeyConflictContext.IN_GAME, InputConstants.KEY_H);

    @TransKey("gtpm.key.enable_jetpack")
    @EnUS("Enable Jetpack")
    @ZhCN("启用喷气背包")
    public static final SyncedKeyMapping JETPACK_ENABLE = SyncedKeyMapping.createConfigurable(
            "gtpm.key.enable_jetpack", KeyConflictContext.IN_GAME, InputConstants.KEY_G);

    @TransKey("gtpm.key.enable_boots")
    @EnUS("Enable Boosted Jump")
    @ZhCN("启用跳跃提升")
    public static final SyncedKeyMapping BOOTS_ENABLE = SyncedKeyMapping.createConfigurable(
            "gtpm.key.enable_boots", KeyConflictContext.IN_GAME, InputConstants.KEY_PERIOD);

    @TransKey("gtpm.key.armor_charging")
    @EnUS("Armor Charging to Inventory Toggle")
    @ZhCN("启用/禁用盔甲向物品栏充能")
    public static final SyncedKeyMapping ARMOR_CHARGING = SyncedKeyMapping.createConfigurable(
            "gtpm.key.armor_charging", KeyConflictContext.IN_GAME, InputConstants.KEY_N);

    @TransKey("gtpm.key.tool_aoe_change")
    @EnUS("Tool AoE Mode Switch")
    @ZhCN("切换工具范围模式")
    public static final SyncedKeyMapping TOOL_AOE_CHANGE = SyncedKeyMapping.createConfigurable(
            "gtpm.key.tool_aoe_change", KeyConflictContext.IN_GAME, InputConstants.KEY_V);

    @TransKey("gtpm.key.enable_step_assist")
    @EnUS("Enable StepAssist")
    @ZhCN("启用步行辅助")
    public static final SyncedKeyMapping STEP_ASSIST_ENABLE = SyncedKeyMapping.createConfigurable(
            "gtpm.key.enable_step_assist", KeyConflictContext.IN_GAME,
            InputConstants.KEY_APOSTROPHE);

    public static void init() {
        if (GTPM.isClientSide()) {
            NeoForge.EVENT_BUS.register(SyncedKeyMapping.class);
        }
        ModLoader.postEvent(new SyncedKeyMappingEvent());
    }

    private SyncedKeyMappings() {}
}
