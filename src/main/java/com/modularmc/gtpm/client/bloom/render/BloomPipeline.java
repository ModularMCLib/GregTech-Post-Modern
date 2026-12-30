package com.modularmc.gtpm.client.bloom.render;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.client.bloom.EmissionStyle;
import com.modularmc.gtpm.config.BloomSource;
import com.modularmc.gtpm.config.GTPMConfigHolder.ClientConfigs.BloomOptions;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.lwjgl.opengl.GL30C.*;
import static org.lwjgl.opengl.GL32C.glFramebufferTexture;
import static org.lwjgl.opengl.GL43C.GL_FILTER;
import static org.lwjgl.opengl.GL43C.GL_FRAMEBUFFER_RENDERABLE;
import static org.lwjgl.opengl.GL43C.glGetInternalformati;

/** 在渲染线程保存场景颜色快照，缩小和放大各用独立的纹理，避免同时读写同一目标。 */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
@NullMarked
public final class BloomPipeline implements AutoCloseable {

    private static @Nullable ShaderInstance textured;
    private static final long MAX_BYTES = 256L << 20;
    private static final float[] CLEAR = { 0, 0, 0, 0 };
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
    private @Nullable BloomTarget mask;
    private BloomTarget[] down;
    private BloomTarget[] up;
    private int requestedLevels;

    public BloomPipeline(ResourceManager resources) throws IOException {
        program = link(resources);
        vao = glGenVertexArrays();
        pass = glGetUniformLocation(program, "Pass");
        size = glGetUniformLocation(program, "OutputSize");
        weight = glGetUniformLocation(program, "Weight");
        thresholds = glGetUniformLocation(program, "Thresholds");
        flags = glGetUniformLocation(program, "Flags");
        gain = glGetUniformLocation(program, "Gain");
        glUseProgram(program);
        glUniform1i(glGetUniformLocation(program, "InputImage"), 0);
        glUniform1i(glGetUniformLocation(program, "OtherImage"), 1);
        glUniform1i(glGetUniformLocation(program, "WorldDepth"), 2);
        glUseProgram(0);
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
        scene = allocate(width, height, GL_RGBA8);
        if (extra) mask = allocate(width, height, GL_RGBA8);
        down = new BloomTarget[count];
        up = new BloomTarget[count];
        for (int i = 0; i < count; ++i) {
            down[i] = allocate(width, height, format);
            if (i > 0 && i < count - 1) up[i] = allocate(width, height, format);
            width = (width + 1) / 2;
            height = (height + 1) / 2;
        }
    }

    /** 纹理发光着色器由原版管理，资源重载时随其他核心着色器一同替换和释放。 */
    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), GTPM.id("dynamic_emission"),
                DefaultVertexFormat.POSITION_TEX_COLOR), shader -> textured = shader);
    }

    /** 在玻璃等透明方块写入深度之前，用不透明场景深度筛选可见光源。 */
    public boolean collect(RenderTarget world, int depth, BloomOptions options, BloomSource source, Runnable terrain,
                           EmissionBatches dynamic) {
        resize(world.viewWidth, world.viewHeight, options, source);
        if (mask == null) return true;
        mask.bind();
        try {
            // 让驱动按纹理本身的类型挂接。多重采样深度与单采样颜色不兼容时，完整性检查会拒绝绘制。
            glFramebufferTexture(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, depth, 0);
            if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) return false;
            RenderSystem.colorMask(true, true, true, true);
            glClearBufferfv(GL_COLOR, 0, CLEAR);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL_LEQUAL);
            RenderSystem.depthMask(false);
            RenderSystem.enablePolygonOffset();
            RenderSystem.polygonOffset(-1, -1);
            terrain.run();
            RenderSystem.disablePolygonOffset();
            dynamic.draw(this::drawEmission);
            return true;
        } finally {
            mask.bind();
            glFramebufferTexture(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, 0, 0);
        }
    }

    private void drawEmission(EmissionStyle style, MeshData mesh) {
        if (style.texture() == null) {
            RenderSystem.setShader(GameRenderer::getRendertypeLightningShader);
        } else {
            RenderSystem.setShaderTexture(0, style.texture());
            RenderSystem.setShader(() -> textured);
        }
        // 地形绘制结束时会重置写掩码。动态批次只使用受控状态，绝不执行外部渲染类型的输出逻辑。
        mask.bind();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL_LEQUAL);
        RenderSystem.depthMask(false);
        if (style.cull()) RenderSystem.enableCull();
        else RenderSystem.disableCull();
        // 输入是未预乘颜色，按覆盖率混合后与区段发光层共用同一份预乘缓冲。
        RenderStateShard.TRANSLUCENT_TRANSPARENCY.setupRenderState();
        BufferUploader.drawWithShader(mesh);
    }

    public void composite(RenderTarget world, BloomOptions options, BloomSource source, boolean overlay) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.colorMask(true, true, true, true);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, world.frameBufferId);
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
        RenderSystem.activeTexture(GL_TEXTURE2);
        RenderSystem.bindTexture(world.getDepthTextureId());
        (mask != null ? mask : scene).sample(1);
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
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, world.frameBufferId);
        RenderSystem.viewport(0, 0, scene.width, scene.height);
        RenderSystem.colorMask(true, true, true, false);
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
        mask = null;
    }

    @Override
    public void close() {
        releaseTargets();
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
            RenderSystem.viewport(0, 0, width, height);
        }

        private void sample(int unit) {
            RenderSystem.activeTexture(GL_TEXTURE0 + unit);
            RenderSystem.bindTexture(texture);
        }

        @Override
        public void close() {
            glDeleteFramebuffers(framebuffer);
            GlStateManager._deleteTexture(texture);
        }
    }
}
