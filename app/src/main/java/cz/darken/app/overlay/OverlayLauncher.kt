package cz.darken.app.overlay

import android.content.Context
import android.content.Intent
import cz.darken.app.MainActivity
import cz.darken.app.util.PermissionIntents

object OverlayLauncher {

    enum class ToggleResult {
        Started,
        Stopped,
        NeedPermissions,
    }

    fun isOverlayRunning(): Boolean = OverlayStateStore.state.value.isRunning

    fun isOverlayActive(): Boolean = OverlayStateStore.state.value.dimLevel != null

    fun canStart(context: Context): Boolean =
        PermissionIntents.canDrawOverlays(context)

    fun start(context: Context, dimLevel: Int? = null, widgetTintSlot: String? = null) {
        val requestId = OverlayStateStore.starting(widgetTintSlot)
        try {
            OverlayService.start(context, dimLevel, widgetTintSlot, requestId)
        } catch (error: RuntimeException) {
            OverlayStateStore.cancelStart(requestId)
            throw error
        }
    }

    fun stop(context: Context) {
        val previous = OverlayStateStore.state.value
        val requestId = OverlayStateStore.requestStop()
        try {
            OverlayService.stop(context, requestId)
        } catch (error: RuntimeException) {
            OverlayStateStore.cancelStop(requestId, previous)
            throw error
        }
    }

    fun stopForScheduledShutdown(context: Context) {
        OverlayService.stopForScheduledShutdown(context)
    }

    /** The Quick Settings tile is a global on/off control. */
    fun toggle(context: Context): ToggleResult = toggle(
        context, widgetTintSlot = null, shouldStop = OverlayStateStore.state.value.wantsOverlayRunning,
    )

    /** Each widget toggles its own mode; selecting an inactive mode switches the filter. */
    fun toggleWidget(context: Context, presetSlot: String?): ToggleResult = toggle(
        context, presetSlot, OverlayStateStore.state.value.shouldToggleWidgetOff(presetSlot),
    )

    private fun toggle(context: Context, widgetTintSlot: String?, shouldStop: Boolean): ToggleResult {
        if (shouldStop) {
            stop(context)
            return ToggleResult.Stopped
        }
        if (!canStart(context)) {
            openMainActivityForPermissions(context)
            return ToggleResult.NeedPermissions
        }
        start(context, widgetTintSlot = widgetTintSlot)
        return ToggleResult.Started
    }

    fun openMainActivityForPermissions(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_PERMISSIONS, true)
        }
        context.startActivity(intent)
    }
}
