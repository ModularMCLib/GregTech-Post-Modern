package com.modularmc.gtpm.api.multiblock.pattern.match

import com.modularmc.gtpm.api.multiblock.MultiblockState

import java.util.concurrent.Executor

/** A private candidate state is published only after all work and controller-specific checks have completed. */
class PatternCheckSession internal constructor(val state: MultiblockState, private val work: PatternWork<Boolean>, private val original: MultiblockState) : AutoCloseable {
	private val initialFacts = original.facts
	private val initialCache = original.matchCache
	private val version = original.changeVersion
	private val controller = state.lastController
	private val blockState = controller?.blockState
	private val front = controller?.frontFacing
	private val up = controller?.upwardsFacing

	fun advance(executor: Executor): Boolean = work.advance(executor)

	/** Yields between cells as well as during detached computation. Only used for queued construction. */
	internal fun advanceUntil(executor: Executor, deadlineNanos: Long): Boolean = work.advance(executor, deadlineNanos)

	/** Drives a new explicit check inline; it does not wait for or reuse an automatic task. */
	fun finish(): Boolean = work.finish()
	fun matched(): Boolean = work.result()
	fun isSourceCurrent(): Boolean {
		if (original.changeVersion != version || original.facts !== initialFacts || original.matchCache !== initialCache) return false
		controller?.let {
			if (it.level !== state.world || it.blockPos != state.controllerPos || it.blockState !== blockState) return false
			if (it.frontFacing != front || it.upwardsFacing != up) return false
		}
		return state.isMatchCurrent
	}

	override fun close() {
		work.cancel()
		state.closeReadTracking()
	}
}
