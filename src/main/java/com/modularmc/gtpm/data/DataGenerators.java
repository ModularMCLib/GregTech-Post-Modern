package com.modularmc.gtpm.data;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.registry.registrate.SoundEntryBuilder;
import com.modularmc.gtpm.common.data.*;
import com.modularmc.gtpm.data.tags.BiomeTagsLoader;
import com.modularmc.gtpm.data.tags.DamageTypeTagsLoader;

import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Set;

@EventBusSubscriber(modid = GTPM.MOD_ID)
public class DataGenerators {

    @SubscribeEvent
    public static void gatherClientData(GatherDataEvent.Client event) {
        event.addProvider(new SoundEntryBuilder.SoundEntryProvider(event.getGenerator().getPackOutput(), GTPM.MOD_ID));
        gatherData(event);
    }

    @SubscribeEvent
    public static void gatherServerData(GatherDataEvent.Server event) {
        gatherData(event);
    }

    private static void gatherData(GatherDataEvent event) {
        PackOutput packOutput = event.getGenerator().getPackOutput();
        event.createProvider(BiomeTagsLoader::new);
        var provider = event.addProvider(new DatapackBuiltinEntriesProvider(
                packOutput, event.getLookupProvider(), new RegistrySetBuilder()
                        .add(Registries.DAMAGE_TYPE, GTDamageTypes::bootstrap)
                        .add(Registries.CONFIGURED_FEATURE, GTConfiguredFeatures::bootstrap)
                        .add(Registries.PLACED_FEATURE, GTPlacements::bootstrap)
                        .add(Registries.DENSITY_FUNCTION, GTWorldgen::bootstrap)
                        .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, GTBiomeModifiers::bootstrap)
                        .add(Registries.JUKEBOX_SONG, GTJukeboxSongs::bootstrap)
                        .add(Registries.ENCHANTMENT_PROVIDER, GTEnchantmentProviders::bootstrap)
                        .add(GTRegistries.BEDROCK_FLUID_REGISTRY, GTBedrockFluids::bootstrap)
                        .add(GTRegistries.ORE_VEIN_REGISTRY, GTOreVeins::bootstrap),
                Set.of(GTPM.MOD_ID)));
        event.addProvider(new DamageTypeTagsLoader(packOutput, provider.getRegistryProvider()));
    }
}
