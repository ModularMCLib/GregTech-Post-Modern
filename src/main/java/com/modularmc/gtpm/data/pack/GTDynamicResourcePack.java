package com.modularmc.gtpm.data.pack;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.addon.AddonFinder;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import net.minecraft.SharedConstants;
import net.minecraft.client.data.models.blockstates.BlockModelDefinitionGenerator;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.InclusiveRange;

import com.google.common.collect.Sets;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static com.modularmc.gtpm.data.pack.GTDynamicDataPack.writeJson;

public class GTDynamicResourcePack implements PackResources {

    protected static final ObjectSet<String> CLIENT_DOMAINS = new ObjectOpenHashSet<>();
    protected static final GTDynamicPackContents CONTENTS = new GTDynamicPackContents();

    private static final FileToIdConverter ATLAS_ID_CONVERTER = FileToIdConverter.json("atlases");
    public static final FileToIdConverter TEXTURE_ID_CONVERTER = SpriteSource.TEXTURE_ID_CONVERTER;
    public static final FileToIdConverter BLOCKSTATE_ID_CONVERTER = FileToIdConverter.json("blockstates");
    public static final FileToIdConverter ITEM_ID_CONVERTER = FileToIdConverter.json("items");
    public static final FileToIdConverter MODEL_ID_CONVERTER = FileToIdConverter.json("models");

    private final PackLocationInfo info;
    private final MetadataSectionType.WithValue<PackMetadataSection> metadata = PackMetadataSection.CLIENT_TYPE.withValue(
            new PackMetadataSection(Component.literal("GTPM dynamic assets"),
                    new InclusiveRange<>(SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES))));

    static {
        CLIENT_DOMAINS.addAll(Sets.newHashSet(GTPM.MOD_ID, "minecraft", "neoforge", "c"));
    }

    public GTDynamicResourcePack(PackLocationInfo info) {
        this(info, AddonFinder.getAddons().keySet());
    }

    public GTDynamicResourcePack(PackLocationInfo info, Collection<String> domains) {
        this.info = info;
        CLIENT_DOMAINS.addAll(domains);
    }

    public static void addNamespace(String namespace) {
        CLIENT_DOMAINS.add(namespace);
    }

    public static void clearClient() {
        CONTENTS.clearData();
    }

    public static void addResource(Identifier location, JsonElement obj) {
        addResource(location, obj.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static void addResource(Identifier location, byte[] data) {
        if (GTPMConfigHolder.INSTANCE.dev.dumpAssets) {
            Path parent = GTPM.GTCEU_FOLDER.resolve("dumped/assets");
            writeJson(location, parent, data);
        }
        CONTENTS.addToData(location, data);
    }

    public static void addBlockModel(Identifier loc, JsonElement obj) {
        if (!loc.getPath().startsWith("block/")) {
            loc = loc.withPrefix("block/");
        }
        addModel(loc, obj);
    }

    public static void addBlockModel(Identifier loc, Supplier<JsonElement> obj) {
        addBlockModel(loc, obj.get());
    }

    public static void addItemModel(Identifier loc, JsonElement obj) {
        if (!loc.getPath().startsWith("item/")) {
            loc = loc.withPrefix("item/");
        }
        addModel(loc, obj);
    }

    public static void addItemModel(Identifier loc, Supplier<JsonElement> obj) {
        addItemModel(loc, obj.get());
    }

    public static void addModel(Identifier loc, JsonElement obj) {
        loc = MODEL_ID_CONVERTER.idToFile(loc);
        addResource(loc, obj);
    }

    public static void addModel(Identifier loc, Supplier<JsonElement> obj) {
        addModel(loc, obj.get());
    }

    /** Registers a client item under its registry ID, independently of the model paths it references. */
    public static void addItemDefinition(Identifier itemId, ItemModel.Unbaked model) {
        addItemDefinition(itemId, new ClientItem(model, ClientItem.Properties.DEFAULT));
    }

    public static void addItemDefinition(Identifier itemId, ClientItem item) {
        addItemDefinition(itemId, ClientItem.CODEC.encodeStart(JsonOps.INSTANCE, item).getOrThrow());
    }

    public static void addItemDefinition(Identifier itemId, JsonElement definition) {
        addResource(ITEM_ID_CONVERTER.idToFile(itemId), definition);
    }

    public static void addBlockState(Identifier loc, JsonElement stateJson) {
        loc = BLOCKSTATE_ID_CONVERTER.idToFile(loc);
        addResource(loc, stateJson);
    }

    public static void addBlockState(Identifier loc, Supplier<JsonElement> generator) {
        addBlockState(loc, generator.get());
    }

    public static void addBlockState(BlockModelDefinitionGenerator generator) {
        addBlockState(BuiltInRegistries.BLOCK.getKey(generator.block()),
                BlockStateModelDispatcher.CODEC.encodeStart(JsonOps.INSTANCE, generator.create()).getOrThrow());
    }

    public static void addAtlasSpriteSource(Identifier atlasLoc, SpriteSource source) {
        addAtlasSpriteSourceList(atlasLoc, Collections.singletonList(source));
    }

    public static void addAtlasSpriteSourceList(Identifier loc, List<SpriteSource> sources) {
        loc = ATLAS_ID_CONVERTER.idToFile(loc);
        JsonElement sourceJson = SpriteSources.FILE_CODEC.encodeStart(JsonOps.INSTANCE, sources)
                .getOrThrow();
        addResource(loc, sourceJson);
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length > 0 && elements[0].equals("pack.png")) {
            return () -> GTPM.class.getResourceAsStream("/icon.png");
        }
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier location) {
        if (type == PackType.CLIENT_RESOURCES) {
            return CONTENTS.getResource(location);
        }
        return null;
    }

    @Override
    public void listResources(PackType packType, String namespace, String path, ResourceOutput resourceOutput) {
        if (packType == PackType.CLIENT_RESOURCES) {
            CONTENTS.listResources(namespace, path, resourceOutput);
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? CLIENT_DOMAINS : Set.of();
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
        // Shared in-memory resources are cleared by clearClient at the next reload.
    }
}
