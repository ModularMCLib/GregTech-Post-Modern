package com.modularmc.gtpm.client.bloom.render;

import com.modularmc.gtpm.api.client.bloom.EmissionStyle;

import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;

/** 仅由渲染线程使用。批次保持提交顺序，正常帧之间只复用空的存储空间。 */
@NullMarked
public final class EmissionBatches implements AutoCloseable {

    private final ObjectArrayList<Batch> batches = new ObjectArrayList<>();
    private @Nullable ByteBufferBuilder memory;

    public VertexConsumer begin(EmissionStyle style) {
        if (!batches.isEmpty()) {
            var last = batches.getLast();
            if (last.style.canBatchWith(style)) return last;
            last.finish();
        }
        if (memory == null) memory = new ByteBufferBuilder(16384);
        var batch = new Batch(style, memory);
        batches.add(batch);
        return batch;
    }

    /** 收集窗口关闭后调用，绘制失败时也释放尚未上传的网格。 */
    public void draw(BiConsumer<EmissionStyle, MeshData> draw) {
        if (batches.isEmpty()) return;
        try {
            batches.getLast().finish();
            for (var batch : batches) {
                if (batch.mesh != null) draw.accept(batch.style, batch.mesh);
            }
        } finally {
            discard();
        }
    }

    /** 中途跳过收集时不能再次构建可能缺少属性的顶点，直接释放含未提交字节的缓冲。 */
    public void discard() {
        if (batches.isEmpty()) return;
        boolean unfinished = batches.getLast().writer != null;
        for (var batch : batches) {
            batch.writer = null;
            if (batch.mesh != null) {
                batch.mesh.close();
                batch.mesh = null;
            }
        }
        batches.clear();
        if (unfinished) releaseMemory();
    }

    private void releaseMemory() {
        if (memory != null) {
            memory.close();
            memory = null;
        }
    }

    @Override
    public void close() {
        discard();
        releaseMemory();
    }

    /** 只接收发光所需的属性。旧消费者失效后不能再写入已经复用或释放的堆外地址。 */
    private static final class Batch implements VertexConsumer {

        private final EmissionStyle style;
        private @Nullable BufferBuilder writer;
        private @Nullable MeshData mesh;

        private Batch(EmissionStyle style, ByteBufferBuilder memory) {
            this.style = style;
            // 原版粗线构建器会把每个顶点复制两次，必须与专用法线着色器配对。此处使用原生线段。
            var mode = switch (style.mode()) {
                case LINES -> VertexFormat.Mode.DEBUG_LINES;
                default -> style.mode();
            };
            writer = new BufferBuilder(memory, mode,
                    style.texture() == null ? DefaultVertexFormat.POSITION_COLOR :
                            DefaultVertexFormat.POSITION_TEX_COLOR);
        }

        private BufferBuilder writer() {
            if (writer == null) throw new IllegalStateException("Emission batch is closed");
            return writer;
        }

        private void finish() {
            mesh = writer().build();
            writer = null;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            writer().addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            writer().setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            writer().setColor(color);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            // DEBUG_LINES 使用固定的单像素线宽。
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            writer().setUv(u, v);
            return this;
        }

        // 本体仍接收覆盖层、光照和法线，独立发光不受它们调制。
        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
