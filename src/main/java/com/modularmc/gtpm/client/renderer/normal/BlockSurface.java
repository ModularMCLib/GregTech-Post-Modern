package com.modularmc.gtpm.client.renderer.normal;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.MaterialBlock;
import com.modularmc.gtpm.api.block.MaterialPipeBlock;
import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.data.chemical.material.properties.SurfaceProperty;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.common.block.CableBlock;
import com.modularmc.gtpm.common.block.CoilBlock;
import com.modularmc.gtpm.common.block.LampBlock;
import com.modularmc.gtpm.common.data.GTBlocks;
import com.modularmc.gtpm.core.mixins.BlockPropertiesAccessor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.Tags;

import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import org.jspecify.annotations.NullMarked;

/** 区段编译时从方块对应材料或通用物理属性取表面参数，不再维护硬编码方块例外表。 */
@NullMarked
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public final class BlockSurface {

    private static final int GLASS = SurfaceProperty.GLASS.pack4Bit();
    private static final int POLYMER = SurfaceProperty.POLYMER.pack4Bit();
    private static final int METAL = SurfaceProperty.METAL.pack4Bit();
    private static final int WOOD = SurfaceProperty.WOOD.pack4Bit();
    private static final int STONE = SurfaceProperty.STONE.pack4Bit();
    private static volatile Reference2IntMap<Block> materialSurfaces = new Reference2IntOpenHashMap<>();

    private BlockSurface() {}

    /** 每次模型重载后缓存所有与 Material 绑定的方块表面，避免在区段编译线程反复解析。 */
    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        var resolved = new Reference2IntOpenHashMap<Block>();
        GTBlocks.MATERIALS_TO_CASINGS.forEach(
                (material, casing) -> resolved.put(casing.get(), material.getSurface().pack4Bit()));
        for (var block : BuiltInRegistries.BLOCK) {
            if (resolved.containsKey(block)) continue;
            if (block instanceof MaterialBlock storage) {
                boolean solid = storage.tagPrefix == TagPrefix.block || storage.tagPrefix == TagPrefix.frameGt;
                resolved.put(block, solid ? storage.material.getSurface().pack4Bit() : STONE);
            } else if (block instanceof MaterialPipeBlock<?, ?, ?> pipe) {
                resolved.put(block, pipe.material.getSurface().pack4Bit());
            } else if (block instanceof CoilBlock coil) {
                resolved.put(block, coil.coilType.getMaterial().getSurface().pack4Bit());
            }
        }
        materialSurfaces = resolved;
    }

    /** 返回两条地形路径共用的四位材质值。线缆按 tintIndex 区分绝缘外皮与金属导体。 */
    public static int packed(BlockState state, int tintIndex) {
        var block = state.getBlock();
        if (block instanceof CableBlock cable && cable.pipeType.isCable() && (tintIndex == 0 || tintIndex == 2)) {
            return POLYMER;
        }
        int known = materialSurfaces.getInt(block);
        if (known != 0) return known;
        if (block instanceof TransparentBlock || block instanceof LampBlock ||
                state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES)) {
            return GLASS;
        }
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) {
            return WOOD;
        }
        var sound = ((BlockPropertiesAccessor) block.properties()).getSoundType();
        if (sound == SoundType.GLASS) return GLASS;
        if (sound == SoundType.WOOD || sound == SoundType.HANGING_SIGN) return WOOD;
        if (sound == SoundType.METAL || sound == SoundType.COPPER || sound == SoundType.NETHERITE_BLOCK) return METAL;
        return block instanceof MetaMachineBlock ? METAL : STONE;
    }
}
