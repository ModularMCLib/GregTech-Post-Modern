package com.modularmc.gtpm.data.pack;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.data.GTRecipes;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DataMapLoader;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@GameTestHolder(GTPM.MOD_ID)
@PrefixGameTestTemplate(false)
public class GTDynamicDataPackTest {

    @GameTest(template = "empty_5x5")
    public static void generatedResourcesAreScopedToTheReload(GameTestHelper helper) throws IOException {
        String folder = "dynamic_pack_gametest";
        ResourceLocation shared = GTPM.id(folder + "/shared.json");
        ResourceLocation removed = GTPM.id(folder + "/removed.json");
        ResourceLocation changed = GTPM.id(folder + "/changed.json");
        var compostables = NeoForgeDataMaps.COMPOSTABLES;
        var dataMapFiles = FileToIdConverter.json(DataMapLoader.PATH + "/item");

        GTDynamicDataPack.addResource(shared, new JsonPrimitive("one-time registration"));

        try (var first = openResources(); var second = openResources()) {
            GTDynamicDataPack.regenerate(first, () -> {
                GTDynamicDataPack.addResource(shared, new JsonPrimitive("generated override"));
                GTDynamicDataPack.addResource(removed, new JsonPrimitive("removed in next reload"));
                GTDynamicDataPack.addResource(changed, new JsonPrimitive("first"));
                GTDynamicDataPack.addDataMap(compostables,
                        new DataMapProvider.Builder<>(compostables)
                                .add(Items.STICK.builtInRegistryHolder(), new Compostable(0.5f), false),
                        helper.getLevel().registryAccess());
            });

            helper.assertValueEqual(readString(first, shared), "generated override", "overlaid resource");
            helper.assertValueEqual(first.listResourceStacks(folder, shared::equals).get(shared).size(), 1,
                    "entries contributed by one pack to a resource stack");
            helper.assertTrue(dataMapFiles.listMatchingResourceStacks(first).containsKey(dataMapFiles.idToFile(compostables.id())),
                    "Generated data map is missing from the loader's data map folder");

            GTDynamicDataPack.regenerate(second,
                    () -> GTDynamicDataPack.addResource(changed, new JsonPrimitive("second")));

            helper.assertValueEqual(readString(first, changed), "first", "resource in the first manager");
            helper.assertValueEqual(readString(second, changed), "second", "resource in the next manager");
            helper.assertValueEqual(readString(second, shared), "one-time registration", "persistent resource");
            helper.assertTrue(second.getResource(removed).isEmpty(), "Removed resource carried over to the next reload");
            helper.assertValueEqual(second.listResources(folder, id -> true).keySet(), Set.of(shared, changed),
                    "listed resources in the next manager");
            helper.assertTrue(dataMapFiles.listMatchingResourceStacks(second).isEmpty(),
                    "Removed data map carried over to the next reload");
        }

        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void recipeRemovalUsesTheReloadsFilter(GameTestHelper helper) {
        ResourceLocation recipe = ResourceLocation.withDefaultNamespace("flint_and_steel");
        var config = GTPMConfigHolder.INSTANCE.recipes;
        boolean original = config.flintAndSteelRequireSteel;

        try (var first = openResources(); var second = openResources()) {
            try {
                config.flintAndSteelRequireSteel = true;
                helper.assertTrue(GTRecipes.prepareRecipeRemovals(first).contains(recipe),
                        "Generation must filter the recipe in the first reload");
                config.flintAndSteelRequireSteel = false;
                helper.assertFalse(GTRecipes.prepareRecipeRemovals(second).contains(recipe),
                        "Generation must include the recipe in the next reload");
            } finally {
                config.flintAndSteelRequireSteel = original;
            }

            var recipes = new HashMap<>(Map.of(recipe, Boolean.TRUE));
            GTRecipes.applyRecipeRemovals(second, recipes);
            helper.assertTrue(recipes.containsKey(recipe), "The next reload must keep the recipe");
            GTRecipes.applyRecipeRemovals(first, recipes);
            helper.assertFalse(recipes.containsKey(recipe), "The first reload must remove the recipe");
        }

        helper.succeed();
    }

    private static MultiPackResourceManager openResources() {
        var info = new PackLocationInfo("gtpm:dynamic_pack_gametest", Component.empty(), PackSource.BUILT_IN,
                Optional.empty());
        return new MultiPackResourceManager(PackType.SERVER_DATA, List.of(new GTDynamicDataPack(info, List.of())));
    }

    private static String readString(ResourceManager manager, ResourceLocation id) throws IOException {
        try (var reader = manager.getResource(id).orElseThrow().openAsReader()) {
            return JsonParser.parseReader(reader).getAsString();
        }
    }
}
