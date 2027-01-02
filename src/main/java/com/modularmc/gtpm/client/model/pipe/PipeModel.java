package com.modularmc.gtpm.client.model.pipe;

import com.modularmc.gtpm.api.block.PipeBlock;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.data.model.builder.PipeModelBuilder;

import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.MustBeInvokedByOverriders;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Set;

/**
 * Material pipes register with {@link #dynamicModel()} on each resource reload.
 * Fixed pipe types use the same {@link #initModels()} path in the block-state generator.
 */
public class PipeModel {

    // spotless:off
    public static final String
            SIDE_KEY           = "side",
            END_KEY            = "end",
            SIDE_SECONDARY_KEY = "side_secondary",
            END_SECONDARY_KEY  = "end_secondary",
            SIDE_OVERLAY_KEY   = "side_overlay",
            END_OVERLAY_KEY    = "end_overlay";
    // spotless:on

    public static final Set<PipeModel> DYNAMIC_MODELS = new ObjectOpenHashSet<>();

    public static void initDynamicModels() {
        for (PipeModel generator : DYNAMIC_MODELS) {
            generator.initModels();
        }
    }

    @Getter
    protected final PipeBlock<?, ?, ?> block;
    public final Identifier blockId;
    protected final GTBlockstateProvider provider;

    /**
     * The pipe's "thickness" in the (0,16] voxel range, where 1 is 1 voxel and 16 is a full block thick
     */
    protected final float thickness;
    /**
     * The pipe model's 'minimum' coordinate in the (0,16] voxel range.<br>
     * This is ex. the height of the center part's bottom edge.
     */
    protected final float minCoord;
    /**
     * The pipe model's 'maximum' coordinate in the (0,16] voxel range.<br>
     * This is ex. the height of the center part's top edge.
     */
    protected final float maxCoord;
    @Setter
    public Identifier side, end;
    @Setter
    public @Nullable Identifier sideSecondary, endSecondary;
    @Setter
    public @Nullable Identifier sideOverlay, endOverlay;

    public PipeModel(PipeBlock<?, ?, ?> block, GTBlockstateProvider provider,
                     float thickness, Identifier side, Identifier end) {
        this.block = block;
        this.blockId = BuiltInRegistries.BLOCK.getKey(this.block);
        this.provider = provider;

        // assume thickness is in the 0-1 range
        this.thickness = thickness * 16.0f;
        this.side = side;
        this.end = end;

        this.minCoord = (16.0f - this.thickness) / 2.0f;
        this.maxCoord = this.minCoord + this.thickness;
    }

    public final void dynamicModel() {
        DYNAMIC_MODELS.add(this);
    }

    @MustBeInvokedByOverriders
    public void initModels() {
        Identifier base = generateBlock(false);
        createBlockState(base);
        Identifier center = partId("center", false);
        Identifier item = segment(center, Direction.NORTH, 0, 16, false)
                .generate(blockId.withPrefix("item/"), provider);
        provider.item(block.asItem(), ItemModelUtils.tintedModel(item,
                new GTItemTintSource(0), new GTItemTintSource(1), new GTItemTintSource(2)));
    }

    protected void createBlockState(Identifier model) {
        provider.state(MultiVariantGenerator.dispatch(block, GTBlockstateProvider.dynamic(new Variant(model))));
    }

    private Identifier partId(String part, boolean active) {
        return blockId.withPath(path -> "block/pipe/" + path + "/" + part + (active ? "_active" : ""));
    }

    protected Identifier generateBlock(boolean active) {
        var parent = Identifier.withDefaultNamespace("block/block");
        var center = segment(parent, null, minCoord, maxCoord, active).generate(partId("center", active), provider);
        var connection = segment(parent, Direction.DOWN, 0, minCoord, active)
                .generate(partId("connection", active), provider);
        var model = blockId.withPrefix("block/").withSuffix(active ? "_active" : "");
        PipeModelBuilder.generatePipe(provider, model, center, connection, thickness);
        return model;
    }

    protected PipeModelBuilder segment(Identifier parent, @Nullable Direction face, float start, float finish,
                                       boolean active) {
        var part = new PipeModelBuilder(parent);
        part.particle(side);
        part.layer(face, minCoord, maxCoord, start, finish, 0, 0, 1, SIDE_KEY, END_KEY, side, end, 0, 0);
        part.layer(face, minCoord, maxCoord, start, finish, 0.001f, 0, 1, SIDE_SECONDARY_KEY, END_SECONDARY_KEY,
                sideSecondary, endSecondary, 0, 0);
        part.layer(face, minCoord, maxCoord, start, finish, 0.002f, 2, 2, SIDE_OVERLAY_KEY, END_OVERLAY_KEY,
                sideOverlay, endOverlay, 0, 0);
        return part;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PipeModel pipeModel)) return false;
        return block == pipeModel.block &&
                Objects.equals(side, pipeModel.side) &&
                Objects.equals(end, pipeModel.end) &&
                Objects.equals(sideSecondary, pipeModel.sideSecondary) &&
                Objects.equals(endSecondary, pipeModel.endSecondary) &&
                Objects.equals(sideOverlay, pipeModel.sideOverlay) &&
                Objects.equals(endOverlay, pipeModel.endOverlay);
    }

    @Override
    public int hashCode() {
        return Objects.hash(block, side, end, sideSecondary, endSecondary, sideOverlay, endOverlay);
    }

}
