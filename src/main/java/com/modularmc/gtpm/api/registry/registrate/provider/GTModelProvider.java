package com.modularmc.gtpm.api.registry.registrate.provider;

import com.modularmc.gtpm.common.data.GTMaterialBlocks;
import com.modularmc.gtpm.common.data.GTMaterialItems;
import com.modularmc.gtpm.common.item.GTBucketItem;

import com.modularmc.registrate.AbstractRegistrate;
import com.modularmc.registrate.providers.core.DataProviderInitializer;
import com.modularmc.registrate.providers.core.ProviderType;
import com.modularmc.registrate.providers.generators.RegistrateModelProvider;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/** Validates static assets without writing over the material models supplied by the runtime resource pack. */
public final class GTModelProvider extends RegistrateModelProvider {

    private static final ProviderType<GTModelProvider> TYPE = context -> new GTModelProvider(context.parent(), context.output());

    private final Set<Block> dynamicBlocks = new ReferenceOpenHashSet<>();
    private final Set<Item> dynamicItems = new ReferenceOpenHashSet<>();

    private GTModelProvider(AbstractRegistrate<?> parent, PackOutput output) {
        super(parent, output);
        GTMaterialBlocks.MATERIAL_BLOCKS.values().forEach(entry -> addBlock(entry.get()));
        GTMaterialBlocks.SURFACE_ROCK_BLOCKS.values().forEach(entry -> addBlock(entry.get()));
        GTMaterialBlocks.CABLE_BLOCKS.values().forEach(entry -> addBlock(entry.get()));
        GTMaterialBlocks.FLUID_PIPE_BLOCKS.values().forEach(entry -> addBlock(entry.get()));
        GTMaterialBlocks.ITEM_PIPE_BLOCKS.values().forEach(entry -> addBlock(entry.get()));
        GTMaterialItems.MATERIAL_ITEMS.values().forEach(entry -> dynamicItems.add(entry.asItem()));
        // Guava ArrayTable includes unregistered material/tool and material/slot combinations.
        GTMaterialItems.TOOL_ITEMS.values().stream().filter(Objects::nonNull).forEach(entry -> dynamicItems.add(entry.asItem()));
        GTMaterialItems.ARMOR_ITEMS.values().stream().filter(Objects::nonNull).forEach(entry -> dynamicItems.add(entry.asItem()));
    }

    private void addBlock(Block block) {
        dynamicBlocks.add(block);
        dynamicItems.add(block.asItem());
    }

    /** Use the current Registrate instance's sorted dependencies and registry entries for this client run. */
    public static DataProviderInitializer clientProviders(DataProviderInitializer original) {
        return new DataProviderInitializer() {

            @Override
            public RegistrySetBuilder getDatapackRegistryProviders() {
                return original.getDatapackRegistryProviders();
            }

            @Override
            public List<Sorted> getSortedProviders() {
                return original.getSortedProviders().stream().map(provider -> provider.type() == ProviderType.MODEL ?
                        new Sorted(provider.id(), TYPE, provider.parent()) : provider).toList();
            }
        };
    }

    @Override
    protected Stream<? extends Holder<Block>> getKnownBlocks() {
        return super.getKnownBlocks().filter(holder -> !dynamicBlocks.contains(holder.value()));
    }

    @Override
    protected Stream<? extends Holder<Item>> getKnownItems() {
        return super.getKnownItems().filter(holder -> !(holder.value() instanceof GTBucketItem) && !dynamicItems.contains(holder.value()));
    }
}
