package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.ActiveBlock;
import com.modularmc.gtpm.api.block.MaterialBlock;
import com.modularmc.gtpm.api.block.MaterialPipeBlock;
import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.client.model.ctm.CTMBakedModel;
import com.modularmc.gtpm.client.model.pipe.BakedPipeModel;
import com.modularmc.gtpm.client.util.ModelEventHelper;
import com.modularmc.gtpm.common.block.BatteryBlock;
import com.modularmc.gtpm.common.block.CableBlock;
import com.modularmc.gtpm.common.block.CoilBlock;
import com.modularmc.gtpm.common.block.DuctPipeBlock;
import com.modularmc.gtpm.common.block.LampBlock;
import com.modularmc.gtpm.common.data.GTBlocks;
import com.modularmc.gtpm.utils.TagUtil;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.CompositeModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Set;

import static com.modularmc.gtpm.api.data.chemical.material.properties.SurfaceProperty.*;

/** 在模型或标签更新时解析表面。区段编译线程只读已发布的方块材质。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class BlockSurface {

    private static final int INSULATION = POLYMER.pack4Bit();
    private static volatile Surfaces surfaces = new Surfaces(new Reference2IntOpenHashMap<>(),
            new Reference2IntOpenHashMap<>());
    private static volatile MetalTextures textures = new MetalTextures(Set.of(), Set.of());

    private record Surfaces(Reference2IntMap<Block> bound, Reference2IntMap<Block> fallback) {}

    private record MetalTextures(Set<ResourceLocation> panels, Set<ResourceLocation> storage) {}

    private BlockSurface() {}

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        surfaces = resolve();
        // 此事件先于 BlockModelShaper.replaceCache，必须使用本轮烘焙的模型表。
        var panels = new ObjectOpenHashSet<ResourceLocation>();
        var layers = new ObjectOpenHashSet<ResourceLocation>();
        var panelModels = new ReferenceOpenHashSet<BakedModel>();
        var storageModels = new ReferenceOpenHashSet<BakedModel>();
        var random = RandomSource.create(0);
        var faces = Direction.values();
        for (var block : BuiltInRegistries.BLOCK) {
            if (block instanceof MetaMachineBlock) continue;
            int material = surfaces.bound.getOrDefault(block, surfaces.fallback.getInt(block));
            if ((material & 8) == 0) continue;
            boolean storage = block instanceof MaterialBlock b && b.tagPrefix == TagPrefix.block;
            var state = block.defaultBlockState();
            var model = event.getModels().get(BlockModelShaper.stateToModelLocation(state));
            if (model instanceof CTMBakedModel<?> ctm) model = ctm.getParent();
            // 管道的物品形态同时包含中心和连接段，不需要读取世界或方块实体。
            boolean pipe = model instanceof BakedPipeModel;
            if (!(model instanceof CompositeModel.Baked || model instanceof SimpleBakedModel || pipe)) continue;
            if (!(storage ? storageModels : panelModels).add(model)) continue;
            for (int i = 0; i <= faces.length; i++) {
                var face = i == faces.length ? null : faces[i];
                for (var quad : model.getQuads(pipe ? null : state, face, random, ModelData.EMPTY, null)) {
                    if ((packed(state, quad.getTintIndex(), quad.getSprite()) & 8) == 0) continue;
                    var sprite = quad.getSprite().contents().name();
                    // 机壳也可能染色，只有储存块的染色面把 alpha 用作副色权重。
                    var target = storage && quad.isTinted() ? layers : panels;
                    target.add(sprite);
                    var connected = ModelEventHelper.CTM_SPRITE_CACHE.get(sprite);
                    if (connected != null) target.add(connected.contents().name());
                }
            }
        }
        textures = new MetalTextures(panels, layers);
    }

    /** 只有储存块的灰度染色层才允许把透明度当作两种金属色的混合权重。 */
    public static boolean isStorageLayer(ResourceLocation sprite) {
        return textures.storage.contains(sprite);
    }

    /** 只给有贴图声明或由烘焙模型确认的金属准备底色校正。 */
    public static boolean isMetalTexture(ResourceLocation sprite) {
        var fixed = ModelEventHelper.textureSurface(sprite);
        if (fixed != null) return fixed.metallic();
        var current = textures;
        return current.panels.contains(sprite) || current.storage.contains(sprite);
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) return;
        var next = resolve();
        if (next.equals(surfaces)) return;
        surfaces = next;
        NormalAtlas.rebuildTerrain();
    }

    private static Surfaces resolve() {
        var bound = new Reference2IntOpenHashMap<Block>();
        var fallback = new Reference2IntOpenHashMap<Block>();
        int metal = METAL.pack4Bit();
        fallback.defaultReturnValue(STONE.pack4Bit());
        GTBlocks.MATERIALS_TO_CASINGS.forEach(
                (material, casing) -> bound.put(casing.get(), material.getSurface().pack4Bit()));
        for (var block : BuiltInRegistries.BLOCK) {
            if (block instanceof MaterialBlock storage) {
                boolean solid = storage.tagPrefix == TagPrefix.block || storage.tagPrefix == TagPrefix.frameGt;
                bound.put(block, (solid ? storage.material.getSurface() : STONE).pack4Bit());
            } else if (block instanceof MaterialPipeBlock<?, ?, ?> pipe) {
                bound.put(block, pipe.material.getSurface().pack4Bit());
            } else if (block instanceof CoilBlock coil) {
                bound.put(block, coil.coilType.getMaterial().getSurface().pack4Bit());
            } else if (block instanceof TransparentBlock || block instanceof LampBlock) {
                fallback.put(block, GLASS.pack4Bit());
            } else if (isMetalCasing(block)) {
                fallback.put(block, metal);
            }
        }

        // 数据包只为没有材料绑定的特例补充表面，不改变自动生成的材料块。
        PRESETS.forEach((name, surface) -> {
            var tag = TagUtil.createModBlockTag("surface/" + name);
            BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach(b -> bound.putIfAbsent(b.value(), surface.pack4Bit()));
        });

        for (var casings : List.of(GTBlocks.MACHINE_CASINGS, GTBlocks.HERMETIC_CASINGS, GTBlocks.COMPUTER_CASINGS,
                GTBlocks.COMPUTER_HEAT_VENTS)) {
            casings.values().forEach(block -> fallback.put(block, metal));
        }
        GTBlocks.METAL_SHEETS.values().forEach(entry -> fallback.put(entry.get(), metal));
        GTBlocks.LARGE_METAL_SHEETS.values().forEach(entry -> fallback.put(entry.get(), metal));
        for (var tag : List.of(Tags.Blocks.GLASS_BLOCKS, Tags.Blocks.GLASS_PANES)) {
            BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach(b -> fallback.put(b.value(), GLASS.pack4Bit()));
        }
        for (var tag : List.of(BlockTags.LOGS, BlockTags.PLANKS, BlockTags.WOODEN_BUTTONS, BlockTags.WOODEN_DOORS,
                BlockTags.WOODEN_FENCES, BlockTags.WOODEN_PRESSURE_PLATES, BlockTags.WOODEN_SLABS,
                BlockTags.WOODEN_STAIRS, BlockTags.WOODEN_TRAPDOORS, BlockTags.ALL_SIGNS)) {
            BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach(b -> fallback.put(b.value(), WOOD.pack4Bit()));
        }
        for (var block : BuiltInRegistries.BLOCK) {
            if (block instanceof MetaMachineBlock machine) {
                var casing = machine.definition.getAppearance().get().getBlock();
                fallback.put(block, bound.getOrDefault(casing, fallback.getOrDefault(casing, metal)));
            }
        }
        return new Surfaces(bound, fallback);
    }

    private static boolean isMetalCasing(Block block) {
        return block instanceof ActiveBlock || block instanceof BatteryBlock || block instanceof DuctPipeBlock;
    }

    /** 线缆按染色索引区分绝缘层，固定贴图按实际面解析，共享贴图服从材料绑定。 */
    public static int packed(BlockState state, int tintIndex, TextureAtlasSprite sprite) {
        var block = state.getBlock();
        if (block instanceof CableBlock cable && cable.pipeType.isCable() && (tintIndex == 0 || tintIndex == 2)) {
            return INSULATION;
        }
        var current = surfaces;
        int bound = current.bound.getInt(block);
        if (bound != 0) return bound;
        var fixed = ModelEventHelper.textureSurface(sprite.contents().name());
        return fixed == null ? current.fallback.getInt(block) : fixed.pack4Bit();
    }
}
