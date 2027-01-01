package cz.darken.app.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Android owns the opt-in. Connecting never starts dimming by itself. */
class SystemBarAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        current.value = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        current.compareAndSet(this, null)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        current.compareAndSet(this, null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        private val current = MutableStateFlow<SystemBarAccessibilityService?>(null)
        val connection = current.asStateFlow()
    }
}
