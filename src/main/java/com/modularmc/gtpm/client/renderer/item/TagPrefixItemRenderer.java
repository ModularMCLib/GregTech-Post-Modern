package com.modularmc.gtpm.client.renderer.item;

import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconSet;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconType;
import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.data.pack.GTDynamicResourcePack;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.data.models.model.DelegatedModel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public class TagPrefixItemRenderer {

    private static final Set<TagPrefixItemRenderer> MODELS = new ReferenceOpenHashSet<>();
    private static final List<ItemTintSource> TINTS = List.of(new GTItemTintSource(0), new GTItemTintSource(1),
            new GTItemTintSource(2), new GTItemTintSource(3));

    public static void create(Item item, MaterialIconType type, MaterialIconSet iconSet) {
        MODELS.add(new TagPrefixItemRenderer(item, type, iconSet));
    }

    public static void reinitModels() {
        for (TagPrefixItemRenderer model : MODELS) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(model.item);
            Identifier geometry = itemId.withPrefix("item/");
            GTDynamicResourcePack.addModel(geometry, new DelegatedModel(model.type.getItemModelPath(model.iconSet, true)));
            GTDynamicResourcePack.addItemDefinition(itemId,
                    new CuboidItemModelWrapper.Unbaked(geometry, Optional.empty(), TINTS));
        }
    }

    private final Item item;
    private final MaterialIconType type;
    private final MaterialIconSet iconSet;

    private TagPrefixItemRenderer(Item item, MaterialIconType type, MaterialIconSet iconSet) {
        this.item = item;
        this.type = type;
        this.iconSet = iconSet;
    }
}
