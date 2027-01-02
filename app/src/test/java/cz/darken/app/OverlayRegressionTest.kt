package cz.darken.app

import cz.darken.app.model.DimLevel
import cz.darken.app.model.OverlayTint
import cz.darken.app.model.TintPreset
import cz.darken.app.overlay.OverlayStateStore
import cz.darken.app.ui.normalizeHexDigits
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class OverlayRegressionTest {
    @Before fun reset() { OverlayStateStore.stopped() }

    @Test fun pendingStartIsRunningBeforeWindowExists() {
        OverlayStateStore.starting()
        assertTrue(OverlayStateStore.state.value.isRunning)
        assertNull(OverlayStateStore.state.value.dimLevel)
    }

    @Test fun stopDuringStartupClearsPendingState() {
        val generation = OverlayStateStore.state.value.stopGeneration
        OverlayStateStore.starting()
        OverlayStateStore.stopped()
        assertFalse(OverlayStateStore.state.value.isRunning)
        assertEquals(generation + 1, OverlayStateStore.state.value.stopGeneration)
    }

    @Test fun stopAndRestartKeepsStopHistoryForScreenObservers() {
        OverlayStateStore.active(40)
        OverlayStateStore.stopped()
        val generation = OverlayStateStore.state.value.stopGeneration
        val request = OverlayStateStore.starting()
        OverlayStateStore.active(65, completedStartId = request)
        assertEquals(65, OverlayStateStore.state.value.dimLevel)
        assertEquals(generation, OverlayStateStore.state.value.stopGeneration)
        assertFalse(OverlayStateStore.state.value.starting)
    }

    @Test fun externalLevelsStayWithinSupportedRange() {
        OverlayStateStore.active(-1)
        assertEquals(DimLevel.MIN, OverlayStateStore.state.value.dimLevel)
        OverlayStateStore.active(120)
        assertEquals(DimLevel.MAX, OverlayStateStore.state.value.dimLevel)
    }

    @Test fun numberedWidgetsHighlightOnlyTheRenderedPreset() {
        for (slot in OverlayTint.presetSlots) {
            val request = OverlayStateStore.starting(slot)
            OverlayStateStore.active(40, slot, followsSelectedTint = false, completedStartId = request)
            val state = OverlayStateStore.state.value
            assertFalse(state.isWidgetActive(null))
            for (candidate in OverlayTint.presetSlots) {
                assertEquals(candidate == slot, state.isWidgetActive(candidate))
                assertEquals(candidate == slot, state.shouldToggleWidgetOff(candidate))
            }
            assertFalse(state.shouldToggleWidgetOff(null))
            assertTrue(state.wantsOverlayRunning)
        }
    }

    @Test fun genericStartAndLivePresetChangeHighlightCorrespondingNumber() {
        val request = OverlayStateStore.starting()
        OverlayStateStore.active(30, OverlayTint.PRESET_BURGUNDY, completedStartId = request)
        var state = OverlayStateStore.state.value
        assertTrue(state.isWidgetActive(null))
        assertTrue(state.isWidgetActive(OverlayTint.PRESET_BURGUNDY))
        assertFalse(state.isWidgetActive(OverlayTint.PRESET_GRAY))
        OverlayStateStore.active(30, OverlayTint.PRESET_GRAPHITE)
        state = OverlayStateStore.state.value
        assertTrue(state.isWidgetActive(null))
        assertTrue(state.isWidgetActive(OverlayTint.PRESET_GRAPHITE))
        assertFalse(state.isWidgetActive(OverlayTint.PRESET_BURGUNDY))
        OverlayStateStore.stopped()
        assertFalse(OverlayStateStore.state.value.isWidgetActive(null))
        assertTrue(OverlayTint.presetSlots.none(OverlayStateStore.state.value::isWidgetActive))
    }

    @Test fun pendingSwitchDoesNotHighlightUnrenderedPreset() {
        OverlayStateStore.active(40, OverlayTint.PRESET_GRAY)
        val request = OverlayStateStore.starting(OverlayTint.PRESET_BURGUNDY)
        OverlayStateStore.active(42, OverlayTint.PRESET_GRAY)
        val state = OverlayStateStore.state.value
        assertTrue(state.starting)
        assertTrue(state.isWidgetActive(OverlayTint.PRESET_GRAY))
        assertFalse(state.isWidgetActive(OverlayTint.PRESET_BURGUNDY))
        assertTrue(state.shouldToggleWidgetOff(OverlayTint.PRESET_BURGUNDY))
        assertFalse(state.shouldToggleWidgetOff(OverlayTint.PRESET_GRAY))
        OverlayStateStore.active(42, OverlayTint.PRESET_BURGUNDY, followsSelectedTint = false, completedStartId = request)
        assertFalse(OverlayStateStore.state.value.starting)
        assertTrue(OverlayStateStore.state.value.isWidgetActive(OverlayTint.PRESET_BURGUNDY))
    }

    @Test fun newestStartWinsAndOlderCompletionCannotClearIt() {
        val generation = OverlayStateStore.state.value.stopGeneration
        val first = OverlayStateStore.starting(OverlayTint.PRESET_GRAY)
        val second = OverlayStateStore.starting(OverlayTint.PRESET_BURGUNDY)
        assertFalse(OverlayStateStore.isCurrentStart(first, generation))
        assertTrue(OverlayStateStore.isCurrentStart(second, generation))
        OverlayStateStore.active(40, OverlayTint.PRESET_GRAY, completedStartId = first)
        assertEquals(second, OverlayStateStore.state.value.pendingStartId)
        OverlayStateStore.active(40, OverlayTint.PRESET_BURGUNDY, false, second)
        assertFalse(OverlayStateStore.state.value.starting)
    }

    @Test fun stopThenNewStartPreservesOnlyTheNewStart() {
        val oldGeneration = OverlayStateStore.state.value.stopGeneration
        val first = OverlayStateStore.starting(OverlayTint.PRESET_GRAY)
        val stop = OverlayStateStore.requestStop()
        assertFalse(OverlayStateStore.state.value.wantsOverlayRunning)
        assertFalse(OverlayStateStore.isCurrentStart(first, oldGeneration))
        val second = OverlayStateStore.starting(OverlayTint.PRESET_GRAPHITE)
        OverlayStateStore.stopped(stop)
        val state = OverlayStateStore.state.value
        assertEquals(second, state.pendingStartId)
        assertNull(state.pendingStopId)
        assertFalse(OverlayStateStore.isCurrentStart(first, oldGeneration))
        assertTrue(OverlayStateStore.isCurrentStart(second, state.stopGeneration))
    }

    @Test fun defaultWidgetSwitchesToSelectedModeButTileStillTogglesGlobally() {
        OverlayStateStore.active(40, OverlayTint.PRESET_BURGUNDY, followsSelectedTint = false)
        val numbered = OverlayStateStore.state.value
        assertFalse(numbered.shouldToggleWidgetOff(null))
        assertTrue(numbered.wantsOverlayRunning)
        val request = OverlayStateStore.starting()
        OverlayStateStore.active(40, OverlayTint.PRESET_GRAPHITE, completedStartId = request)
        val selected = OverlayStateStore.state.value
        assertTrue(selected.shouldToggleWidgetOff(null))
        assertTrue(selected.shouldToggleWidgetOff(OverlayTint.PRESET_GRAPHITE))
        assertFalse(selected.shouldToggleWidgetOff(OverlayTint.PRESET_BURGUNDY))
    }

    @Test fun restoredStartDoesNotOverrideNewerLocalRequest() {
        val previous = OverlayStateStore.starting()
        OverlayStateStore.stopped()
        val retry = previous + 100L
        OverlayStateStore.restoreStartIfIdle(retry, OverlayTint.PRESET_BURGUNDY)
        val restored = OverlayStateStore.state.value
        assertEquals(retry, restored.pendingStartId)
        assertTrue(restored.shouldToggleWidgetOff(OverlayTint.PRESET_BURGUNDY))
        val next = OverlayStateStore.starting(OverlayTint.PRESET_GRAY)
        assertTrue(next > retry)
        OverlayStateStore.restoreStartIfIdle(retry, OverlayTint.PRESET_BURGUNDY)
        assertEquals(next, OverlayStateStore.state.value.pendingStartId)
        OverlayStateStore.stopped()
        OverlayStateStore.restoreStartIfIdle(retry, OverlayTint.PRESET_BURGUNDY)
        assertFalse(OverlayStateStore.state.value.isRunning)
    }

    @Test fun failedStopRestoresActiveState() {
        OverlayStateStore.active(40, OverlayTint.PRESET_BURGUNDY, followsSelectedTint = false)
        val previous = OverlayStateStore.state.value
        val stop = OverlayStateStore.requestStop()
        assertFalse(OverlayStateStore.state.value.wantsOverlayRunning)
        OverlayStateStore.cancelStop(stop, previous)
        assertEquals(previous, OverlayStateStore.state.value)
        assertTrue(OverlayStateStore.state.value.wantsOverlayRunning)
    }

    @Test fun hexEditorKeepsSixRgbDigitsAndAddsOpaqueAlpha() {
        val digits = normalizeHexDigits("#aB12ef00!")
        assertEquals("AB12EF", digits)
        assertEquals(0xFFAB12EF.toInt(), OverlayTint.parseHexColor(digits))
        assertNull(OverlayTint.parseHexColor("12345"))
        assertNull(OverlayTint.parseHexColor("GG0000"))
    }

    @Test fun dimmingBoundariesKeepExistingMapping() {
        assertEquals(0f, OverlayTint.alphaForDimLevel(-10), 0f)
        assertEquals(0.8f, OverlayTint.alphaForDimLevel(99), 0f)
        assertEquals(0.8f, OverlayTint.alphaForDimLevel(110), 0f)
    }

    @Test fun tintStrengthMixesWithBlackWhilePreservingAlphaAndOriginalColor() {
        val argb = 0x80FFFF00.toInt()
        val tint = TintPreset(argb, strength = 20)
        assertEquals(argb, tint.argb)
        assertEquals(0x80333300.toInt(), tint.effectiveArgb)
        assertEquals(0x80000000.toInt(), tint.copy(strength = 0).effectiveArgb)
        assertEquals(argb, TintPreset(argb).effectiveArgb)
    }
}
