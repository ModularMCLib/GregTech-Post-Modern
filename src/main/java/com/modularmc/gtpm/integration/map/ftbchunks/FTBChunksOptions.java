package com.modularmc.gtpm.integration.map.ftbchunks;

import com.modularmc.gtpm.GTPM;

import de.marhali.json5.exception.Json5Exception;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.config.ConfigUtil;
import dev.ftb.mods.ftblibrary.config.serializer.Json5ConfigSerializer;
import dev.ftb.mods.ftblibrary.config.value.BooleanValue;
import dev.ftb.mods.ftblibrary.config.value.Config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class FTBChunksOptions {

    private static final Path CONFIG_PATH = ConfigUtil.LOCAL_DIR.resolve("gtceu/client-config.json5");
    private static final Config CONFIG = Config.create("gtceu");
    private static final Config LAYERS = CONFIG.addGroup("journeymap.options.layers");
    private static final BooleanValue ORE_LAYER = LAYERS.addBoolean("ore_veins", false);
    private static final BooleanValue FLUID_LAYER = LAYERS.addBoolean("bedrock_fluids", false);
    private static final BooleanValue HIDE_DEPLETED = LAYERS.addBoolean("hide_depleted", false);
    private static final Map<String, BooleanValue> LAYER_OPTIONS = Map.of(
            ORE_LAYER.getKey(), ORE_LAYER, FLUID_LAYER.getKey(), FLUID_LAYER, HIDE_DEPLETED.getKey(), HIDE_DEPLETED);

    static {
        loadConfig();
    }

    private FTBChunksOptions() {}

    public static boolean showLayer(String name) {
        return LAYER_OPTIONS.get(name).get();
    }

    public static void toggleLayer(String name, boolean active) {
        LAYER_OPTIONS.get(name).set(active);
        saveConfig();
        FTBChunksAPI.clientApi().getWaypointManager()
                .ifPresent(manager -> manager.getAllWaypoints().forEach(waypoint -> {
                    if (waypoint.getName().equals(name)) {
                        waypoint.setHidden(!active);
                    }
                }));
    }

    public static boolean hideDepleted() {
        return HIDE_DEPLETED.get();
    }

    public static void loadConfig() {
        try {
            var defaults = ConfigUtil.DEFAULT_CONFIG_DIR.resolve("gtceu/client-config.json5");
            if (Files.notExists(CONFIG_PATH) && Files.exists(defaults)) {
                Files.createDirectories(CONFIG_PATH.getParent());
                Files.copy(defaults, CONFIG_PATH);
            }
            Json5ConfigSerializer.readFromFile(CONFIG, CONFIG_PATH);
        } catch (IOException | Json5Exception e) {
            GTPM.LOGGER.error("Could not load FTB Chunks layer options at {}", CONFIG_PATH, e);
        }
    }

    public static void saveConfig() {
        try {
            Json5ConfigSerializer.writeToFile(CONFIG, CONFIG_PATH);
        } catch (IOException | Json5Exception e) {
            GTPM.LOGGER.error("Could not save FTB Chunks layer options at {}", CONFIG_PATH, e);
        }
    }
}
