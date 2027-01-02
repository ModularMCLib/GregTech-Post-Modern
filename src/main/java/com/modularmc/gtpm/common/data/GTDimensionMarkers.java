package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.data.DimensionMarker;

import com.modularmc.gtpm.common.data.models.GTModels;
import com.modularmc.registrate.localization.LocalizationDeclaration;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.util.entry.BlockEntry;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@SuppressWarnings("unused")
public class GTDimensionMarkers {

    static {
        REGISTRATE.resetCreativeModeTab();
    }

    public static final BlockEntry<Block> OVERWORLD_MARKER = createMarker("overworld",
            text -> text.source("Overworld").translation(MinecraftLocale.ZH_CN, "主世界"));
    public static final BlockEntry<Block> NETHER_MARKER = createMarker("the_nether",
            text -> text.source("The Nether").translation(MinecraftLocale.ZH_CN, "下界"));
    public static final BlockEntry<Block> END_MARKER = createMarker("the_end",
            text -> text.source("The End").translation(MinecraftLocale.ZH_CN, "末地"));

    public static final DimensionMarker OVERWORLD = REGISTRATE.dimensionMarker(Level.OVERWORLD)
            .icon(() -> OVERWORLD_MARKER)
            .register();
    public static final DimensionMarker NETHER = REGISTRATE.dimensionMarker(Level.NETHER)
            .icon(() -> NETHER_MARKER)
            .register();
    public static final DimensionMarker END = REGISTRATE.dimensionMarker(Level.END)
            .icon(() -> END_MARKER)
            .register();

    private static BlockEntry<Block> createMarker(String name, Consumer<LocalizationDeclaration.Builder> localization) {
        return REGISTRATE.block("%s_marker".formatted(name), Block::new)
                .localization(localization)
                .blockstate(() -> GTModels.dimensionMarker(name))
                .simpleItem()
                .register();
    }

    public static void init() {}
}
