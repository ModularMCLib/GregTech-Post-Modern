package com.modularmc.gtpm.client.renderer.item;

import com.modularmc.gtpm.api.item.tool.GTToolType;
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

public class ToolItemRenderer {

    private static final Set<ToolItemRenderer> MODELS = new ReferenceOpenHashSet<>();
    private static final List<ItemTintSource> TINTS = List.of(new GTItemTintSource(0), new GTItemTintSource(1),
            new GTItemTintSource(2));

    public static void reinitModels() {
        for (ToolItemRenderer model : MODELS) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(model.item);
            Identifier geometry = itemId.withPrefix("item/");
            GTDynamicResourcePack.addModel(geometry, new DelegatedModel(model.toolType.modelLocation));
            GTDynamicResourcePack.addItemDefinition(itemId,
                    new CuboidItemModelWrapper.Unbaked(geometry, Optional.empty(), TINTS));
        }
    }

    private final Item item;
    private final GTToolType toolType;

    protected ToolItemRenderer(Item item, GTToolType toolType) {
        this.item = item;
        this.toolType = toolType;
    }

    public static void create(Item item, GTToolType toolType) {
        MODELS.add(new ToolItemRenderer(item, toolType));
    }
}
