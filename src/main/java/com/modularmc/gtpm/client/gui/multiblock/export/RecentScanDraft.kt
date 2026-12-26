package com.modularmc.gtpm.client.gui.multiblock.export

import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel

import java.lang.ref.WeakReference

/** Keeps the last applied scan on the client thread, without retaining a world, widgets or rendered cells. */
@JvmRecord
internal data class RecentScanDraft(val level: WeakReference<ClientLevel>, val scan: StructureScan, val definition: PatternDefinition, val request: StructureRequest) {
	companion object {
		private var last: RecentScanDraft? = null

		fun find(scan: StructureScan): RecentScanDraft? {
			val current = last ?: return null
			if (!current.level.refersTo(Minecraft.getInstance().level)) {
				last = null
				return null
			}
			return if (current.scan == scan) last else null
		}

		fun remember(scan: StructureScan, draft: ResolvedDraft) {
			if (draft.definition === scan.definition) {
				discard(scan)
			} else {
				last = RecentScanDraft(
					WeakReference(Minecraft.getInstance().level ?: return),
					scan,
					draft.definition,
					draft.request,
				)
			}
		}

		fun discard(scan: StructureScan) {
			if (find(scan) != null) last = null
		}
	}
}
