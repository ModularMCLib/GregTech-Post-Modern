package com.modularmc.gtpm.client.model;

import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.client.model.ctm.CTMBakedModel;
import com.modularmc.gtpm.client.model.ctm.CTMMeshBuilder;
import com.modularmc.gtpm.client.model.machine.IControllerModelRenderer;
import com.modularmc.gtpm.client.util.FacadeBlockAndTintGetter;
import com.modularmc.gtpm.core.util.extensions.BakedQuadExt;

import com.modularmc.mmclutils.client.model.ModelUtils;
import com.modularmc.mmclutils.client.model.MutableQuadView;
import com.modularmc.mmclutils.client.model.QuadUtils;
import com.modularmc.mmclutils.client.model.QuadUtils.Face;
import com.modularmc.mmclutils.client.model.QuadView;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** A formed part's resolved casing and controller faces. No controller is retained by the worker. */
public record TextureOverrideModel(Map<String, TextureAtlasSprite> sprites, Set<String> replaced, List<Face> faces) {

    public static TextureOverrideModel capture(Map<String, TextureAtlasSprite> overrides, Set<String> replaceable,
                                               List<IControllerModelRenderer> renderers, MultiblockControllerMachine controller,
                                               IMultiPart part, BlockAndTintGetter level, BlockPos pos,
                                               Map<Direction, BlockState> casings, RandomSource random) {
        for (var renderer : renderers) {
            var faces = renderer.renderPartModel(controller, part, level, random);
            if (!faces.isEmpty()) return new TextureOverrideModel(Map.of(), Set.copyOf(replaceable), List.copyOf(faces));
        }
        var faces = new ObjectArrayList<Face>();
        var sprites = new Object2ObjectOpenHashMap<String, TextureAtlasSprite>();
        overrides.forEach((key, sprite) -> {
            if (replaceable.contains(key)) sprites.put(key, sprite);
            else if (key.equals("all")) {
                for (String slot : List.of("bottom", "top", "side")) sprites.put(slot, sprite);
            } else if (key.equals("side") || key.equals("top") || key.equals("bottom")) {
                sprites.putIfAbsent("all", sprite);
            }
        });
        if (!sprites.isEmpty()) {
            casings.forEach((side, casing) -> {
                var model = ModelUtils.block(casing);
                if (model instanceof CTMBakedModel<?> wrapped) model = wrapped.getParent();
                var view = new FacadeBlockAndTintGetter(level, pos, casing, null);
                for (var face : ModelUtils.quads(model, view, pos, casing, random)) {
                    if (face.cullFace() == side) faces.add(face);
                }
            });
        }
        return new TextureOverrideModel(Map.copyOf(sprites), Set.copyOf(sprites.keySet()), List.copyOf(faces));
    }

    /** Return null when the corresponding casing face replaces this part of the base model. */
    public @Nullable Face replace(Face face) {
        var key = BakedQuadExt.of(face.quad()).gtpm$getTextureKey();
        if (key == null) return face;
        if (key.startsWith("#")) key = key.substring(1);
        if (replaced.contains(key)) {
            for (var replacement : faces) {
                if (replacement.cullFace() == face.cullFace()) return null;
            }
        }
        var sprite = sprites.get(key);
        if (sprite == null) return face;
        var copy = new MutableQuadView(QuadView.of(face.quad(), face.cullFace()));
        QuadUtils.replace(copy, CTMMeshBuilder.withSprite(copy.material(), sprite));
        return new Face(copy.bake(), face.cullFace());
    }

    public int materialFlags() {
        int flags = 0;
        for (var face : faces) flags |= face.quad().materialInfo().flags();
        for (var sprite : sprites.values()) {
            if (sprite.transparency().hasTranslucent()) flags |= BakedQuad.FLAG_TRANSLUCENT;
            if (sprite.contents().isAnimated()) flags |= BakedQuad.FLAG_ANIMATED;
        }
        return flags;
    }
}
