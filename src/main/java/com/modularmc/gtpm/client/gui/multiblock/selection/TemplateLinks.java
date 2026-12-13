package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayout;

import net.minecraft.core.BlockPos;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongMaps;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

import java.util.function.IntFunction;

/** Instances of the same editable character in a preview, including rotated chain segments. */
@NullMarked
public final class TemplateLinks {

    public static final TemplateLinks EMPTY = new TemplateLinks(Long2LongMaps.EMPTY_MAP);

    private final Long2LongMap next;

    private TemplateLinks(Long2LongMap next) {
        this.next = next;
    }

    /** Index once per resolved draft. Ordinary scans have no shared cells. */
    public static TemplateLinks of(PatternLayout layout, IntFunction<BlockPos> relativePosition) {
        if (layout.getRepeats().isEmpty() && layout.getModules().isEmpty()) return EMPTY;
        var cells = layout.getPackedCells();
        var declarations = new Object2ObjectOpenHashMap<String, Long2LongOpenHashMap>();
        var paths = new Object2ObjectOpenHashMap<String, Long2LongOpenHashMap>();
        var next = new Long2LongOpenHashMap();
        for (int i = 0; i < cells.size(); i++) {
            String path = cells.declarationPath(i);
            var heads = paths.get(path);
            if (heads == null) {
                // The same fragment can be mounted through several slots. Match the palette editor's scope.
                int at = path.lastIndexOf("/fragment:");
                String key = at < 0 ? path : path.substring(at);
                heads = declarations.computeIfAbsent(key, ignored -> new Long2LongOpenHashMap());
                paths.put(path, heads);
            }
            long key = cells.templatePosition(i);
            long pos = PreviewSelection.scenePosition(relativePosition.apply(i));
            long first = heads.getOrDefault(key, pos);
            if (first == pos) {
                heads.put(key, pos);
                continue;
            }
            // Insert after the first instance. Unique cells never enter the retained index.
            next.put(pos, next.getOrDefault(first, first));
            next.put(first, pos);
        }
        return next.isEmpty() ? EMPTY : new TemplateLinks(next);
    }

    /** Each selected instance owns the gap up to the next selected one, so groups need no deduplication. */
    public LongList related(LongSet selected) {
        if (next.isEmpty() || selected.isEmpty()) return LongList.of();
        var linked = new LongArrayList();
        var iterator = selected.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.nextLong();
            long other = next.getOrDefault(pos, pos);
            while (!selected.contains(other)) {
                linked.add(other);
                other = next.get(other);
            }
        }
        return linked;
    }
}
