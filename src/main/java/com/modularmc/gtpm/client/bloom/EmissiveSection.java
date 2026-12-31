package com.modularmc.gtpm.client.bloom;

import com.modularmc.gtpm.client.renderer.GTRenderTypes;
import com.modularmc.gtpm.client.util.TextureMetadataHelper;

import com.modularmc.mmclutils.api.schedule.ScopedOverride;

import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;

import com.mojang.blaze3d.vertex.BufferBuilder;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 只在一次原版区段编译中有效。缓冲池和上传后的网格都交给区段调度器回收。 */
@RequiredArgsConstructor
public final class EmissiveSection {

    private static final ThreadLocal<ScopedOverride.Object<EmissiveSection>> CURRENT = ThreadLocal
            .withInitial(ScopedOverride.Object::new);

    private final SectionBufferBuilderPack buffers;
    private @Nullable BufferBuilder vertices;

    public ScopedOverride.Object<EmissiveSection> capture() {
        return CURRENT.get().with(this);
    }

    public static @Nullable BufferBuilder forQuad(BakedQuad quad, BlockState state, int[] ambient) {
        EmissiveSection section = CURRENT.get().getValue();
        if (section == null) return null;
        int[] data = quad.getVertices();
        int uv = IQuadTransformer.UV2;
        int stride = IQuadTransformer.STRIDE;
        if (!TextureMetadataHelper.hasBloom(quad.getSprite(), state, ambient, data[uv], data[uv + stride],
                data[uv + 2 * stride], data[uv + 3 * stride]))
            return null;
        if (section.vertices == null) {
            var layer = GTRenderTypes.bloom();
            section.vertices = new BufferBuilder(section.buffers.buffer(layer), layer.mode(), layer.format());
        }
        return section.vertices;
    }

    public void finish(SectionCompiler.Results result) {
        if (vertices != null) {
            result.renderedLayers.put(GTRenderTypes.bloom(), vertices.buildOrThrow());
        }
    }
}
