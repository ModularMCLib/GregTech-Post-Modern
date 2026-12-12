package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.RelativeOffset;
import com.modularmc.gtpm.api.multiblock.StructureDir;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternAxes;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrientation;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.common.item.behavior.StructureExporterBehavior.Selection;
import com.modularmc.gtpm.data.pattern.StructurePatternKey;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import it.unimi.dsi.fastutil.chars.Char2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2CharOpenHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** A client-thread snapshot of loaded block states. Inventories and block entity data never enter the pattern. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.scan",
               value = {
                       @Variant(id = "dimension",
                                source = "Select both corners in the current dimension.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请在当前维度选择两个角点。")),
                       @Variant(id = "unloaded",
                                source = "Move closer. Some chunks in the selection are not loaded.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "部分选区尚未加载，请靠近后重试。")),
                       @Variant(id = "limit",
                                source = "Select at most %s cells, up to %s along each axis.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "最多选取 %s 格，单边不超过 %s 格。")),
                       @Variant(id = "missing",
                                source = "Include a multiblock controller in the selection.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选区内需要一台多方块主机。")),
                       @Variant(id = "multiple",
                                source = "Several controllers found. Right-click the intended controller, then select Scan.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "找到多台主机。右键目标主机后切换到选区扫描。")),
                       @Variant(id = "states",
                                source = "Too many different block states. Select a smaller area.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块状态种类过多，请缩小选区。")),
               })
record StructureScan(MultiblockMachineDefinition owner, BlockPos origin, PatternDefinition definition,
                     Direction front, Direction up, int blocks) {

    static final int MAX_CELLS = 65536;
    private static final int MAX_SIDE = 128;
    private static final String TOKENS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final StructureDir AXES = new StructureDir(RelativeDirection.LEFT, RelativeDirection.UP,
            RelativeDirection.FRONT);

    static StructureScan capture(Level level, Selection selection) {
        BlockPos a = selection.first();
        BlockPos b = selection.second();
        if (a == null || b == null || !level.dimension().location().equals(selection.dimension())) {
            throw invalid("dimension");
        }
        BlockPos min = BlockPos.min(a, b);
        BlockPos max = BlockPos.max(a, b);
        if (!level.isInWorldBounds(min) || !level.isInWorldBounds(max)) throw invalid("unloaded");
        var size = max.subtract(min).offset(1, 1, 1);
        if (size.getX() > MAX_SIDE || size.getY() > MAX_SIDE || size.getZ() > MAX_SIDE ||
                size.getX() * size.getY() * size.getZ() > MAX_CELLS)
            throw invalid("limit", MAX_CELLS, MAX_SIDE);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                if (!level.hasChunk(x, z)) throw invalid("unloaded");
            }
        }
        var machine = controller(level, min, max, selection.controller());
        var owner = machine.getDefinition();
        var origin = machine.getBlockPos().immutable();
        var front = machine.hasFrontFacing() ? machine.getFrontFacing() : Direction.SOUTH;
        var up = machine.getUpwardsFacing();
        var width = new RelativeOffset(1, 0, 0, AXES, front, up, false).toBlockPos();
        var height = new RelativeOffset(0, 1, 0, AXES, front, up, false).toBlockPos();
        var depth = new RelativeOffset(0, 0, 1, AXES, front, up, false).toBlockPos();

        // Project both corners into the same local basis the matcher uses, including vertical controllers.
        var p = project(min.subtract(origin), width, height, depth);
        var q = project(max.subtract(origin), width, height, depth);
        var start = BlockPos.min(p, q);
        var end = BlockPos.max(p, q);
        var symbols = new Reference2CharOpenHashMap<BlockState>();
        var predicates = new Char2ObjectLinkedOpenHashMap<PatternPredicateDefinition>();
        var slices = new ObjectArrayList<ObjectList<String>>();
        int blocks = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int z = start.getZ(); z <= end.getZ(); z++) {
            var rows = new ObjectArrayList<String>();
            for (int y = start.getY(); y <= end.getY(); y++) {
                var row = new StringBuilder(end.getX() - start.getX() + 1);
                for (int x = start.getX(); x <= end.getX(); x++) {
                    pos.set(origin.getX() + width.getX() * x + height.getX() * y + depth.getX() * z,
                            origin.getY() + width.getY() * x + height.getY() * y + depth.getY() * z,
                            origin.getZ() + width.getZ() * x + height.getZ() * y + depth.getZ() * z);
                    var state = level.getBlockState(pos);
                    if (state.isAir()) {
                        row.append('#');
                    } else if (pos.equals(origin)) {
                        row.append('~');
                        blocks++;
                    } else {
                        char token = symbols.getChar(state);
                        if (token == 0) {
                            token = symbol(symbols.size());
                            symbols.put(state, token);
                            predicates.put(token, predicate(state));
                        }
                        row.append(token);
                        blocks++;
                    }
                }
                rows.add(row.toString());
            }
            slices.add(rows);
        }
        var pattern = new PatternDefinition(StructurePatternKey.main(owner.getId()), PatternAxes.defaults(),
                new PatternOrientation(owner.isAllowFlip(), owner.isAllowExtendedFacing()),
                PatternOrigin.Companion.controller(), Object2ObjectMaps.emptyMap(), Object2ObjectMaps.emptyMap(),
                predicates, new PatternNode.Fixed(slices), ObjectList.of());
        return new StructureScan(owner, origin, pattern, front, up, blocks);
    }

    private static MultiblockControllerMachine controller(Level level, BlockPos min, BlockPos max,
                                                          @Nullable BlockPos marked) {
        if (marked != null && AABB.encapsulatingFullBlocks(min, max).contains(marked.getCenter()) &&
                MetaMachine.getMachine(level, marked) instanceof MultiblockControllerMachine explicit)
            return explicit;
        MultiblockControllerMachine selected = null;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockState(pos).getBlock() instanceof MetaMachineBlock &&
                    MetaMachine.getMachine(level, pos) instanceof MultiblockControllerMachine candidate) {
                if (selected != null) throw invalid("multiple");
                selected = candidate;
            }
        }
        if (selected == null) throw invalid("missing");
        return selected;
    }

    private static BlockPos project(BlockPos v, BlockPos x, BlockPos y, BlockPos z) {
        return new BlockPos(dot(v, x), dot(v, y), dot(v, z));
    }

    private static int dot(BlockPos a, BlockPos b) {
        return a.getX() * b.getX() + a.getY() * b.getY() + a.getZ() * b.getZ();
    }

    private static char symbol(int index) {
        if (index < TOKENS.length()) return TOKENS.charAt(index);
        // Additional BMP letters remain single UTF-16 tokens and cannot collide with the built-in symbols.
        int code = 0x4e00 + index - TOKENS.length();
        if (code > 0x9fff) throw invalid("states");
        return (char) code;
    }

    private static PatternPredicateDefinition predicate(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (state.getProperties().isEmpty()) {
            return new PatternPredicateDefinition("gtpm:block", "", Object2ObjectMaps.singleton("ids", id),
                    ObjectList.of());
        }
        var props = new Object2ObjectLinkedOpenHashMap<String, String>();
        for (var property : state.getProperties()) props.put(property.getName(), propertyName(state, property));
        var data = new Object2ObjectLinkedOpenHashMap<String, Object>();
        data.put("block", id);
        data.put("properties", props);
        return new PatternPredicateDefinition("gtpm:block_state", "", data, ObjectList.of());
    }

    private static <T extends Comparable<T>> String propertyName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static IllegalArgumentException invalid(String key, Object... args) {
        return new IllegalArgumentException(Component.translatable("gtpm.multiblock.scan." + key, args).getString());
    }
}
