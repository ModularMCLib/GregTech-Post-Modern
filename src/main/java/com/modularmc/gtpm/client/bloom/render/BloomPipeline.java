package com.modularmc.gtpm.client.bloom.render;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.client.bloom.EmissionStyle;
import com.modularmc.gtpm.client.bloom.BloomFrame;
import com.modularmc.gtpm.config.BloomSource;
import com.modularmc.gtpm.config.GTPMConfigHolder.ClientConfigs.BloomOptions;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import static org.lwjgl.opengl.GL33C.*;
import static org.lwjgl.opengl.GL43C.GL_FILTER;
import static org.lwjgl.opengl.GL43C.GL_FRAMEBUFFER_RENDERABLE;
import static org.lwjgl.opengl.GL43C.glGetInternalformati;

/** 在渲染线程保存场景颜色快照，缩小和放大各用独立的纹理，避免同时读写同一目标。 */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
@NullMarked
public final class BloomPipeline implements AutoCloseable {

    public static final RenderPipeline TERRAIN = RenderPipeline.builder(RenderPipelines.TERRAIN_SNIPPET)
            .withLocation(GTPM.id("pipeline/terrain_emission"))
            .withVertexShader(GTPM.id("core/block_relief")).withFragmentShader(GTPM.id("core/block_relief"))
            .withShaderDefine("EMISSION")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false, -1, -1)).build();
    // 图元、背面剔除与纹理开关决定管线；具体的纹理在每批提交时绑定。
    private static final RenderPipeline[][] DYNAMIC = new RenderPipeline[VertexFormat.Mode.values().length][4];
    private static final long MAX_BYTES = 256L << 20;
    private final int worldFramebuffer;
    private final ObjectArrayList<BloomTarget> owned = new ObjectArrayList<>();
    private final int program;
    private final int vao;
    private final int pass;
    private final int size;
    private final int weight;
    private final int thresholds;
    private final int flags;
    private final int gain;
    private final int format;
    private BloomTarget scene;
    private @Nullable EmissionTarget mask;
    private BloomTarget[] down;
    private BloomTarget[] up;
    private int requestedLevels;

    public BloomPipeline(ResourceManager resources) throws IOException {
        program = link(resources);
        vao = glGenVertexArrays();
        worldFramebuffer = glGenFramebuffers();
        pass = glGetUniformLocation(program, "Pass");
        size = glGetUniformLocation(program, "OutputSize");
        weight = glGetUniformLocation(program, "Weight");
        thresholds = glGetUniformLocation(program, "Thresholds");
        flags = glGetUniformLocation(program, "Flags");
        gain = glGetUniformLocation(program, "Gain");
        int previous = glGetInteger(GL_CURRENT_PROGRAM);
        glUseProgram(program);
        glUniform1i(glGetUniformLocation(program, "InputImage"), 0);
        glUniform1i(glGetUniformLocation(program, "OtherImage"), 1);
        glUniform1i(glGetUniformLocation(program, "WorldDepth"), 2);
        glUseProgram(previous);
        // OpenGL 3.2 核心支持 RGBA16F 过滤和颜色输出。后处理全程关闭混合。
        format = GL.getCapabilities().OpenGL43 &&
                (glGetInternalformati(GL_TEXTURE_2D, GL_RGBA16F, GL_FRAMEBUFFER_RENDERABLE) == GL_NONE ||
                        glGetInternalformati(GL_TEXTURE_2D, GL_RGBA16F, GL_FILTER) == GL_NONE) ? GL_RGBA8 : GL_RGBA16F;
        if (format == GL_RGBA8) GTPM.LOGGER.warn("Bloom using LDR targets because RGBA16F filtering is unavailable");
    }

    private static int compile(ResourceManager resources, String file, int stage) throws IOException {
        String source;
        try (var input = resources.open(GTPM.id("shaders/bloom/" + file))) {
            source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        int shader = glCreateShader(stage);
        glShaderSource(shader, source);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            String log = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new IOException("Failed to compile " + file + " " + log);
        }
        return shader;
    }

    private static int link(ResourceManager resources) throws IOException {
        int id = glCreateProgram();
        try {
            for (int stage : new int[] { GL_VERTEX_SHADER, GL_FRAGMENT_SHADER }) {
                int shader = compile(resources, stage == GL_VERTEX_SHADER ? "fullscreen.vsh" : "pyramid.fsh", stage);
                glAttachShader(id, shader);
                glDeleteShader(shader);
            }
            glLinkProgram(id);
            if (glGetProgrami(id, GL_LINK_STATUS) == GL_FALSE) {
                throw new IOException("Bloom shader link failed " + glGetProgramInfoLog(id));
            }
            return id;
        } catch (IOException | RuntimeException failure) {
            glDeleteProgram(id);
            throw failure;
        }
    }

    private BloomTarget allocate(int width, int height, int type) {
        var target = BloomTarget.create(width, height, type);
        owned.add(target);
        return target;
    }

    private void resize(int width, int height, BloomOptions options, BloomSource source) {
        boolean extra = source.extra() && options.extraChannelStrength > 0;
        if (!owned.isEmpty() && scene.width == width && scene.height == height &&
                requestedLevels == options.levels && (mask != null) == extra)
            return;
        releaseTargets();
        requestedLevels = options.levels;
        int bytes = format == GL_RGBA16F ? 8 : 4;
        long total = (long) width * height * (4 + bytes + (extra ? 4 : 0));
        int count = 1;
        int w = width, h = height;
        while (count <= requestedLevels && (w > 1 || h > 1)) {
            w = (w + 1) / 2;
            h = (h + 1) / 2;
            long cost = (long) w * h * bytes * 2;
            if (total + cost > MAX_BYTES) break;
            total += cost;
            count++;
        }
        if (total > MAX_BYTES || (count == 1 && (width > 1 || height > 1))) {
            throw new IllegalStateException("Bloom exceeds target budget at " + width + "x" + height);
        }
        if (extra) mask = new EmissionTarget(width, height);
        try (var state = new RenderState()) {
            allocatePyramid(width, height, count);
        }
    }

    private void allocatePyramid(int width, int height, int count) {
        scene = allocate(width, height, GL_RGBA8);
        down = new BloomTarget[count];
        up = new BloomTarget[count];
        for (int i = 0; i < count; ++i) {
            down[i] = allocate(width, height, format);
            if (i > 0 && i < count - 1) up[i] = allocate(width, height, format);
            width = (width + 1) / 2;
            height = (height + 1) / 2;
        }
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(TERRAIN);
        for (var mode : VertexFormat.Mode.values()) {
            if (mode == VertexFormat.Mode.LINES) continue;
            for (int variant = 0; variant < 4; variant++) {
                var pipeline = dynamicPipeline(mode, variant);
                DYNAMIC[mode.ordinal()][variant] = pipeline;
                event.registerPipeline(pipeline);
            }
        }
    }

    private static RenderPipeline dynamicPipeline(VertexFormat.Mode mode, int variant) {
        var shader = GTPM.id("core/dynamic_emission");
        var pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withLocation(GTPM.id("pipeline/emission_" + mode.name().toLowerCase(Locale.ROOT) + "_" + variant))
                .withVertexShader(shader).withFragmentShader(shader)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
                .withCull((variant & 1) != 0);
        if ((variant & 2) != 0) {
            pipeline.withShaderDefine("TEXTURED").withSampler("Sampler0")
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, mode);
        } else pipeline.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, mode);
        return pipeline.build();
    }

    /** 只持有自己的颜色附件，深度仅在本次提交窗口内借用。 */
    private static final class EmissionTarget extends TextureTarget {

        private EmissionTarget(int width, int height) {
            super("gtpm:emission", width, height, false);
        }

        private void borrow(@Nullable RenderTarget world) {
            depthTexture = world == null ? null : world.getDepthTexture();
            depthTextureView = world == null ? null : world.getDepthTextureView();
        }
    }

    /** 仅在 collect 回调内供地形程序读取。 */
    public RenderTarget mask() {
        return mask;
    }

    /** 在玻璃等透明方块写入深度之前，用不透明场景深度筛选可见光源。 */
    public void collect(RenderTarget world, BloomOptions options, BloomSource source, @Nullable Runnable terrain,
                        EmissionBatches dynamic) {
        resize(world.width, world.height, options, source);
        if (mask == null) return;
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(mask.getColorTexture(), 0);
        mask.borrow(world);
        try {
            if (terrain != null) terrain.run();
            dynamic.draw(this::drawEmission);
        } finally {
            mask.borrow(null);
        }
    }

    /** 重用主视图的顶点、可见区段及透明排序，不构建第二套区段网格。 */
    public static void drawTerrain(ChunkSectionsToRender sections, GpuSampler sampler) {
        var target = BloomFrame.emissionTarget();
        var auto = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        int count = sections.maxIndicesRequired();
        var indices = count == 0 ? null : auto.getBuffer(count);
        var indexType = count == 0 ? null : auto.type();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "GTPM terrain emission", target.getColorTextureView(), OptionalInt.empty(),
                target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(TERRAIN);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler0", sections.textureView(), sampler);
            pass.bindTexture("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            for (var layer : ChunkSectionLayer.values()) {
                for (var draws : sections.drawGroupsPerLayer().get(layer).values()) {
                    if (!draws.isEmpty()) {
                        pass.drawMultipleIndexed(layer.translucent() ? draws.reversed() : draws, indices, indexType,
                                List.of("ChunkSection"), sections.chunkSectionInfos());
                    }
                }
            }
        }
    }

    private void drawEmission(EmissionStyle style, MeshData mesh) {
        var state = mesh.drawState();
        int variant = (style.texture() == null ? 0 : 2) | (style.cull() ? 1 : 0);
        var pipeline = DYNAMIC[state.mode().ordinal()][variant];
        var vertices = state.format().uploadImmediateVertexBuffer(mesh.vertexBuffer());
        var auto = RenderSystem.getSequentialBuffer(state.mode());
        var indices = auto.getBuffer(state.indexCount());
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrix(),
                new Vector4f(1), new Vector3f(), new Matrix4f());
        var texture = style.texture() == null ? null :
                Minecraft.getInstance().getTextureManager().getTexture(style.texture());
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "GTPM dynamic emission", mask.getColorTextureView(), OptionalInt.empty(),
                mask.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            if (texture != null) pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices, auto.type());
            pass.drawIndexed(0, 0, state.indexCount(), 1);
        }
    }

    public void composite(RenderTarget world, BloomOptions options, BloomSource source, boolean overlay) {
        glDisable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        glDisable(GL_BLEND);
        glColorMask(true, true, true, true);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, worldFramebuffer);
        glFramebufferTexture2D(GL_READ_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D,
                ((GlTexture) world.getColorTexture()).glId(), 0);
        scene.bind();
        glBlitFramebuffer(0, 0, scene.width, scene.height, 0, 0, scene.width, scene.height,
                GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindVertexArray(vao);
        glUseProgram(program);
        glUniform4f(thresholds, options.visibleThreshold, options.extraThreshold,
                options.softKnee, options.extraChannelStrength);
        glUniform4i(flags, source.visible() ? 1 : 0, mask != null ? 1 : 0,
                options.includeSky ? 1 : 0, options.bloomTonemap ? 1 : 0);
        glUniform2f(gain, options.strength * (overlay ? options.irisOverlayStrength : 1), options.lumaAdapt);
        glActiveTexture(GL_TEXTURE2);
        glBindTexture(GL_TEXTURE_2D, ((GlTexture) world.getDepthTexture()).glId());
        if (mask == null) scene.sample(1);
        else {
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, ((GlTexture) mask.getColorTexture()).glId());
        }
        draw(0, scene, down[0]);
        // 写回世界帧缓冲前解除对世界深度的采样，避免读写冲突。
        scene.sample(2);
        for (int i = 1; i < down.length; i++) {
            draw(i == 1 ? 1 : 2, down[i - 1], down[i]);
        }
        var blurred = down[down.length - 1];
        for (int i = down.length - 2; i > 0; --i) {
            down[i].sample(1);
            glUniform1f(weight, 1f / (down.length - i));
            draw(3, blurred, up[i]);
            blurred = up[i];
        }
        scene.sample(1);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, worldFramebuffer);
        glViewport(0, 0, scene.width, scene.height);
        glColorMask(true, true, true, false);
        fullscreen(4, blurred, scene.width, scene.height);
    }

    private void draw(int step, BloomTarget input, BloomTarget output) {
        output.bind();
        fullscreen(step, input, output.width, output.height);
    }

    private void fullscreen(int step, BloomTarget input, int width, int height) {
        input.sample(0);
        glUniform1i(pass, step);
        glUniform2f(size, width, height);
        glDrawArrays(GL_TRIANGLES, 0, 3);
    }

    private void releaseTargets() {
        owned.forEach(BloomTarget::close);
        owned.clear();
        if (mask != null) mask.destroyBuffers();
        mask = null;
    }

    @Override
    public void close() {
        releaseTargets();
        glDeleteFramebuffers(worldFramebuffer);
        glDeleteVertexArrays(vao);
        glDeleteProgram(program);
    }

    /** 只负责释放自己的颜色纹理和帧缓冲。挂接的深度纹理由世界持有。 */
    private record BloomTarget(int framebuffer, int texture, int width, int height) implements AutoCloseable {

        private static BloomTarget create(int width, int height, int format) {
            var target = new BloomTarget(glGenFramebuffers(), glGenTextures(), width, height);
            try {
                target.sample(0);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
                glTexImage2D(GL_TEXTURE_2D, 0, format, width, height, 0, GL_RGBA,
                        format == GL_RGBA16F ? GL_HALF_FLOAT : GL_UNSIGNED_BYTE, 0L);
                target.bind();
                glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target.texture, 0);
                target.validate();
                return target;
            } catch (RuntimeException failure) {
                target.close();
                throw failure;
            }
        }

        private void validate() {
            int status = glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER);
            if (status != GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException(
                        "Incomplete bloom target " + width + "x" + height + ", status " + status);
            }
        }

        private void bind() {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, framebuffer);
            glViewport(0, 0, width, height);
        }

        private void sample(int unit) {
            glActiveTexture(GL_TEXTURE0 + unit);
            glBindTexture(GL_TEXTURE_2D, texture);
        }

        @Override
        public void close() {
            glDeleteFramebuffers(framebuffer);
            glDeleteTextures(texture);
        }
    }
}
