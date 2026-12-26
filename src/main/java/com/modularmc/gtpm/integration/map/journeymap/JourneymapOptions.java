package com.modularmc.gtpm.integration.map.journeymap;

import com.modularmc.gtpm.GTPM;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import journeymap.api.client.impl.OptionsDisplayFactory;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.common.option.BooleanOption;
import journeymap.api.v2.common.option.OptionCategory;
import journeymap.api.v2.common.option.OptionsRegistry;
import journeymap.client.properties.AddonProperties;
import journeymap.client.properties.ClientCategory;
import journeymap.common.properties.catagory.Category;
import journeymap.common.properties.config.BooleanField;
import journeymap.common.properties.config.ConfigField;

import java.util.List;
import java.util.Map;

public class JourneymapOptions {

    @Trans(source = "Prospection layers",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "勘探层"))
    @TransVariants(keyPrefix = JourneymapOptions.PROSPECTION_LAYERS_KEY,
                   value = {
                           @Variant(id = "bedrock_fluids",
                                    source = "Show Bedrock Fluid Veins",
                                    translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "显示基岩流体矿脉")),
                           @Variant(id = "hide_depleted",
                                    source = "Hide Depleted Veins",
                                    translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "隐藏枯竭的矿脉")),
                           @Variant(id = "ore_veins",
                                    source = "Show Ore Veins",
                                    translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "显示矿脉")),
                   })
    private static final String PROSPECTION_LAYERS_KEY = "gtpm.journeymap.options.layers";

    private final Map<String, BooleanOption> layerOptions = new Object2ObjectArrayMap<>(2);
    private final AddonProperties properties = new AddonProperties();

    public JourneymapOptions() {
        var category = new OptionCategory(GTPM.MOD_ID, PROSPECTION_LAYERS_KEY);
        String categoryId = GTPM.MOD_ID + ':' + category.getLabel();
        var displayCategory = ClientCategory.valueOf(categoryId);
        if (displayCategory == null) {
            displayCategory = ClientCategory.create(categoryId, category.getLabel(), category.getToolTip());
        }
        Map<String, ConfigField<?>> fields = new Object2ObjectArrayMap<>(2);
        for (String name : List.of("ore_veins", "bedrock_fluids")) {
            var option = new ClientLayerOption(category, displayCategory, name);
            layerOptions.put(name, option);
            fields.put(name, option.field);

            // Keep client layer settings out of the integrated server's add-on configuration.
            OptionsRegistry.OPTION_REGISTRY.get(GTPM.MOD_ID).remove(name, option);
        }
        OptionsRegistry.OPTION_REGISTRY.computeIfPresent(GTPM.MOD_ID, (id, opts) -> opts.isEmpty() ? null : opts);
        properties.setName(GTPM.MOD_ID);
        properties.setFieldMap(fields);
        OptionsDisplayFactory.register(GTPM.MOD_ID, fields);
        OptionsDisplayFactory.register(GTPM.MOD_ID, properties);
        properties.load();
    }

    public boolean showLayer(String name) {
        var option = layerOptions.get(name);
        return option != null && option.get();
    }

    public void toggleLayer(String name, boolean active) {
        var option = layerOptions.get(name);
        if (option == null) return;
        if (option.get() != active) {
            option.set(active);
            properties.save();
        }
        IClientAPI api = JourneyMapPlugin.getJmApi();
        String prefix = name + '@';
        JourneymapRenderer.getMarkers().forEach((id, m) -> {
            if (!id.startsWith(prefix)) return;
            if (!active) {
                api.remove(m);
                return;
            }
            try {
                api.show(m);
            } catch (Exception e) {
                GTPM.LOGGER.error("Failed to enable marker with name {}", id, e);
            }
        });
    }

    private static final class ClientLayerOption extends BooleanOption {

        private final BooleanField field;

        private ClientLayerOption(OptionCategory category, Category displayCategory, String name) {
            super(category, name, category.getLabel() + '.' + name, false);
            field = new BooleanField(displayCategory, getLabel(), getDefaultValue(), getSortOrder());
            config = field;
        }
    }
}
