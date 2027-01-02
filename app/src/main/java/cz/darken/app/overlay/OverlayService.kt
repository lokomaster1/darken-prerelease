package cz.darken.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.View
import androidx.core.content.getSystemService
import cz.darken.app.MainActivityHolder
import cz.darken.app.timer.OverlayTimerScheduler
import cz.darken.app.R
import cz.darken.app.data.PreferencesRepository
import cz.darken.app.model.OverlayTint
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

class OverlayService : Service() {

    private lateinit var preferences: PreferencesRepository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settingsReady = CompletableDeferred<Unit>()
    private var settings = PreferencesRepository.OverlaySettings()
    private data class Command(val intent: Intent?, val startId: Int, val stopGeneration: Long)
    private val commands = Channel<Command>(Channel.UNLIMITED)
    private val window = DimmingWindow(this)
    private var lastReceivedRequestId = 0L
    private var widgetTintSlot: String? = null
    private val activeTintSlot: String get() = widgetTintSlot ?: settings.selectedTintSlot
    private var currentDimLevel: Int = PreferencesRepository.FALLBACK_DEFAULT
    private var pressedCellId: Int? = null
    private var highlightPhase = OverlayNotificationFactory.HighlightPhase.NONE
    private val highlightHandler = Handler(Looper.getMainLooper())
    private var highlightFadeRunnable: Runnable? = null
    private var highlightClearRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        createChannelsIfNeeded()
        preferences = PreferencesRepository(applicationContext)
        activeInstance = this
        serviceScope.launch {
            SystemBarAccessibilityService.connection.collect { applyOverlayAppearance() }
        }
        serviceScope.launch {
            try {
                preferences.overlaySettings.collect { updated ->
                    settings = updated
                    settingsReady.complete(Unit)
                    if (window.isShowing) {
                        applyOverlayAppearance()
                        refreshNotification()
                    }
                }
            } catch (_: IOException) {
                tearDown()
            }
        }
        serviceScope.launch {
            settingsReady.await()
            for (command in commands) {
                if (command.intent?.action == null) {
                    if (!isCurrentStart(command)) continue
                    if (OverlayTimerScheduler.reconcile(applicationContext)) continue
                    // Reconciliation can suspend while a newer start or shutdown arrives.
                    if (!isCurrentStart(command)) continue
                }
                handleCommand(command.intent, command.startId)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        intent.startRequestId()?.let { requestId ->
            lastReceivedRequestId = maxOf(lastReceivedRequestId, requestId)
            if (action == null && flags and START_FLAG_RETRY != 0) {
                val slot = intent?.getStringExtra(EXTRA_WIDGET_TINT_SLOT)
                    ?.takeIf { it in OverlayTint.presetSlots }
                OverlayStateStore.restoreStartIfIdle(requestId, slot)
            }
        }
        intent?.getLongExtra(EXTRA_STOP_REQUEST_ID, 0L)?.let {
            lastReceivedRequestId = maxOf(lastReceivedRequestId, it)
        }
        if (action == ACTION_STOP || action == ACTION_EXIT_APP) {
            // Shutdown must not wait for disk reads or allow queued startup to revive the overlay.
            while (commands.tryReceive().isSuccess) { /* Discard earlier pending commands. */ }
            handleCommand(intent, startId)
            return START_NOT_STICKY
        }
        if (action == null) {
            // Enter foreground before waiting for asynchronous preferences initialization.
            startForeground(NOTIFICATION_ID, buildNotification())
        }
        commands.trySend(Command(intent, startId, OverlayStateStore.state.value.stopGeneration))
        return START_STICKY
    }

    private fun isCurrentStart(command: Command): Boolean {
        if (OverlayStateStore.isCurrentStart(command.intent.startRequestId(), command.stopGeneration)) {
            return true
        }
        // A superseded or failed start must not leave a foreground notification without a filter.
        val state = OverlayStateStore.state.value
        if (!state.isRunning && !window.isShowing && state.stopGeneration == command.stopGeneration) {
            tearDown(command.startId, lastReceivedRequestId)
        }
        return false
    }

    private fun handleCommand(intent: Intent?, startId: Int) {
        when (intent?.action) {
            ACTION_STOP -> {
                val requestId = intent.getLongExtra(EXTRA_STOP_REQUEST_ID, 0L)
                    .takeIf { it != 0L } ?: lastReceivedRequestId
                tearDown(startId, requestId)
                return
            }
            ACTION_EXIT_APP -> {
                tearDown(startId, lastReceivedRequestId)
                MainActivityHolder.requestExitApp()
                return
            }
            ACTION_USE_SELECTED_PRESET -> {
                if (window.isShowing) {
                    widgetTintSlot = null
                    // The activity has already saved this choice; the flow may still be catching up.
                    intent.getStringExtra(EXTRA_WIDGET_TINT_SLOT)
                        ?.takeIf { it in OverlayTint.presetSlots }
                        ?.let { settings = settings.copy(selectedTintSlot = it) }
                    applyOverlayAppearance()
                } else {
                    stopSelf(startId)
                }
                return
            }
            ACTION_UPDATE -> {
                val level = intent.getIntExtra(EXTRA_DIM_LEVEL, settings.defaultDimLevel)
                if (!window.isShowing) {
                    // A delayed slider or notification command must not restart dimming.
                    stopSelf(startId)
                } else {
                    setDimLevel(level)
                }
                return
            }
            ACTION_ADJUST -> {
                if (!window.isShowing) {
                    stopSelf(startId)
                    return
                }
                val delta = intent.getIntExtra(EXTRA_DELTA, 0)
                flashPressedCell(intent.getIntExtra(EXTRA_PRESSED_CELL, View.NO_ID))
                setDimLevel(currentDimLevel + delta)
                return
            }
            else -> {
                val defaultLevel = if (window.isShowing) currentDimLevel else settings.defaultDimLevel
                val level = intent?.getIntExtra(EXTRA_DIM_LEVEL, defaultLevel) ?: defaultLevel
                widgetTintSlot = intent?.getStringExtra(EXTRA_WIDGET_TINT_SLOT)
                    ?.takeIf { it in OverlayTint.presetSlots }
                ensureOverlay(level, completedStartId = intent.startRequestId())
                if (window.isShowing) startForeground(NOTIFICATION_ID, buildNotification())
                return
            }
        }
    }

    override fun onDestroy() {
        commands.close()
        serviceScope.cancel()
        cancelHighlightAnimation()
        val state = OverlayStateStore.state.value
        val wasShowing = window.isShowing
        window.close()
        if (activeInstance === this && (wasShowing || state.dimLevel != null ||
                state.pendingStartId?.let { it <= lastReceivedRequestId } == true ||
                state.pendingStopId?.let { it <= lastReceivedRequestId } == true)
        ) {
            notifyOverlayStopped(lastReceivedRequestId)
        }
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        tearDown()
        super.onTaskRemoved(rootIntent)
    }

    private fun tearDown(startId: Int? = null, throughRequestId: Long? = null) {
        cancelHighlightAnimation()
        pressedCellId = null
        highlightPhase = OverlayNotificationFactory.HighlightPhase.NONE
        if (startId == null) serviceScope.cancel()
        window.close()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (startId == null) stopSelf() else stopSelf(startId)
        notifyOverlayStopped(throughRequestId)
    }

    private fun notifyOverlayStopped(throughRequestId: Long? = null) {
        OverlayStateStore.stopped(throughRequestId)
        OverlayUiSync.notifyOverlayStateChanged(this)
    }

    private fun Intent?.startRequestId(): Long? =
        this?.getLongExtra(EXTRA_START_REQUEST_ID, 0L)?.takeIf { it != 0L }

    private fun ensureOverlay(dimLevel: Int, completedStartId: Long? = null) {
        currentDimLevel = dimLevel.coerceIn(PreferencesRepository.MIN_DIM, PreferencesRepository.MAX_DIM)
        if (renderOverlay()) publishOverlayState(completedStartId)
    }

    private fun publishOverlayState(completedStartId: Long? = null) {
        val previous = OverlayStateStore.state.value
        OverlayStateStore.active(currentDimLevel, activeTintSlot, widgetTintSlot == null, completedStartId)
        val current = OverlayStateStore.state.value
        if (previous.dimLevel == null || previous.activeTintSlot != current.activeTintSlot ||
            previous.followsSelectedTint != current.followsSelectedTint
        ) {
            OverlayUiSync.notifyOverlayStateChanged(this)
        }
    }

    private fun setDimLevel(dimLevel: Int) {
        ensureOverlay(dimLevel)
        refreshNotification()
    }

    private fun applyOverlayAppearance() {
        if (window.isShowing && renderOverlay()) publishOverlayState()
    }

    private fun renderOverlay(): Boolean {
        val alpha = OverlayOpacity.alpha(currentDimLevel, suspended = previewSuspended)
        val tint = settings.tintBySlot[activeTintSlot] ?: OverlayTint.GrayArgb
        if (window.render(tint, alpha)) return true
        tearDown()
        return false
    }

    private fun refreshNotification() {
        if (!window.isShowing) return
        val manager = getSystemService<NotificationManager>() ?: return
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun flashPressedCell(cellId: Int) {
        if (cellId == View.NO_ID) return
        cancelHighlightAnimation()
        pressedCellId = cellId
        highlightPhase = OverlayNotificationFactory.HighlightPhase.PRESSED

        val fade = Runnable {
            highlightPhase = OverlayNotificationFactory.HighlightPhase.FADING
            refreshNotification()
            highlightClearRunnable = Runnable { clearHighlight() }
            highlightHandler.postDelayed(highlightClearRunnable!!, HIGHLIGHT_FADE_MS)
        }
        highlightFadeRunnable = fade
        highlightHandler.postDelayed(fade, HIGHLIGHT_PRESS_MS)
    }

    private fun clearHighlight() {
        pressedCellId = null
        highlightPhase = OverlayNotificationFactory.HighlightPhase.NONE
        highlightFadeRunnable = null
        highlightClearRunnable = null
        refreshNotification()
    }

    private fun cancelHighlightAnimation() {
        highlightFadeRunnable?.let { highlightHandler.removeCallbacks(it) }
        highlightClearRunnable?.let { highlightHandler.removeCallbacks(it) }
        highlightFadeRunnable = null
        highlightClearRunnable = null
    }

    private fun buildNotification(): Notification {
        val mode = settings.notificationMode
        val defaultLevel = settings.defaultDimLevel
        return OverlayNotificationFactory
            .build(
                this,
                mode,
                currentDimLevel,
                defaultLevel,
                pressedCellId,
                highlightPhase,
            )
            .build()
    }

    private fun createChannelsIfNeeded() {
        val manager = getSystemService<NotificationManager>() ?: return

        val minimal = NotificationChannel(
            CHANNEL_MINIMAL,
            getString(R.string.notification_channel_minimal_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = getString(R.string.notification_channel_minimal_description)
            setShowBadge(false)
        }

        val interactive = NotificationChannel(
            CHANNEL_INTERACTIVE,
            getString(R.string.notification_channel_interactive_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_interactive_description)
            setShowBadge(false)
        }

        manager.createNotificationChannel(minimal)
        manager.createNotificationChannel(interactive)
    }

    companion object {
        private var activeInstance: OverlayService? = null
        private var previewSuspended = false
        /** Called on the main thread by the activity-owned color preview. */
        fun setColorPreviewVisible(visible: Boolean) {
            previewSuspended = visible
            activeInstance?.applyOverlayAppearance()
        }

        const val CHANNEL_MINIMAL = "darken_overlay_minimal"
        const val CHANNEL_INTERACTIVE = "darken_overlay_interactive"
        private const val NOTIFICATION_ID = 1

        const val ACTION_STOP = "cz.darken.app.overlay.STOP"
        private const val ACTION_USE_SELECTED_PRESET = "cz.darken.app.overlay.USE_SELECTED_PRESET"
        const val ACTION_UPDATE = "cz.darken.app.overlay.UPDATE"
        const val ACTION_ADJUST = "cz.darken.app.overlay.ADJUST"
        const val ACTION_EXIT_APP = "cz.darken.app.overlay.EXIT_APP"
        private const val EXTRA_STOP_REQUEST_ID = "stop_request_id"
        private const val EXTRA_START_REQUEST_ID = "start_request_id"
        private const val EXTRA_WIDGET_TINT_SLOT = "widget_tint_slot"
        const val EXTRA_DIM_LEVEL = "dim_level"
        const val EXTRA_DELTA = "delta"
        const val EXTRA_PRESSED_CELL = "pressed_cell"

        private const val HIGHLIGHT_PRESS_MS = 90L
        private const val HIGHLIGHT_FADE_MS = 120L

        fun start(context: Context, dimLevel: Int?, widgetTintSlot: String?, requestId: Long) {
            val intent = Intent(context, OverlayService::class.java).apply {
                putExtra(EXTRA_START_REQUEST_ID, requestId)
                if (dimLevel != null) putExtra(EXTRA_DIM_LEVEL, dimLevel)
                if (widgetTintSlot != null) putExtra(EXTRA_WIDGET_TINT_SLOT, widgetTintSlot)
            }
            context.startForegroundService(intent)
        }

        fun useSelectedPreset(context: Context, presetSlot: String) {
            if (!OverlayStateStore.state.value.isRunning) return
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_USE_SELECTED_PRESET
                putExtra(EXTRA_WIDGET_TINT_SLOT, presetSlot)
            }
            context.startService(intent)
        }

        fun update(context: Context, dimLevel: Int) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_DIM_LEVEL, dimLevel)
            }
            context.startService(intent)
        }

        fun stopForScheduledShutdown(context: Context) {
            val service = activeInstance
            if (service != null) {
                service.tearDown()
            } else {
                // Do not create a background service just to stop an absent overlay.
                val serviceIntent = Intent(context, OverlayService::class.java)
                context.stopService(serviceIntent)
                OverlayStateStore.stopped()
                OverlayUiSync.notifyOverlayStateChanged(context)
            }
        }

        fun stop(context: Context, requestId: Long) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_STOP_REQUEST_ID, requestId)
            }
            context.startService(intent)
        }
    }
}
