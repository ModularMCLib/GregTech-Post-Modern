package com.modularmc.gtpm.client.gui.multiblock.export;

import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;

/** Keeps the last applied scan on the client thread, without retaining a world, widgets or rendered cells. */
@NullMarked
record RecentScanDraft(WeakReference<ClientLevel> level, StructureScan scan, PatternDefinition definition,
                       StructureRequest request) {

    private static @Nullable RecentScanDraft last;

    static @Nullable RecentScanDraft find(StructureScan scan) {
        if (last == null) return null;
        if (!last.level.refersTo(Minecraft.getInstance().level)) {
            last = null;
            return null;
        }
        return last.scan.equals(scan) ? last : null;
    }

    static void remember(StructureScan scan, DraftPreview draft) {
        if (draft.definition() == scan.definition()) {
            discard(scan);
        } else {
            last = new RecentScanDraft(new WeakReference<>(Minecraft.getInstance().level), scan, draft.definition(),
                    draft.request());
        }
    }

    static void discard(StructureScan scan) {
        if (find(scan) != null) last = null;
    }
}
