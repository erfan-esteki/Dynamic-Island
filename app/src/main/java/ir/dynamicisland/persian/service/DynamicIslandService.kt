package ir.dynamicisland.persian.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import ir.dynamicisland.persian.MainActivity
import ir.dynamicisland.persian.R
import ir.dynamicisland.persian.monitor.AudioMonitor
import ir.dynamicisland.persian.monitor.BatteryMonitor
import ir.dynamicisland.persian.state.ActivityStackRegistry
import ir.dynamicisland.persian.ui.island.DynamicIslandView
import ir.dynamicisland.persian.ui.theme.DynamicIslandTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DynamicIslandService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stackManager = ActivityStackRegistry.manager

    private var windowManager: WindowManager? = null
    private var overlayRoot: FrameLayout? = null
    private var overlayComposeView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var batteryMonitor: BatteryMonitor? = null
    private var audioMonitor: AudioMonitor? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundCompat()

        if (!Settings.canDrawOverlays(this)) {
            stackManager.setServiceRunning(false)
            stopSelf()
            return
        }

        batteryMonitor = BatteryMonitor(this, stackManager).also { it.start() }
        audioMonitor = AudioMonitor(this, stackManager, serviceScope).also { it.start() }
        if (attachOverlay()) {
            stackManager.setServiceRunning(true)
        } else {
            stackManager.setServiceRunning(false)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this) || overlayRoot == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        batteryMonitor?.stop()
        audioMonitor?.stop()
        detachOverlay()
        stackManager.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun attachOverlay(): Boolean {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val owner = OverlayLifecycleOwner().also { it.onCreateAndResume() }
        overlayLifecycleOwner = owner

        val themedContext = ContextThemeWrapper(this, R.style.Theme_DynamicIslandPersian)
        val composeView = ComposeView(themedContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val uiState by stackManager.state.collectAsState()
                DynamicIslandTheme {
                    DynamicIslandView(
                        state = uiState,
                        onToggleExpand = { stackManager.toggleExpanded() },
                        onCollapse = { stackManager.setExpanded(false) },
                        onCycleStack = { step -> stackManager.cyclePrimaryActivity(step) },
                        onFocusActivity = { id -> stackManager.focusActivity(id) },
                        onDismissActivity = { id -> stackManager.removeActivity(id) },
                        onToggleCardMode = { stackManager.toggleExpandedCardMode() },
                        onToggleMute = { audioMonitor?.toggleMute() },
                        modifier = Modifier.padding(top = uiState.settings.topOffsetDp.dp),
                    )
                }
            }
        }

        val rootContainer = OutsideTouchFrameLayout(
            context = themedContext,
            onOutsideTouch = {
                if (stackManager.state.value.isExpanded) {
                    stackManager.setExpanded(false)
                }
            }
        ).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        return try {
            wm.addView(rootContainer, layoutParams)
            overlayRoot = rootContainer
            overlayComposeView = composeView
            overlayLayoutParams = layoutParams
            observeTouchability(wm, rootContainer, layoutParams)
            true
        } catch (ignored: Exception) {
            composeView.disposeComposition()
            owner.onDestroy()
            overlayLifecycleOwner = null
            false
        }
    }

    private fun observeTouchability(
        wm: WindowManager,
        root: FrameLayout,
        params: WindowManager.LayoutParams,
    ) {
        serviceScope.launch {
            var lastTouchable: Boolean? = null
            stackManager.state.collect { uiState ->
                val touchable = uiState.activities.isNotEmpty()
                if (touchable != lastTouchable) {
                    lastTouchable = touchable
                    params.flags = if (touchable) {
                        params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    } else {
                        params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    }
                    try {
                        wm.updateViewLayout(root, params)
                    } catch (ignored: IllegalArgumentException) {
                        // Overlay already detached
                    }
                }
            }
        }
    }

    private fun detachOverlay() {
        overlayComposeView?.disposeComposition()
        overlayComposeView = null

        val root = overlayRoot
        if (root != null) {
            try {
                windowManager?.removeViewImmediate(root)
            } catch (ignored: IllegalArgumentException) {
                // View already detached
            }
        }
        overlayRoot = null
        overlayLayoutParams = null
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DynamicIslandService::class.java).apply {
            action = ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_island_notification)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setOngoing(true)
            .setContentIntent(pendingOpen)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "توقف", pendingStop)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.service_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.service_channel_description)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private class OutsideTouchFrameLayout(
        context: Context,
        private val onOutsideTouch: () -> Unit,
    ) : FrameLayout(context) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                onOutsideTouch()
                return false
            }
            return super.dispatchTouchEvent(ev)
        }
    }

    companion object {
        private const val CHANNEL_ID = "dynamic_island_service_channel"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_STOP = "ir.dynamicisland.persian.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, DynamicIslandService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DynamicIslandService::class.java)
            context.stopService(intent)
        }
    }
}