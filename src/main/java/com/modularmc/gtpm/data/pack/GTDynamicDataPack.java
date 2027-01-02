package com.modularmc.gtpm.data.pack;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.addon.AddonFinder;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.SharedConstants;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.DataMapLoader;
import net.neoforged.neoforge.registries.datamaps.DataMapFile;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import com.google.common.collect.Sets;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class GTDynamicDataPack implements PackResources {

    protected static final ObjectSet<String> SERVER_DOMAINS = new ObjectOpenHashSet<>();
    protected static final GTDynamicPackContents CONTENTS = new GTDynamicPackContents();

    private static final FileToIdConverter RECIPE_ID_CONVERTER = FileToIdConverter.json("recipe");
    private static final FileToIdConverter LOOT_TABLE_ID_CONVERTER = FileToIdConverter.json("loot_table");
    private static final FileToIdConverter ADVANCEMENT_ID_CONVERTER = FileToIdConverter.json("advancement");

    private final PackLocationInfo info;
    private final MetadataSectionType.WithValue<PackMetadataSection> metadata = PackMetadataSection.SERVER_TYPE.withValue(
            new PackMetadataSection(Component.literal("GTPM dynamic data"),
                    new InclusiveRange<>(SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA))));
    private final GTDynamicPackContents generated = new GTDynamicPackContents();

    static {
        SERVER_DOMAINS.addAll(Sets.newHashSet(GTPM.MOD_ID, "minecraft", "neoforge", "c"));
    }

    public GTDynamicDataPack(PackLocationInfo info) {
        this(info, AddonFinder.getAddons().keySet());
    }

    public GTDynamicDataPack(PackLocationInfo info, Collection<String> domains) {
        this.info = info;
        SERVER_DOMAINS.addAll(domains);
    }

    public static void addNamespace(String namespace) {
        SERVER_DOMAINS.add(namespace);
    }

    public static void clearServer() {
        CONTENTS.clearData();
    }

    @ApiStatus.Internal
    public static Optional<GTDynamicDataPack> find(ResourceManager resourceManager) {
        return resourceManager.listPacks().filter(GTDynamicDataPack.class::isInstance)
                .map(GTDynamicDataPack.class::cast).findFirst();
    }

    @ApiStatus.Internal
    public void beginGeneration() {
        generated.clearData();
    }

    public static void addResource(Identifier location, JsonElement obj) {
        addResource(location, obj.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static void addResource(Identifier location, byte[] data) {
        addResource(CONTENTS, location, data);
    }

    private static void addResource(GTDynamicPackContents contents, Identifier location, byte[] data) {
        if (GTPMConfigHolder.INSTANCE.dev.dumpRecipes) {
            Path parent = GTPM.GTCEU_FOLDER.resolve("dumped/data");
            writeJson(location, parent, data);
        }
        contents.addToData(location, data);
    }

    public static void addRecipe(Identifier recipeId, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                                 HolderLookup.Provider registries) {
        JsonElement recipeJson = Recipe.CODEC
                .encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), recipe)
                .getOrThrow();
        addResource(RECIPE_ID_CONVERTER.idToFile(recipeId), recipeJson);

        if (advancement != null) {
            addAdvancement(advancement, registries);
        }
    }

    public static void addAdvancement(AdvancementHolder advancement, HolderLookup.Provider registries) {
        addAdvancement(advancement.id(), advancement.value(), registries);
    }

    public static void addAdvancement(Identifier loc, Advancement advancement, HolderLookup.Provider registries) {
        JsonElement advancementJson = Advancement.CODEC
                .encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), advancement)
                .getOrThrow();
        addResource(ADVANCEMENT_ID_CONVERTER.idToFile(loc), advancementJson);
    }

    public static void addLootTable(Identifier lootTableId, LootTable table, HolderLookup.Provider registries) {
        addLootTable(CONTENTS, lootTableId, table, registries);
    }

    @ApiStatus.Internal
    public void addGeneratedLootTable(Identifier lootTableId, LootTable table, HolderLookup.Provider registries) {
        addLootTable(generated, lootTableId, table, registries);
    }

    private static void addLootTable(GTDynamicPackContents contents, Identifier lootTableId, LootTable table,
                                     HolderLookup.Provider registries) {
        JsonElement lootTableJson = LootTable.DIRECT_CODEC
                .encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), table).getOrThrow();

        Identifier fileName = LOOT_TABLE_ID_CONVERTER.idToFile(lootTableId);
        if (contents.getResource(fileName) != null) {
            GTPM.LOGGER.error("duplicate loot table: {}", lootTableId);
        }
        addResource(contents, fileName, lootTableJson.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static <T, R> void addDataMap(DataMapType<R, T> type, DataMapProvider.Builder<T, R> builder,
                                         HolderLookup.Provider provider) {
        Identifier dataMapId = FileToIdConverter
                .json(DataMapLoader.PATH + "/" + DataMapLoader.getFolderLocation(type.registryKey().identifier()))
                .idToFile(type.id());

        JsonElement dataMapJson = DataMapFile.codec(type.registryKey(), type)
                .encodeStart(provider.createSerializationContext(JsonOps.INSTANCE), builder.build().carrier())
                .getOrThrow();
        addResource(dataMapId, dataMapJson);
    }

    /**
     * if subdir is null, no file ending is appended.
     *
     * @param id     the resource location of the file to be written.
     * @param parent the parent folder where to write data to.
     * @param json   the json to write.
     */
    @ApiStatus.Internal
    public static void writeJson(Identifier id, Path parent, byte[] json) {
        try {
            Path file = parent.resolve(id.getNamespace()).resolve(id.getPath());

            Files.createDirectories(file.getParent());
            try (OutputStream output = Files.newOutputStream(file)) {
                output.write(json);
            }
        } catch (IOException e) {
            GTPM.LOGGER.error("Failed to write JSON export for file {}", id, e);
        }
    }

    @Nullable
    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length > 0 && elements[0].equals("pack.png")) {
            return () -> GTPM.class.getResourceAsStream("/icon.png");
        }
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier location) {
        if (type != PackType.SERVER_DATA) return null;
        var resource = generated.getResource(location);
        return resource == null ? CONTENTS.getResource(location) : resource;
    }

    @Override
    public void listResources(PackType packType, String namespace, String path, ResourceOutput resourceOutput) {
        if (packType != PackType.SERVER_DATA) return;
        generated.listResources(namespace, path, resourceOutput);
        CONTENTS.listResources(namespace, path, (id, resource) -> {
            if (generated.getResource(id) == null) resourceOutput.accept(id, resource);
        });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? SERVER_DOMAINS : Set.of();
    }

    @Override
    public <T> @Nullable T getMetadataSection(MetadataSectionType<T> type) {
        return metadata.unwrapToType(type).orElse(null);
    }

    @Override
    public PackLocationInfo location() {
        return info;
    }

    @Override
    public void close() {
        // Shared in-memory resources are cleared by clearServer at the next reload.
    }
}
