package cz.darken.app.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.Toast
import cz.darken.app.R

/** One main-thread window per owner. The accessibility token belongs to its service context. */
internal class DimmingWindow(private val owner: Context) {
    private var view: View? = null
    private var manager: WindowManager? = null
    private var host: SystemBarAccessibilityService? = null
    private var rejectedHost: SystemBarAccessibilityService? = null

    val isShowing: Boolean get() = view != null

    fun render(argb: Int, opacity: Float): Boolean {
        val service = SystemBarAccessibilityService.connection.value
        if (service !== rejectedHost) rejectedHost = null
        val desired = service?.takeUnless { it === rejectedHost }
        if (view != null && host !== desired) detach()
        if (applyWindow(desired, argb, opacity)) return true

        detach()
        if (desired == null) return false
        // A ROM may reject this window type. Avoid retrying on every slider movement.
        rejectedHost = desired
        if (applyWindow(null, argb, opacity)) {
            Toast.makeText(owner, R.string.system_bars_fallback, Toast.LENGTH_LONG).show()
            return true
        }
        return false
    }

    private fun applyWindow(service: SystemBarAccessibilityService?, argb: Int, opacity: Float): Boolean {
        try {
            val existing = view
            if (existing != null) {
                existing.setBackgroundColor(argb)
                val params = existing.layoutParams as LayoutParams
                if (params.alpha != opacity) {
                    params.alpha = opacity
                    manager?.updateViewLayout(existing, params)
                }
                return true
            }
            if (!Settings.canDrawOverlays(owner)) return false
            val context = service ?: owner
            val wm = context.getSystemService(WindowManager::class.java) ?: return false
            val window = View(context).apply {
                setBackgroundColor(argb)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val params = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT,
                if (service != null) LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else LayoutParams.TYPE_APPLICATION_OVERLAY,
                LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or
                    LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                alpha = opacity
                gravity = Gravity.TOP or Gravity.START
                layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                if (service != null) setFitInsetsTypes(0)
            }
            wm.addView(window, params)
            manager = wm
            view = window
            host = service
            return true
        } catch (_: WindowManager.BadTokenException) {
            return false
        } catch (_: WindowManager.InvalidDisplayException) {
            return false
        } catch (_: SecurityException) {
            return false
        } catch (_: IllegalArgumentException) {
            // Android may already have detached a window during service disconnection.
            return false
        }
    }

    private fun detach() {
        val window = view ?: return
        try {
            manager?.removeViewImmediate(window)
        } catch (_: IllegalArgumentException) {
            // Already removed by the system.
        } finally {
            view = null
            manager = null
            host = null
        }
    }

    fun close() {
        detach()
        rejectedHost = null
    }
}
