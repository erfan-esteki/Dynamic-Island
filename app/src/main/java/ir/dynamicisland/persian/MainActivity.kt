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
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.rendering.resolveGooeyRenderTier
import ir.dynamicisland.persian.service.DynamicIslandService
import ir.dynamicisland.persian.service.IslandNotificationListenerService
import ir.dynamicisland.persian.state.ActivityStackRegistry
import ir.dynamicisland.persian.ui.island.DynamicIslandView
import ir.dynamicisland.persian.ui.theme.DynamicIslandTheme
import ir.dynamicisland.persian.util.PersianFormatters
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private var notificationPermissionGranted by mutableStateOf(false)

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationPermissionGranted = granted
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        notificationPermissionGranted = hasPostNotificationsPermission(this)

        setContent {
            DynamicIslandTheme {
                MainScreen(
                    notificationGranted = notificationPermissionGranted,
                    onRefreshNotificationPermission = {
                        notificationPermissionGranted = hasPostNotificationsPermission(this)
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenOverlaySettings = { openOverlayPermissionSettings() },
                    onOpenNotificationListenerSettings = { openNotificationListenerSettings() },
                    onStartService = {
                        if (Settings.canDrawOverlays(this)) {
                            DynamicIslandService.start(this)
                        } else {
                            openOverlayPermissionSettings()
                        }
                    },
                    onStopService = { DynamicIslandService.stop(this) },
                )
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

@Composable
private fun MainScreen(
    notificationGranted: Boolean,
    onRefreshNotificationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manager = ActivityStackRegistry.manager
    val uiState by manager.state.collectAsState()
    val renderTier = remember { resolveGooeyRenderTier() }

    var canDrawOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var listenerEnabled by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var demoCounter by remember { mutableIntStateOf(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlay = Settings.canDrawOverlays(context)
                listenerEnabled = isNotificationListenerEnabled(context)
                onRefreshNotificationPermission()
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
            Text(
                text = "جزیره پویا فارسی",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "پیش‌نمایش زنده (کشیدن به پایین یا نگه‌داشتن: بازشدن • کشیدن به بالا: جمع‌شدن/بلعیدن)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DynamicIslandView(
                        state = uiState,
                        onToggleExpand = { manager.toggleExpanded() },
                        onCollapse = { manager.setExpanded(false) },
                        onCycleStack = { step -> manager.cyclePrimaryActivity(step) },
                        onFocusActivity = { id -> manager.focusActivity(id) },
                        onDismissActivity = { id -> manager.removeActivity(id) },
                        onToggleCardMode = { manager.toggleExpandedCardMode() },
                        renderTier = renderTier,
                    )
                }
            }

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
                    Text("شروع جزیره پویا")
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
                    Text("توقف سرویس")
                }
            }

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
                            text = "موتور Gooey، لبه مایع و افکت Genie فعال",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${renderTier.persianName} (${renderTier.technicalSummary})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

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
                        text = "مجوزها",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    PermissionRow(
                        title = "نمایش روی سایر برنامه‌ها (الزامی)",
                        granted = canDrawOverlay,
                        buttonLabel = "تنظیم مجوز",
                        onClick = onOpenOverlaySettings,
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionRow(
                            title = "اعلان سرویس پس‌زمینه",
                            granted = notificationGranted,
                            buttonLabel = "درخواست",
                            onClick = onRequestNotificationPermission,
                        )
                    }

                    PermissionRow(
                        title = "دسترسی به اعلان‌ها (اختیاری)",
                        granted = listenerEnabled,
                        buttonLabel = "فعال‌سازی",
                        onClick = onOpenNotificationListenerSettings,
                    )
                }
            }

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
                        text = "تنظیمات نمایش و لمس",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "نمای کارت‌های بازشده",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val isStack = uiState.settings.expandedCardMode == ExpandedCardMode.STACK
                            if (isStack) {
                                FilledTonalButton(
                                    onClick = {
                                        manager.updateSettings { it.copy(expandedCardMode = ExpandedCardMode.STACK) }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Layers, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(ExpandedCardMode.STACK.persianLabel)
                                }
                                OutlinedButton(
                                    onClick = {
                                        manager.updateSettings { it.copy(expandedCardMode = ExpandedCardMode.CAROUSEL) }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.ViewCarousel, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(ExpandedCardMode.CAROUSEL.persianLabel)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        manager.updateSettings { it.copy(expandedCardMode = ExpandedCardMode.STACK) }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Layers, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(ExpandedCardMode.STACK.persianLabel)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        manager.updateSettings { it.copy(expandedCardMode = ExpandedCardMode.CAROUSEL) }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.ViewCarousel, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(ExpandedCardMode.CAROUSEL.persianLabel)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "لبه مایع و قطره‌ای (Liquify Drips)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = uiState.settings.liquifyDripsEnabled,
                            onCheckedChange = { enabled ->
                                manager.updateSettings { it.copy(liquifyDripsEnabled = enabled) }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "بازخورد لرزشی (Haptic)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = uiState.settings.hapticEnabled,
                            onCheckedChange = { enabled ->
                                manager.updateSettings { it.copy(hapticEnabled = enabled) }
                            }
                        )
                    }

                    Column {
                        Text(
                            text = "فاصله از بالای صفحه: ${PersianFormatters.toPersianDigits(uiState.settings.topOffsetDp.toString())} dp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = uiState.settings.topOffsetDp.toFloat(),
                            onValueChange = { value ->
                                manager.updateSettings { it.copy(topOffsetDp = value.roundToInt()) }
                            },
                            valueRange = 0f..48f,
                        )
                    }

                    Column {
                        val glowPercent = (uiState.settings.glowIntensity * 100f).roundToInt()
                        Text(
                            text = "شدت درخشش لبه: ${PersianFormatters.formatPercent(glowPercent)}",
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
                            text = "آزمایش پشته فعالیت‌های زنده",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                manager.startCountdownTimer(
                                    id = "demo_timer",
                                    label = "تایمر تمرکز",
                                    durationSeconds = 90L,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تایمر")
                        }

                        OutlinedButton(
                            onClick = {
                                val index = demoCounter++
                                manager.upsertActivity(
                                    IslandActivity.Notification(
                                        id = "demo_notif_$index",
                                        appName = "پیام‌رسان",
                                        title = "پیام جدید ${PersianFormatters.toPersianDigits(index.toString())}",
                                        body = "سلام! جزیره پویا عالی کار می‌کند.",
                                    ),
                                    promoteToFront = true
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اعلان آزمایشی")
                        }
                    }
                }
            }
        }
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
                tint = if (granted) Color(0xFF22C55E) else Color(0xFFF59E0B),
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
                text = "فعال",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF22C55E),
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

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    val target = ComponentName(context, IslandNotificationListenerService::class.java)
        .flattenToString()
    return flat.split(':').any { it.equals(target, ignoreCase = true) }
}