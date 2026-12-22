package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.ActiveBlock;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.util.entry.BlockEntry;

import net.minecraft.world.level.block.Block;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GCYMBlocks {

    public static void init() {}

    public static final BlockEntry<Block> CASING_NONCONDUCTING = REGISTRATE
            .casingBlock("nonconducting_casing", GTPM.id("block/casings/gcym/nonconducting_casing"))
            .localization(text -> text.source("Nonconducting Casing")
                    .translation(MinecraftLocale.ZH_CN, "绝缘机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_VIBRATION_SAFE = REGISTRATE
            .casingBlock("vibration_safe_casing", GTPM.id("block/casings/gcym/vibration_safe_casing"))
            .localization(text -> text.source("Vibration-Safe Casing")
                    .translation(MinecraftLocale.ZH_CN, "防震机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_WATERTIGHT = REGISTRATE
            .casingBlock("watertight_casing", GTPM.id("block/casings/gcym/watertight_casing"))
            .localization(text -> text.source("Watertight Casing")
                    .translation(MinecraftLocale.ZH_CN, "防水机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_SECURE_MACERATION = REGISTRATE
            .casingBlock("secure_maceration_casing", GTPM.id("block/casings/gcym/secure_maceration_casing"))
            .localization(text -> text.source("Secure Maceration Casing")
                    .translation(MinecraftLocale.ZH_CN, "安全研磨机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_HIGH_TEMPERATURE_SMELTING = REGISTRATE
            .casingBlock("high_temperature_smelting_casing",
                    GTPM.id("block/casings/gcym/high_temperature_smelting_casing"))
            .localization(text -> text.source("High Temperature Smelting Casing")
                    .translation(MinecraftLocale.ZH_CN, "高温冶炼机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_LASER_SAFE_ENGRAVING = REGISTRATE
            .casingBlock("laser_safe_engraving_casing", GTPM.id("block/casings/gcym/laser_safe_engraving_casing"))
            .localization(text -> text.source("Laser-Safe Engraving Casing")
                    .translation(MinecraftLocale.ZH_CN, "激光安全机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_LARGE_SCALE_ASSEMBLING = REGISTRATE
            .casingBlock("large_scale_assembler_casing", GTPM.id("block/casings/gcym/large_scale_assembling_casing"))
            .localization(text -> text.source("Large-Scale Assembler Casing")
                    .translation(MinecraftLocale.ZH_CN, "大型组装机机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_SHOCK_PROOF = REGISTRATE
            .casingBlock("shock_proof_cutting_casing", GTPM.id("block/casings/gcym/shock_proof_cutting_casing"))
            .localization(text -> text.source("Shock Proof Cutting Casing")
                    .translation(MinecraftLocale.ZH_CN, "防震切割机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_STRESS_PROOF = REGISTRATE
            .casingBlock("stress_proof_casing", GTPM.id("block/casings/gcym/stress_proof_casing"))
            .localization(text -> text.source("Stress Proof Casing")
                    .translation(MinecraftLocale.ZH_CN, "耐压机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_CORROSION_PROOF = REGISTRATE
            .casingBlock("corrosion_proof_casing", GTPM.id("block/casings/gcym/corrosion_proof_casing"))
            .localization(text -> text.source("Corrosion Proof Casing")
                    .translation(MinecraftLocale.ZH_CN, "耐腐蚀机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_REACTION_SAFE = REGISTRATE
            .casingBlock("reaction_safe_mixing_casing", GTPM.id("block/casings/gcym/reaction_safe_mixing_casing"))
            .localization(text -> text.source("Reaction-Safe Mixing Casing")
                    .translation(MinecraftLocale.ZH_CN, "惰性搅拌机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_ATOMIC = REGISTRATE
            .casingBlock("atomic_casing", GTPM.id("block/casings/gcym/atomic_casing"))
            .localization(text -> text.source("Atomic Casing")
                    .translation(MinecraftLocale.ZH_CN, "原子机械方块"))
            .register();
    public static final BlockEntry<Block> CASING_INDUSTRIAL_STEAM = REGISTRATE
            .casingBlock("industrial_steam_casing", GTPM.id("block/casings/gcym/industrial_steam_casing"))
            .localization(text -> text.source("Industrial Steam Casing")
                    .translation(MinecraftLocale.ZH_CN, "工业蒸汽机械方块"))
            .register();

    public static final BlockEntry<ActiveBlock> SLICING_BLADES = REGISTRATE
            .activeCasing("slicing_blades", GTPM.id("block/variant/slicing_blades"))
            .localization(text -> text.source("Slicing Blades")
                    .translation(MinecraftLocale.ZH_CN, "切片刀"))
            .register();
    public static final BlockEntry<ActiveBlock> MOLYBDENUM_DISILICIDE_COIL_BLOCK = REGISTRATE
            .activeCasing("molybdenum_disilicide_coil_block", GTPM.id("block/variant/molybdenum_disilicide_coil_block"))
            .localization(text -> text.source("Molybdenum Disilicide Coil Block")
                    .translation(MinecraftLocale.ZH_CN, "二硅化钼线圈方块"))
            .register();
    public static final BlockEntry<ActiveBlock> ELECTROLYTIC_CELL = REGISTRATE
            .activeCasing("electrolytic_cell", GTPM.id("block/variant/electrolytic_cell"))
            .localization(text -> text.source("Electrolytic Cell")
                    .translation(MinecraftLocale.ZH_CN, "电解器"))
            .register();
    public static final BlockEntry<ActiveBlock> CRUSHING_WHEELS = REGISTRATE
            .activeCasing("crushing_wheels", GTPM.id("block/variant/crushing_wheels"))
            .localization(text -> text.source("Crushing Wheels")
                    .translation(MinecraftLocale.ZH_CN, "粉碎轮"))
            .register();
    public static final BlockEntry<ActiveBlock> HEAT_VENT = REGISTRATE
            .activeCasing("heat_vent", GTPM.id("block/variant/heat_vent"))
            .localization(text -> text.source("Heat Vent")
                    .translation(MinecraftLocale.ZH_CN, "散热片"))
            .register();
}
