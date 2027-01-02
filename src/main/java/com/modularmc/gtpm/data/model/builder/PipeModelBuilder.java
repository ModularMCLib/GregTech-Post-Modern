package com.modularmc.gtpm.data.model.builder;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.client.model.pipe.PipeModelLoader;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.client.model.BlockModelRotation;
import com.modularmc.mmclutils.utils.DirectionUtils;

import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import net.neoforged.neoforge.client.model.generators.template.FaceBuilder;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/** Generates pipe segments, with a shared set of restrictors per model output and diameter. */
public final class PipeModelBuilder {

    private static final Map<BiConsumer<Identifier, ModelInstance>, Set<Identifier>> RESTRICTORS = new WeakHashMap<>();
    private static final TextureSlot RESTRICTOR = TextureSlot.create("restrictor");
    private static final Material BLOCKED = new Material(GTPM.id("block/pipe/blocked/pipe_blocked"));

    private final ExtendedModelTemplateBuilder template = ExtendedModelTemplateBuilder.builder();
    private final TextureMapping textures = new TextureMapping();

    public PipeModelBuilder(Identifier parent) {
        template.parent(parent);
    }

    public void particle(Identifier texture) {
        textures.putForced(TextureSlot.PARTICLE, new Material(texture));
    }

    public void layer(@Nullable Direction endFace, float min, float max, float start, float finish,
                      float offset, int sideTint, int endTint, String sideKey, String endKey,
                      @Nullable Identifier side, @Nullable Identifier end, int sideLight, int endLight) {
        if (side == null && (endFace == null || end == null)) return;
        var sideSlot = TextureSlot.create(sideKey);
        var endSlot = TextureSlot.create(endKey);
        if (side != null) textures.putForced(sideSlot, new Material(side));
        if (end != null && endFace != null) textures.putForced(endSlot, new Material(end));
        boolean item = endFace == Direction.NORTH;
        boolean fullCube = offset == 0 && min <= 0 && max >= 16 && start <= 0 && finish >= 16;
        var from = new Vector3f(min, item ? min : start, item ? start : min);
        var to = new Vector3f(max, item ? max : finish, item ? finish : max);
        template.element(element -> {
            element.from(from.x - offset, from.y - offset, from.z - offset)
                    .to(to.x + offset, to.y + offset, to.z + offset);
            for (Direction direction : GTUtil.DIRECTIONS) {
                boolean axial = endFace != null && direction.getAxis() == endFace.getAxis();
                boolean cap = axial && !fullCube;
                if ((cap ? end : side) == null) continue;
                element.face(direction, face -> {
                    face.texture(cap ? endSlot : sideSlot).tintindex(cap ? endTint : sideTint);
                    if (offset != 0) applyUVs(face, direction, from, to);
                    int light = cap ? endLight : sideLight;
                    if (light != 0) face.lightEmission(light).ambientOcclusion(false);
                    float coord = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ?
                            (axial ? finish : max) : (axial ? start : min);
                    if (coord <= 0 || coord >= 16) face.cullface(direction);
                });
            }
        });
    }

    public Identifier generate(Identifier id, GTBlockstateProvider provider) {
        return template.build().create(id, textures, provider.modelOutput());
    }

    public static void generatePipe(GTBlockstateProvider provider, Identifier id, Identifier center,
                                    Identifier connection, float thickness) {
        var parts = new JsonObject();
        var restrictors = new JsonObject();
        parts.add(PipeModelLoader.PRIMARY_CENTER_KEY, Variant.CODEC.encodeStart(JsonOps.INSTANCE, new Variant(center)).getOrThrow());
        for (Direction dir : GTUtil.DIRECTIONS) {
            var oriented = BlockModelRotation.rotate(new Variant(connection),
                    dir == Direction.DOWN ? 0 : dir == Direction.UP ? 180 : 90,
                    dir.getAxis().isVertical() ? 0 : (int) dir.toYRot(), 0);
            parts.add(dir.getName(), Variant.CODEC.encodeStart(JsonOps.INSTANCE, oriented).getOrThrow());
            var restrictor = restrictor(provider.modelOutput(), dir, thickness);
            restrictors.add(dir.getName(), Variant.CODEC.encodeStart(JsonOps.INSTANCE, new Variant(restrictor)).getOrThrow());
        }
        var model = new JsonObject();
        model.addProperty("loader", PipeModelLoader.ID.toString());
        model.addProperty("parent", center.toString());
        model.add("parts", parts);
        model.add("restrictors", restrictors);
        provider.modelOutput().accept(id, () -> model);
    }

    private static Identifier restrictor(BiConsumer<Identifier, ModelInstance> output, Direction side, float thickness) {
        var id = GTPM.id("block/pipe/restrictor/" + side.getName() + "/thickness_" + thickness);
        if (!RESTRICTORS.computeIfAbsent(output, key -> new ObjectOpenHashSet<>()).add(id)) return id;
        float min = (16 - thickness) / 2;
        float max = 16 - min;
        var bounds = DirectionUtils.sideBounds(side, min, max);
        var coords = DirectionUtils.sideBounds(side, min - 0.003f, max + 0.003f);
        var from = coords.getFirst();
        var to = coords.getSecond();
        return ExtendedModelTemplateBuilder.builder().requiredTextureSlot(RESTRICTOR).element(element -> {
            element.from(from.x, from.y, from.z).to(to.x, to.y, to.z);
            for (Direction border : GTUtil.DIRECTIONS) {
                if (border.getAxis() != side.getAxis()) {
                    element.face(border, face -> {
                        face.texture(RESTRICTOR);
                        applyUVs(face, border, bounds.getFirst(), bounds.getSecond());
                    });
                }
            }
        }).build().create(id, new TextureMapping().put(RESTRICTOR, BLOCKED)
                .copyForced(RESTRICTOR, TextureSlot.PARTICLE), output);
    }

    // Only the geometry is expanded to prevent z-fighting. Transparency is sampled inside the original sprite.
    private static void applyUVs(FaceBuilder face, Direction direction, Vector3f from, Vector3f to) {
        var uv = FaceBakery.defaultFaceUV(from, to, direction);
        face.uvs(uv.minU(), uv.minV(), uv.maxU(), uv.maxV());
    }

    public static void clearRestrictorModelCache() {
        RESTRICTORS.clear();
    }
}
