package ir.dynamicisland.persian

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.dynamicisland.persian.model.BluetoothDeviceKind
import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandSettings
import ir.dynamicisland.persian.model.NavDirection
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.rendering.resolveGooeyRenderTier
import ir.dynamicisland.persian.service.DynamicIslandService
import ir.dynamicisland.persian.service.IslandNotificationListenerService
import ir.dynamicisland.persian.state.ActivityStackRegistry
import ir.dynamicisland.persian.ui.island.DynamicIslandView
import ir.dynamicisland.persian.ui.theme.DynamicIslandTheme
import ir.dynamicisland.persian.ui.theme.LocalHostContext
import ir.dynamicisland.persian.util.AppIconCache
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.HeadsUpBlocker
import ir.dynamicisland.persian.util.PersianFormatters
import java.util.Locale
import kotlin.math.roundToInt

private enum class AppScreen {
    MAIN,
    SETTINGS,
}

class MainActivity : ComponentActivity() {

    private var notificationPermissionGranted by mutableStateOf(false)
    private var bluetoothPermissionGranted by mutableStateOf(false)

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationPermissionGranted = granted
        }

    private val requestBluetoothPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            bluetoothPermissionGranted = granted
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ActivityStackRegistry.ensureInitialized(this)
        notificationPermissionGranted = hasPostNotificationsPermission(this)
        bluetoothPermissionGranted = hasBluetoothConnectPermission(this)

        setContent {
            val manager = ActivityStackRegistry.manager
            val uiState by manager.state.collectAsState()
            var currentScreen by rememberSaveable { mutableStateOf(AppScreen.MAIN) }

            BackHandler(enabled = currentScreen == AppScreen.SETTINGS) {
                currentScreen = AppScreen.MAIN
            }

            DynamicIslandTheme(language = uiState.settings.language) {
                when (currentScreen) {
                    AppScreen.MAIN -> MainScreen(
                        notificationGranted = notificationPermissionGranted,
                        bluetoothGranted = bluetoothPermissionGranted,
                        onRefreshPermissions = {
                            notificationPermissionGranted = hasPostNotificationsPermission(this)
                            bluetoothPermissionGranted = hasBluetoothConnectPermission(this)
                        },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onRequestBluetoothPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                requestBluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        },
                        onOpenOverlaySettings = { openOverlayPermissionSettings() },
                        onOpenNotificationListenerSettings = { openNotificationListenerSettings() },
                        onOpenDndPolicyAccessSettings = { openDndPolicyAccessSettings() },
                        onOpenSettingsScreen = { currentScreen = AppScreen.SETTINGS },
                        onStartService = {
                            if (Settings.canDrawOverlays(this)) {
                                DynamicIslandService.start(this)
                            } else {
                                openOverlayPermissionSettings()
                            }
                        },
                        onStopService = { DynamicIslandService.stop(this) },
                    )

                    AppScreen.SETTINGS -> SettingsScreen(
                        onBack = { currentScreen = AppScreen.MAIN },
                        onOpenDndPolicyAccessSettings = { openDndPolicyAccessSettings() },
                    )
                }
            }
        }
    }

    private fun openOverlayPermissionSettings() {
        val overlayIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivitySafely(overlayIntent)
    }

    private fun openNotificationListenerSettings() {
        startActivitySafely(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openDndPolicyAccessSettings() {
        startActivitySafely(HeadsUpBlocker.createPolicyAccessIntent())
    }

    private fun startActivitySafely(primary: Intent) {
        try {
            startActivity(primary)
        } catch (ignored: ActivityNotFoundException) {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(fallback) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainScreen(
    notificationGranted: Boolean,
    bluetoothGranted: Boolean,
    onRefreshPermissions: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenDndPolicyAccessSettings: () -> Unit,
    onOpenSettingsScreen: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
) {
    val hostContext = LocalHostContext.current ?: LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manager = ActivityStackRegistry.manager
    val uiState by manager.state.collectAsState()
    val language = uiState.settings.language
    val renderTier = remember { resolveGooeyRenderTier() }

    var canDrawOverlay by remember { mutableStateOf(Settings.canDrawOverlays(hostContext)) }
    var listenerEnabled by remember { mutableStateOf(isNotificationListenerEnabled(hostContext)) }
    var dndPolicyGranted by remember { mutableStateOf(HeadsUpBlocker.hasPolicyAccess(hostContext)) }
    var demoCounter by remember { mutableIntStateOf(1) }
    var demoVolumeIndex by remember { mutableIntStateOf(0) }
    var demoTrackIndex by remember { mutableIntStateOf(0) }

    val demoVolumeSteps = remember { listOf(65, 85, 40, 15, 0) }
    val demoTracks = remember {
        listOf(
            "Cigarettes Out the Window" to "TV Girl",
            "Midnight City" to "M83",
            "Starboy" to "The Weeknd",
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlay = Settings.canDrawOverlays(hostContext)
                listenerEnabled = isNotificationListenerEnabled(hostContext)
                dndPolicyGranted = HeadsUpBlocker.hasPolicyAccess(hostContext)
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar: App title + service status on start; compact language switcher + Settings icon on top-right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "${stringResource(R.string.app_name)} v1.3.0",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (uiState.isServiceRunning) {
                            stringResource(R.string.status_service_running)
                        } else {
                            stringResource(R.string.status_service_stopped)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isServiceRunning) {
                            Color(0xFF30D158)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactLanguageSelector(
                        currentLanguage = language,
                        onSelectLanguage = { lang ->
                            manager.updateSettings { it.copy(language = lang) }
                        },
                    )

                    FilledTonalIconButton(
                        onClick = onOpenSettingsScreen,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.title_settings),
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.main_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Live interactive preview over a subtle wallpaper backdrop so Glass translucency is clearly visible
            val previewBackdrop = if (uiState.settings.glassMode) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1D4ED8),
                        Color(0xFF7C3AED),
                        Color(0xFF0F766E),
                    )
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF151923),
                        Color(0xFF1A202E),
                    )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(previewBackdrop)
                    .padding(vertical = 20.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (uiState.isVisible) {
                    DynamicIslandView(
                        state = uiState,
                        onToggleExpand = { manager.toggleExpanded() },
                        onCollapse = { manager.setExpanded(false) },
                        onToggleMinimal = { manager.toggleMinimal() },
                        onCycleStack = { step -> manager.cyclePrimaryActivity(step) },
                        onFocusActivity = { id -> manager.focusActivity(id) },
                        onDismissActivity = { id -> manager.removeActivity(id) },
                        onToggleMute = {
                            val current = uiState.activities.filterIsInstance<IslandActivity.Audio>().firstOrNull()
                            if (current != null) {
                                val nextMuted = current.volumePercent > 0 && current.ringerMode != RingerState.SILENT
                                manager.upsertActivity(
                                    current.copy(
                                        volumePercent = if (nextMuted) 0 else 65,
                                        ringerMode = if (nextMuted) RingerState.SILENT else RingerState.NORMAL,
                                    ),
                                    promoteToFront = false,
                                )
                            }
                        },
                        onMediaPlayPause = {
                            val current = uiState.activities.filterIsInstance<IslandActivity.Audio>().firstOrNull()
                            if (current != null) {
                                manager.upsertActivity(current.copy(isPlaying = !current.isPlaying))
                            }
                        },
                        onMediaNext = {
                            val current = uiState.activities.filterIsInstance<IslandActivity.Audio>().firstOrNull()
                            if (current != null) {
                                demoTrackIndex = (demoTrackIndex + 1) % demoTracks.size
                                val (title, artist) = demoTracks[demoTrackIndex]
                                manager.upsertActivity(
                                    current.copy(
                                        isPlaying = true,
                                        trackTitle = title,
                                        artist = artist,
                                        hasMediaControls = true,
                                    ),
                                    promoteToFront = false,
                                )
                            }
                        },
                        onAcceptCall = { call -> manager.acceptCall(call.id) },
                        onDeclineCall = { call -> manager.removeActivity(call.id) },
                        onToggleCallSpeaker = { call -> manager.toggleCallSpeaker(call.id) },
                        onToggleCallMute = { call -> manager.toggleCallMute(call.id) },
                        onToggleTimerPause = { timerId -> manager.toggleTimerPaused(timerId) },
                        renderTier = renderTier,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.preview_idle_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.settings.glassMode) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 14.dp),
                    )
                }
            }

            // Start / Stop Overlay Service
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onStartService,
                    enabled = !uiState.isServiceRunning,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_start_island))
                }

                FilledTonalButton(
                    onClick = onStopService,
                    enabled = uiState.isServiceRunning,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFF3B1D2A),
                        contentColor = Color(0xFFFDA4AF),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_stop_service))
                }
            }

            // Dedicated Settings screen (Position/Size, Popup Blocking, Glass Mode & Appearance)
            OutlinedButton(
                onClick = onOpenSettingsScreen,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.btn_open_settings))
            }

            // Rendering Engine Tier Status
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.engine_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${stringResource(renderTier.labelResId)} (${renderTier.technicalSummary})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Permissions
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.section_permissions),
                        style = MaterialTheme.typography.titleMedium,
                    )

                    PermissionRow(
                        title = stringResource(R.string.perm_overlay),
                        granted = canDrawOverlay,
                        buttonLabel = stringResource(R.string.perm_btn_configure),
                        onClick = onOpenOverlaySettings,
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionRow(
                            title = stringResource(R.string.perm_notifications),
                            granted = notificationGranted,
                            buttonLabel = stringResource(R.string.perm_btn_request),
                            onClick = onRequestNotificationPermission,
                        )
                    }

                    PermissionRow(
                        title = stringResource(R.string.perm_notification_listener),
                        granted = listenerEnabled,
                        buttonLabel = stringResource(R.string.perm_btn_enable),
                        onClick = onOpenNotificationListenerSettings,
                    )

                    PermissionRow(
                        title = stringResource(R.string.perm_dnd_policy),
                        granted = dndPolicyGranted,
                        buttonLabel = stringResource(R.string.perm_btn_enable),
                        onClick = onOpenDndPolicyAccessSettings,
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PermissionRow(
                            title = stringResource(R.string.perm_bluetooth),
                            granted = bluetoothGranted,
                            buttonLabel = stringResource(R.string.perm_btn_request),
                            onClick = onRequestBluetoothPermission,
                        )
                    }
                }
            }

            // Test Live Activities (explicit demo buttons only; never auto-shown on start)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.section_live_demos),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    val autoHideMs = uiState.settings.autoHideSeconds * 1_000L

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DemoChipButton(
                            icon = Icons.Rounded.MusicNote,
                            label = stringResource(R.string.demo_music),
                            onClick = {
                                val (title, artist) = demoTracks[demoTrackIndex]
                                manager.upsertActivity(
                                    IslandActivity.Audio(
                                        isPlaying = true,
                                        volumePercent = 76,
                                        ringerMode = RingerState.NORMAL,
                                        trackTitle = title,
                                        artist = artist,
                                        hasMediaControls = true,
                                    ),
                                    promoteToFront = true,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.Call,
                            label = stringResource(R.string.demo_incoming_call),
                            onClick = {
                                manager.upsertActivity(
                                    IslandActivity.Call(
                                        id = "demo_call",
                                        callerName = "Alex Rivera",
                                        subtitle = "Mobile",
                                        state = CallState.INCOMING,
                                    ),
                                    promoteToFront = true,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.Timer,
                            label = stringResource(R.string.demo_timer),
                            onClick = {
                                manager.startCountdownTimer(
                                    id = "demo_timer",
                                    label = "Focus Timer",
                                    durationSeconds = 90L,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.VolumeUp,
                            label = stringResource(R.string.act_sound),
                            onClick = {
                                val pct = demoVolumeSteps[demoVolumeIndex]
                                demoVolumeIndex = (demoVolumeIndex + 1) % demoVolumeSteps.size
                                manager.upsertActivity(
                                    IslandActivity.Audio(
                                        isPlaying = false,
                                        volumePercent = pct,
                                        ringerMode = if (pct == 0) RingerState.SILENT else RingerState.NORMAL,
                                        trackTitle = "Volume",
                                        artist = "",
                                        hasMediaControls = false,
                                    ),
                                    promoteToFront = true,
                                    autoHideAfterMillis = autoHideMs,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.BatteryChargingFull,
                            label = stringResource(R.string.demo_charging),
                            onClick = {
                                manager.upsertActivity(
                                    IslandActivity.Battery(
                                        levelPercent = 86,
                                        isCharging = true,
                                        chargeSource = ChargeSource.AC,
                                        temperatureTenthsC = 330,
                                    ),
                                    promoteToFront = true,
                                    autoHideAfterMillis = autoHideMs,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.Bluetooth,
                            label = stringResource(R.string.demo_bluetooth),
                            onClick = {
                                manager.upsertActivity(
                                    IslandActivity.Bluetooth(
                                        deviceName = "AirPods Pro",
                                        isConnected = true,
                                        batteryPercent = 92,
                                        deviceKind = BluetoothDeviceKind.HEADPHONES,
                                    ),
                                    promoteToFront = true,
                                    autoHideAfterMillis = autoHideMs,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.Face,
                            label = stringResource(R.string.demo_face_id),
                            onClick = {
                                manager.triggerFaceIdAlert(label = "Face ID")
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.Navigation,
                            label = stringResource(R.string.demo_navigation),
                            onClick = {
                                manager.upsertActivity(
                                    IslandActivity.Navigation(
                                        id = "demo_nav",
                                        maneuver = "Turn right on Main St",
                                        distanceText = "250 m",
                                        etaText = "6 min",
                                        direction = NavDirection.RIGHT,
                                    ),
                                    promoteToFront = true,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.SportsSoccer,
                            label = stringResource(R.string.demo_live_score),
                            onClick = {
                                manager.upsertActivity(
                                    IslandActivity.LiveScore(
                                        id = "demo_score",
                                        homeTeam = "ARS",
                                        awayTeam = "MCI",
                                        homeScore = "2",
                                        awayScore = "1",
                                        statusText = "74'",
                                        league = "Premier League",
                                    ),
                                    promoteToFront = true,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.CreditCard,
                            label = stringResource(R.string.demo_payment),
                            onClick = {
                                val index = demoCounter++
                                manager.upsertActivity(
                                    IslandActivity.Payment(
                                        id = "demo_payment_$index",
                                        merchant = "Blue Bottle Coffee",
                                        amountText = "$6.50",
                                        cardLabel = "Visa •••• 4242",
                                        approved = true,
                                    ),
                                    promoteToFront = true,
                                    autoHideAfterMillis = autoHideMs,
                                )
                            },
                        )

                        DemoChipButton(
                            icon = Icons.Rounded.Notifications,
                            label = stringResource(R.string.demo_notification),
                            onClick = {
                                val index = demoCounter++
                                val selfPkg = hostContext.packageName
                                AppIconCache.getOrLoadAppIcon(hostContext, selfPkg)
                                manager.upsertActivity(
                                    IslandActivity.Notification(
                                        id = "demo_notif_$index",
                                        appName = hostContext.getString(R.string.app_name),
                                        title = "Message #$index",
                                        body = "Dynamic Island v1.3.0 is ready.",
                                        packageName = selfPkg,
                                        iconKey = AppIconCache.appKey(selfPkg),
                                    ),
                                    promoteToFront = true,
                                    autoHideAfterMillis = autoHideMs,
                                )
                            },
                        )
                    }

                    OutlinedButton(
                        onClick = { manager.clearAllActivities() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.demo_clear_all))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    onOpenDndPolicyAccessSettings: () -> Unit,
) {
    val hostContext = LocalHostContext.current ?: LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manager = ActivityStackRegistry.manager
    val uiState by manager.state.collectAsState()
    val language = uiState.settings.language

    var dndPolicyGranted by remember { mutableStateOf(HeadsUpBlocker.hasPolicyAccess(hostContext)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dndPolicyGranted = HeadsUpBlocker.hasPolicyAccess(hostContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar with Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.title_settings),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Card 1: Pixel-Precise Position & Size + Reset to Default
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.section_pixel_layout),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.pixel_layout_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    PixelStepperControl(
                        label = stringResource(R.string.label_offset_x_px),
                        valuePx = uiState.settings.offsetXPx,
                        range = IslandSettings.MIN_OFFSET_X_PX..IslandSettings.MAX_OFFSET_X_PX,
                        onValueChange = { px ->
                            manager.updateSettings { it.copy(offsetXPx = px) }
                        },
                    )

                    PixelStepperControl(
                        label = stringResource(R.string.label_offset_y_px),
                        valuePx = uiState.settings.offsetYPx,
                        range = IslandSettings.MIN_OFFSET_Y_PX..IslandSettings.MAX_OFFSET_Y_PX,
                        onValueChange = { px ->
                            manager.updateSettings { it.copy(offsetYPx = px) }
                        },
                    )

                    PixelStepperControl(
                        label = stringResource(R.string.label_width_px),
                        valuePx = uiState.settings.compactWidthPx,
                        range = IslandSettings.MIN_WIDTH_PX..IslandSettings.MAX_WIDTH_PX,
                        onValueChange = { px ->
                            manager.updateSettings { it.copy(compactWidthPx = px) }
                        },
                    )

                    PixelStepperControl(
                        label = stringResource(R.string.label_height_px),
                        valuePx = uiState.settings.compactHeightPx,
                        range = IslandSettings.MIN_HEIGHT_PX..IslandSettings.MAX_HEIGHT_PX,
                        onValueChange = { px ->
                            manager.updateSettings { it.copy(compactHeightPx = px) }
                        },
                    )

                    OutlinedButton(
                        onClick = { ActivityStackRegistry.resetPixelLayout(hostContext) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_reset_layout))
                    }
                }
            }

            // Card 2: Notification Popups (Heads-Up Blocker via DND Policy Access)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.section_popup_blocking),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    SettingSwitchRow(
                        title = stringResource(R.string.label_block_popups),
                        subtitle = stringResource(R.string.label_block_popups_desc),
                        checked = uiState.settings.blockNotificationPopups && dndPolicyGranted,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (!HeadsUpBlocker.hasPolicyAccess(hostContext)) {
                                    onOpenDndPolicyAccessSettings()
                                } else {
                                    manager.updateSettings { it.copy(blockNotificationPopups = true) }
                                    HeadsUpBlocker.enable(hostContext)
                                }
                            } else {
                                manager.updateSettings { it.copy(blockNotificationPopups = false) }
                                HeadsUpBlocker.disableAndRestore(hostContext)
                            }
                        },
                    )

                    if (!dndPolicyGranted) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.block_popups_permission_needed),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFF9F0A),
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            OutlinedButton(onClick = onOpenDndPolicyAccessSettings) {
                                Text(stringResource(R.string.perm_btn_enable))
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.block_popups_limitations),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Card 3: Appearance & Behavior (Matte Black default, Optional Frosted Glass, Idle Hide, Haptics, Key Line)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BlurOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.section_appearance),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    SettingSwitchRow(
                        title = stringResource(R.string.label_glass_mode),
                        subtitle = stringResource(R.string.label_glass_mode_desc),
                        checked = uiState.settings.glassMode,
                        onCheckedChange = { enabled ->
                            manager.updateSettings { it.copy(glassMode = enabled) }
                        },
                    )

                    SettingSwitchRow(
                        title = stringResource(R.string.label_hide_when_idle),
                        subtitle = stringResource(R.string.label_hide_when_idle_desc),
                        checked = uiState.settings.hideWhenIdle,
                        onCheckedChange = { enabled ->
                            manager.updateSettings { it.copy(hideWhenIdle = enabled) }
                        },
                    )

                    Column {
                        Text(
                            text = stringResource(
                                R.string.label_auto_hide_delay,
                                PersianFormatters.formatDigits(uiState.settings.autoHideSeconds.toString(), language)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = uiState.settings.autoHideSeconds.toFloat(),
                            onValueChange = { value ->
                                manager.updateSettings { it.copy(autoHideSeconds = value.roundToInt()) }
                            },
                            valueRange = IslandSettings.MIN_AUTO_HIDE_SEC.toFloat()..IslandSettings.MAX_AUTO_HIDE_SEC.toFloat(),
                        )
                    }

                    SettingSwitchRow(
                        title = stringResource(R.string.label_haptic_feedback),
                        subtitle = null,
                        checked = uiState.settings.hapticEnabled,
                        onCheckedChange = { enabled ->
                            manager.updateSettings { it.copy(hapticEnabled = enabled) }
                        },
                    )

                    Column {
                        val glowPercent = (uiState.settings.glowIntensity * 100f).roundToInt()
                        Text(
                            text = stringResource(
                                R.string.label_glow_intensity,
                                PersianFormatters.formatPercent(glowPercent, language)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = uiState.settings.glowIntensity,
                            onValueChange = { value ->
                                manager.updateSettings { it.copy(glowIntensity = value) }
                            },
                            valueRange = 0f..1f,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLanguageSelector(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.clickable { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = stringResource(R.string.cd_language_selector),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = currentLanguage.tag.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            AppLanguage.entries.forEach { lang ->
                DropdownMenuItem(
                    text = { Text(lang.nativeName) },
                    trailingIcon = if (lang == currentLanguage) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelectLanguage(lang)
                    },
                )
            }
        }
    }
}

@Composable
private fun DemoChipButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun PixelStepperControl(
    label: String,
    valuePx: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
) {
    var textValue by remember { mutableStateOf(valuePx.toString()) }

    LaunchedEffect(valuePx) {
        val parsed = textValue.toIntOrNull()
        if (parsed != valuePx) {
            textValue = valuePx.toString()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledTonalIconButton(
                    onClick = { onValueChange((valuePx - 1).coerceIn(range)) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "-1 px", modifier = Modifier.size(16.dp))
                }
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { raw ->
                        val filtered = raw.filterIndexed { idx, ch ->
                            ch.isDigit() || (ch == '-' && idx == 0 && range.first < 0)
                        }
                        textValue = filtered
                        filtered.toIntOrNull()?.let { parsed ->
                            onValueChange(parsed.coerceIn(range))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text(stringResource(R.string.unit_px), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.width(96.dp),
                )
                FilledTonalIconButton(
                    onClick = { onValueChange((valuePx + 1).coerceIn(range)) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "+1 px", modifier = Modifier.size(16.dp))
                }
            }
        }
        Slider(
            value = valuePx.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(range)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) Color(0xFF30D158) else Color(0xFFFF9F0A),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onClick) {
                Text(buttonLabel)
            }
        } else {
            Text(
                text = stringResource(R.string.perm_status_active),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF30D158),
            )
        }
    }
}

private fun hasPostNotificationsPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun hasBluetoothConnectPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    val target = ComponentName(context, IslandNotificationListenerService::class.java)
        .flattenToString()
    return flat.split(':').any { it.equals(target, ignoreCase = true) }
}