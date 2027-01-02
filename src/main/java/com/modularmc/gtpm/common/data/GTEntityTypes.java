package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.common.entity.*;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.util.entry.EntityEntry;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GTEntityTypes {

    public static final EntityEntry<DynamiteEntity> DYNAMITE = REGISTRATE
            .<DynamiteEntity>entity("dynamite", DynamiteEntity::new, MobCategory.MISC)
            .localization(text -> text.source("Dynamite").translation(MinecraftLocale.ZH_CN, "炸药"))
            .properties(builder -> builder.noLootTable().sized(0.25F, 0.25F).fireImmune().clientTrackingRange(4).updateInterval(10))
            .tag(EntityTypeTags.IMPACT_PROJECTILES)
            .register();

    public static final EntityEntry<PowderbarrelEntity> POWDERBARREL = REGISTRATE
            .<PowderbarrelEntity>entity("powderbarrel", PowderbarrelEntity::new, MobCategory.MISC)
            .localization(text -> text.source("Powderbarrel").translation(MinecraftLocale.ZH_CN, "火药桶"))
            .properties(builder -> builder.noLootTable().sized(0.98F, 0.98F).fireImmune().clientTrackingRange(10).updateInterval(10))
            .register();

    public static final EntityEntry<IndustrialTNTEntity> INDUSTRIAL_TNT = REGISTRATE
            .<IndustrialTNTEntity>entity("industrial_tnt", IndustrialTNTEntity::new, MobCategory.MISC)
            .localization(text -> text.source("Industrial TNT").translation(MinecraftLocale.ZH_CN, "工业TNT"))
            .properties(builder -> builder.noLootTable().sized(0.98F, 0.98F).fireImmune().clientTrackingRange(10).updateInterval(10))
            .register();

    public static final EntityEntry<Boat> RUBBER_BOAT = REGISTRATE
            .<Boat>entity("rubber_boat", (type, level) -> new Boat(type, level, () -> GTItems.RUBBER_BOAT.get()), MobCategory.MISC)
            .localization(text -> text.source("Rubber Boat").translation(MinecraftLocale.ZH_CN, "橡胶木船"))
            .properties(builder -> builder.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10))
            .tag(EntityTypeTags.BOAT)
            .register();

    public static final EntityEntry<ChestBoat> RUBBER_CHEST_BOAT = REGISTRATE
            .<ChestBoat>entity("rubber_chest_boat", (type, level) -> new ChestBoat(type, level, () -> GTItems.RUBBER_CHEST_BOAT.get()), MobCategory.MISC)
            .localization(text -> text.source("Rubber Boat with Chest").translation(MinecraftLocale.ZH_CN, "橡胶木运输船"))
            .properties(builder -> builder.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10))
            .tag(EntityTypeTags.BOAT)
            .register();

    public static final EntityEntry<Boat> TREATED_WOOD_BOAT = REGISTRATE
            .<Boat>entity("treated_wood_boat", (type, level) -> new Boat(type, level, () -> GTItems.TREATED_WOOD_BOAT.get()), MobCategory.MISC)
            .localization(text -> text.source("Treated Wood Boat").translation(MinecraftLocale.ZH_CN, "防腐木船"))
            .properties(builder -> builder.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10))
            .tag(EntityTypeTags.BOAT)
            .register();

    public static final EntityEntry<ChestBoat> TREATED_WOOD_CHEST_BOAT = REGISTRATE
            .<ChestBoat>entity("treated_wood_chest_boat", (type, level) -> new ChestBoat(type, level, () -> GTItems.TREATED_WOOD_CHEST_BOAT.get()), MobCategory.MISC)
            .localization(text -> text.source("Treated Wood Boat with Chest").translation(MinecraftLocale.ZH_CN, "防腐木运输船"))
            .properties(builder -> builder.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10))
            .tag(EntityTypeTags.BOAT)
            .register();

    public static void init() {}
}
