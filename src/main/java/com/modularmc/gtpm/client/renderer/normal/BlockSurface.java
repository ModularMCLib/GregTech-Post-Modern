package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.ActiveBlock;
import com.modularmc.gtpm.api.block.MaterialBlock;
import com.modularmc.gtpm.api.block.MaterialPipeBlock;
import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.client.util.ModelEventHelper;
import com.modularmc.gtpm.common.block.BatteryBlock;
import com.modularmc.gtpm.common.block.CableBlock;
import com.modularmc.gtpm.common.block.CoilBlock;
import com.modularmc.gtpm.common.block.DuctPipeBlock;
import com.modularmc.gtpm.common.block.LampBlock;
import com.modularmc.gtpm.common.data.GTBlocks;
import com.modularmc.gtpm.utils.TagUtil;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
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
    private static volatile Set<ResourceLocation> storageLayers = Set.of();

    private record Surfaces(Reference2IntMap<Block> bound, Reference2IntMap<Block> fallback) {}

    private BlockSurface() {}

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        surfaces = resolve();
        // 从实际模型取染色层，图标集继承与资源包替换均已在此时解析完毕。
        var layers = new ObjectOpenHashSet<ResourceLocation>();
        var seen = new ReferenceOpenHashSet<BakedModel>();
        var shaper = event.getModelManager().getBlockModelShaper();
        var random = RandomSource.create(0);
        for (var block : surfaces.bound.keySet()) {
            if (!(block instanceof MaterialBlock storage) || storage.tagPrefix != TagPrefix.block ||
                    !storage.material.getSurface().metallic())
                continue;
            var state = block.defaultBlockState();
            var model = shaper.getBlockModel(state);
            if (!(model instanceof CompositeModel.Baked) || !seen.add(model)) continue;
            for (var face : Direction.values()) {
                for (var quad : model.getQuads(state, face, random, ModelData.EMPTY, null)) {
                    if (quad.isTinted()) layers.add(quad.getSprite().contents().name());
                }
            }
        }
        storageLayers = layers;
    }

    /** 只有储存块的灰度染色层才允许把透明度当作两种金属色的混合权重。 */
    public static boolean isStorageLayer(ResourceLocation sprite) {
        return storageLayers.contains(sprite);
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
