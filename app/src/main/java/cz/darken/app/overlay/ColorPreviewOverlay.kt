package cz.darken.app.overlay

import android.content.Context

/** A temporary overlay owned by the editor's activity, independent of saved dimming state. */
class ColorPreviewOverlay(context: Context) {
    private val window = DimmingWindow(context)
    private var previewActive = false
    private var color = 0
    private var opacity = 0f

    fun show(argb: Int, intensity: Int): Boolean {
        close()
        previewActive = true
        OverlayService.setColorPreviewVisible(true)
        return render(argb, intensity)
    }

    fun update(argb: Int, intensity: Int) {
        if (window.isShowing) render(argb, intensity)
    }

    fun refreshHost() {
        if (window.isShowing && !window.render(color, opacity)) close()
    }

    private fun render(argb: Int, intensity: Int): Boolean {
        color = argb
        opacity = OverlayOpacity.alpha(intensity)
        if (window.render(color, opacity)) return true
        close()
        return false
    }

    fun close() {
        if (!previewActive) return
        previewActive = false
        window.close()
        OverlayService.setColorPreviewVisible(false)
    }
}
