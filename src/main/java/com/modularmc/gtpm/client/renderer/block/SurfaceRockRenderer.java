package com.modularmc.gtpm.client.renderer.block;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.utils.data.RuntimeBlockstateProvider;

import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.DelegatedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.Set;

import static net.minecraft.client.data.models.BlockModelGenerators.*;

public class SurfaceRockRenderer {

    private static final Set<SurfaceRockRenderer> MODELS = new ReferenceOpenHashSet<>();

    public static void create(Block block) {
        MODELS.add(new SurfaceRockRenderer(block));
    }

    public static void reinitModels() {
        for (SurfaceRockRenderer model : MODELS) {
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(model.block);
            Identifier modelId = blockId.withPrefix("block/");

            var provider = RuntimeBlockstateProvider.INSTANCE;
            provider.modelOutput().accept(modelId, new DelegatedModel(GTPM.id("block/surface_rock")));
            provider.materialBlock(MultiVariantGenerator.dispatch(model.block, plainVariant(modelId))
                    .with(PropertyDispatch.modify(BlockStateProperties.FACING)
                            .select(Direction.DOWN, variant -> variant)
                            .select(Direction.UP, X_ROT_180)
                            .select(Direction.NORTH, Y_ROT_90)
                            .select(Direction.SOUTH, Y_ROT_270)
                            .select(Direction.WEST, X_ROT_270)
                            .select(Direction.EAST, X_ROT_90)), modelId);
        }
    }

    private final Block block;

    protected SurfaceRockRenderer(Block block) {
        this.block = block;
    }
}
