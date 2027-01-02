package cz.darken.app.overlay

import cz.darken.app.model.DimLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-local runtime state. Preferences remain separate from the running overlay. */
internal object OverlayStateStore {
    data class State(
        val dimLevel: Int? = null,
        val stopGeneration: Long = 0,
        val activeTintSlot: String? = null,
        val followsSelectedTint: Boolean = true,
        val pendingStartId: Long? = null,
        val pendingTintSlot: String? = null,
        val pendingStopId: Long? = null,
    ) {
        val starting: Boolean get() = pendingStartId != null
        val isRunning: Boolean get() = starting || dimLevel != null || pendingStopId != null
        val wantsOverlayRunning: Boolean get() = starting || (dimLevel != null && pendingStopId == null)

        fun isWidgetActive(slot: String?): Boolean =
            dimLevel != null && if (slot == null) followsSelectedTint else activeTintSlot == slot

        fun shouldToggleWidgetOff(slot: String?): Boolean =
            if (starting) pendingTintSlot == slot else pendingStopId == null && isWidgetActive(slot)
    }

    private val mutableState = MutableStateFlow(State())
    val state = mutableState.asStateFlow()
    private var nextRequestId = 0L

    // All transitions are performed on the main thread by the launcher or service.
    fun starting(presetSlot: String? = null): Long {
        val requestId = ++nextRequestId
        mutableState.value = mutableState.value.copy(pendingStartId = requestId, pendingTintSlot = presetSlot)
        return requestId
    }

    /** Android may retry an intent after the original process died before handling it. */
    fun restoreStartIfIdle(requestId: Long, presetSlot: String?) {
        val previous = mutableState.value
        if (previous.isRunning || requestId <= nextRequestId) return
        nextRequestId = requestId
        mutableState.value = previous.copy(pendingStartId = requestId, pendingTintSlot = presetSlot)
    }

    fun isCurrentStart(requestId: Long?, stopGeneration: Long): Boolean {
        val current = mutableState.value
        return current.stopGeneration == stopGeneration && current.pendingStartId == requestId &&
            (requestId != null || current.pendingStopId == null)
    }

    fun cancelStart(requestId: Long) {
        val previous = mutableState.value
        if (previous.pendingStartId == requestId) {
            mutableState.value = previous.copy(pendingStartId = null, pendingTintSlot = null)
        }
    }

    fun active(
        level: Int,
        presetSlot: String? = null,
        followsSelectedTint: Boolean = true,
        completedStartId: Long? = null,
    ) {
        val previous = mutableState.value
        val completeStart = completedStartId != null && previous.pendingStartId == completedStartId
        mutableState.value = previous.copy(
            pendingStartId = if (completeStart) null else previous.pendingStartId,
            pendingTintSlot = if (completeStart) null else previous.pendingTintSlot,
            dimLevel = DimLevel.clamp(level),
            activeTintSlot = presetSlot,
            followsSelectedTint = followsSelectedTint,
        )
    }

    fun requestStop(): Long {
        val requestId = ++nextRequestId
        mutableState.value = mutableState.value.copy(
            pendingStopId = requestId, pendingStartId = null, pendingTintSlot = null,
        )
        return requestId
    }

    fun cancelStop(requestId: Long, previous: State) {
        val current = mutableState.value
        if (current.pendingStopId == requestId && current.pendingStartId == null) {
            mutableState.value = previous
        }
    }

    fun stopped(throughRequestId: Long? = null) {
        val previous = mutableState.value
        val laterStart = previous.pendingStartId?.takeIf { throughRequestId != null && it > throughRequestId }
        val laterStop = previous.pendingStopId?.takeIf { throughRequestId != null && it > throughRequestId }
        mutableState.value = State(
            stopGeneration = previous.stopGeneration + 1,
            pendingStartId = laterStart,
            pendingTintSlot = if (laterStart != null) previous.pendingTintSlot else null,
            pendingStopId = laterStop,
        )
    }
}
