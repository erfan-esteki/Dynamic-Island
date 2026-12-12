package ir.dynamicisland.persian.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import ir.dynamicisland.persian.MainActivity
import ir.dynamicisland.persian.R
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.monitor.AudioMonitor
import ir.dynamicisland.persian.monitor.BatteryMonitor
import ir.dynamicisland.persian.monitor.BluetoothMonitor
import ir.dynamicisland.persian.state.ActivityStackRegistry
import ir.dynamicisland.persian.state.IslandActionRegistry
import ir.dynamicisland.persian.ui.island.DynamicIslandView
import ir.dynamicisland.persian.ui.theme.DynamicIslandTheme
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.HeadsUpBlocker
import ir.dynamicisland.persian.util.LocaleHelper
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
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var batteryMonitor: BatteryMonitor? = null
    private var audioMonitor: AudioMonitor? = null
    private var bluetoothMonitor: BluetoothMonitor? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ActivityStackRegistry.ensureInitialized(this)
        createNotificationChannel()
        if (!startForegroundCompat()) {
            stackManager.setServiceRunning(false)
            stopSelf()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            stackManager.setServiceRunning(false)
            stopSelf()
            return
        }

        // Never auto-show preview/demo activities when starting the overlay service
        stackManager.clearDemoActivities()

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        batteryMonitor = BatteryMonitor(this, stackManager).also { it.start() }
        audioMonitor = AudioMonitor(this, stackManager, serviceScope).also { it.start() }
        bluetoothMonitor = BluetoothMonitor(this, stackManager).also { it.start() }

        if (stackManager.state.value.settings.blockNotificationPopups &&
            HeadsUpBlocker.hasPolicyAccess(this)
        ) {
            HeadsUpBlocker.enable(this)
        }

        stackManager.setServiceRunning(true)
        observeOverlayState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val root = overlayRoot ?: return
        val params = overlayLayoutParams ?: return
        val settings = stackManager.state.value.settings
        params.x = settings.offsetXPx
        params.y = settings.offsetYPx
        runCatching {
            windowManager?.updateViewLayout(root, params)
        }
    }

    override fun onDestroy() {
        batteryMonitor?.stop()
        audioMonitor?.stop()
        bluetoothMonitor?.stop()
        HeadsUpBlocker.disableAndRestore(this)
        detachOverlay()
        stackManager.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeOverlayState() {
        serviceScope.launch {
            var lastOffsetX: Int? = null
            var lastOffsetY: Int? = null
            var lastLanguage: AppLanguage? = stackManager.state.value.settings.language
            var lastBlockPopups: Boolean? = stackManager.state.value.settings.blockNotificationPopups

            stackManager.state.collect { uiState ->
                val shouldShow = uiState.isVisible && Settings.canDrawOverlays(this@DynamicIslandService)
                val offsetX = uiState.settings.offsetXPx
                val offsetY = uiState.settings.offsetYPx

                if (shouldShow) {
                    if (overlayRoot == null) {
                        if (attachOverlay(offsetX, offsetY)) {
                            lastOffsetX = offsetX
                            lastOffsetY = offsetY
                        }
                    } else if (offsetX != lastOffsetX || offsetY != lastOffsetY) {
                        lastOffsetX = offsetX
                        lastOffsetY = offsetY
                        val root = overlayRoot
                        val params = overlayLayoutParams
                        if (root != null && params != null) {
                            params.x = offsetX
                            params.y = offsetY
                            try {
                                windowManager?.updateViewLayout(root, params)
                            } catch (ignored: IllegalArgumentException) {
                                // Overlay already detached
                            }
                        }
                    }
                } else {
                    // Fully remove the overlay window when idle so it is 100% invisible and non-touchable
                    if (overlayRoot != null) {
                        detachOverlay()
                        lastOffsetX = null
                        lastOffsetY = null
                    }
                }

                if (uiState.settings.blockNotificationPopups != lastBlockPopups) {
                    lastBlockPopups = uiState.settings.blockNotificationPopups
                    if (uiState.settings.blockNotificationPopups &&
                        HeadsUpBlocker.hasPolicyAccess(this@DynamicIslandService)
                    ) {
                        HeadsUpBlocker.enable(this@DynamicIslandService)
                    } else {
                        HeadsUpBlocker.disableAndRestore(this@DynamicIslandService)
                    }
                }

                if (uiState.settings.language != lastLanguage) {
                    lastLanguage = uiState.settings.language
                    refreshForegroundNotification(uiState.settings.language)
                }
            }
        }
    }

    private fun attachOverlay(offsetX: Int, offsetY: Int): Boolean {
        val wm = windowManager ?: return false
        if (overlayRoot != null) return true

        val owner = OverlayLifecycleOwner().also { it.onCreateAndResume() }
        overlayLifecycleOwner = owner

        val themedContext = ContextThemeWrapper(this, R.style.Theme_DynamicIslandPersian)
        val composeView = ComposeView(themedContext).apply {
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val uiState by stackManager.state.collectAsState()
                DynamicIslandTheme(language = uiState.settings.language) {
                    DynamicIslandView(
                        state = uiState,
                        onToggleExpand = { stackManager.toggleExpanded() },
                        onCollapse = { stackManager.setExpanded(false) },
                        onToggleMinimal = { stackManager.toggleMinimal() },
                        onCycleStack = { step -> stackManager.cyclePrimaryActivity(step) },
                        onFocusActivity = { id -> stackManager.focusActivity(id) },
                        onDismissActivity = { id -> stackManager.removeActivity(id) },
                        onToggleCardMode = { stackManager.toggleExpandedCardMode() },
                        onToggleMute = { audioMonitor?.toggleMute() },
                        onMediaPlayPause = { audioMonitor?.playPause() },
                        onMediaNext = { audioMonitor?.skipNext() },
                        onMediaPrevious = { audioMonitor?.skipPrevious() },
                        onAcceptCall = { call ->
                            if (!IslandActionRegistry.trigger(call.acceptActionKey)) {
                                stackManager.acceptCall(call.id)
                            }
                        },
                        onDeclineCall = { call ->
                            IslandActionRegistry.trigger(call.declineActionKey)
                            stackManager.removeActivity(call.id)
                        },
                        onToggleCallSpeaker = { call -> stackManager.toggleCallSpeaker(call.id) },
                        onToggleCallMute = { call -> stackManager.toggleCallMute(call.id) },
                        onToggleTimerPause = { timerId -> stackManager.toggleTimerPaused(timerId) },
                        onOpenActivity = { activity -> openActivitySource(activity) },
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
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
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
            x = offsetX
            y = offsetY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        return try {
            wm.addView(rootContainer, layoutParams)
            overlayRoot = rootContainer
            overlayComposeView = composeView
            overlayLayoutParams = layoutParams
            true
        } catch (ignored: Exception) {
            composeView.disposeComposition()
            owner.onDestroy()
            overlayLifecycleOwner = null
            false
        }
    }

    private fun openActivitySource(activity: IslandActivity) {
        if (IslandActionRegistry.trigger(activity.contentIntentKey)) {
            stackManager.setExpanded(false)
            return
        }
        val pkg = activity.packageName ?: return
        val launchIntent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(launchIntent) }
        stackManager.setExpanded(false)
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

    private fun startForegroundCompat(): Boolean {
        val notification = buildNotification(stackManager.state.value.settings.language)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    private fun refreshForegroundNotification(language: AppLanguage) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(language))
    }

    private fun buildNotification(language: AppLanguage): Notification {
        val localized = LocaleHelper.createLocalizedContext(this, language)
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
            .setContentTitle(localized.getString(R.string.service_notification_title))
            .setContentText(localized.getString(R.string.service_notification_text))
            .setOngoing(true)
            .setContentIntent(pendingOpen)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                localized.getString(R.string.action_stop),
                pendingStop
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        val localized = LocaleHelper.createLocalizedContext(this, stackManager.state.value.settings.language)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.service_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = localized.getString(R.string.service_channel_description)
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