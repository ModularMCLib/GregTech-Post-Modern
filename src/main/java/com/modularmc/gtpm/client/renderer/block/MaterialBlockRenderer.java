package com.modularmc.gtpm.client.renderer.block;

import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconSet;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialIconType;
import com.modularmc.gtpm.utils.data.RuntimeBlockstateProvider;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.Set;

public class MaterialBlockRenderer {

    private static final Set<MaterialBlockRenderer> MODELS = new ReferenceOpenHashSet<>();

    public static void create(Block block, MaterialIconType type, MaterialIconSet iconSet) {
        MODELS.add(new MaterialBlockRenderer(block, type, iconSet));
    }

    public static void reinitModels() {
        for (MaterialBlockRenderer model : MODELS) {
            Identifier modelId = model.type.getBlockModelPath(model.iconSet, true);

            RuntimeBlockstateProvider.INSTANCE.materialBlock(BlockModelGenerators.createSimpleBlock(
                    model.block, BlockModelGenerators.plainVariant(modelId)), modelId);
        }
    }

    private final Block block;
    private final MaterialIconType type;
    private final MaterialIconSet iconSet;

    protected MaterialBlockRenderer(Block block, MaterialIconType type, MaterialIconSet iconSet) {
        this.block = block;
        this.type = type;
        this.iconSet = iconSet;
    }
}
