package ir.dynamicisland.persian.monitor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import ir.dynamicisland.persian.model.BluetoothDeviceKind
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.service.IslandNotificationListenerService
import ir.dynamicisland.persian.state.ActivityStackManager
import ir.dynamicisland.persian.util.AppIconCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class BatteryMonitor(
    private val context: Context,
    private val stackManager: ActivityStackManager,
) {
    private var registered = false
    private var wasCharging: Boolean? = null
    private var warnedLowBattery = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                emitFromIntent(intent, isInitialSticky = false)
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        registered = true
        if (sticky != null) {
            emitFromIntent(sticky, isInitialSticky = true)
        }
    }

    fun stop() {
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (ignored: IllegalArgumentException) {
            // Receiver already unregistered
        }
        registered = false
        wasCharging = null
        warnedLowBattery = false
        stackManager.removeActivity(IslandActivity.Battery.ID)
    }

    private fun emitFromIntent(intent: Intent, isInitialSticky: Boolean) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) {
            ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        } else {
            readCapacityFallback()
        }

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val source = when {
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> ChargeSource.AC
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> ChargeSource.USB
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> ChargeSource.WIRELESS
            else -> ChargeSource.NONE
        }

        val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300)
        val plugInTransition = isCharging && wasCharging == false
        val unplugTransition = !isCharging && wasCharging == true
        val lowTransition = !isCharging && percent <= 20 && !warnedLowBattery
        if (percent > 22 || isCharging) {
            warnedLowBattery = false
        }
        wasCharging = isCharging

        val autoHideMs = stackManager.state.value.settings.autoHideSeconds * 1_000L

        when {
            plugInTransition -> {
                stackManager.upsertActivity(
                    IslandActivity.Battery(
                        levelPercent = percent,
                        isCharging = true,
                        chargeSource = source,
                        temperatureTenthsC = temp,
                    ),
                    promoteToFront = true,
                    autoHideAfterMillis = autoHideMs,
                )
            }
            unplugTransition -> {
                stackManager.removeActivity(IslandActivity.Battery.ID)
            }
            lowTransition && !isInitialSticky -> {
                warnedLowBattery = true
                stackManager.upsertActivity(
                    IslandActivity.Battery(
                        levelPercent = percent,
                        isCharging = false,
                        chargeSource = ChargeSource.NONE,
                        temperatureTenthsC = temp,
                    ),
                    promoteToFront = true,
                    autoHideAfterMillis = autoHideMs,
                )
            }
            isCharging && !isInitialSticky &&
                stackManager.state.value.activities.any { it.id == IslandActivity.Battery.ID } -> {
                // Live-update percentage while charging card is still visible
                stackManager.upsertActivity(
                    IslandActivity.Battery(
                        levelPercent = percent,
                        isCharging = true,
                        chargeSource = source,
                        temperatureTenthsC = temp,
                    ),
                    promoteToFront = false,
                    autoHideAfterMillis = autoHideMs,
                )
            }
        }
    }

    private fun readCapacityFallback(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
        return cap.coerceIn(0, 100)
    }
}

class AudioMonitor(
    private val context: Context,
    private val stackManager: ActivityStackManager,
    private val scope: CoroutineScope,
) {
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mediaSessionManager: MediaSessionManager? =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private var registered = false
    private var pollJob: Job? = null
    private var lastSnapshot: AudioSnapshot? = null
    private var activeController: MediaController? = null

    private data class AudioSnapshot(
        val isPlaying: Boolean,
        val volumePercent: Int,
        val ringerState: RingerState,
        val trackTitle: String,
        val artist: String,
        val packageName: String?,
    )

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            emitCurrentState(promote = true, isEvent = true)
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(ACTION_VOLUME_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        registered = true
        emitCurrentState(promote = false, isEvent = false)

        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(1_500L)
                emitCurrentState(promote = false, isEvent = false)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        lastSnapshot = null
        activeController = null
        stackManager.removeActivity(IslandActivity.Audio.ID)
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (ignored: IllegalArgumentException) {
            // Receiver already unregistered
        }
        registered = false
    }

    fun toggleMute() {
        val am = audioManager ?: return
        try {
            val isMuted = am.isStreamMute(AudioManager.STREAM_MUSIC) ||
                am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (isMuted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE,
                0
            )
        } catch (ignored: SecurityException) {
            // Restricted by Do Not Disturb policy on some OEMs
        }
        emitCurrentState(promote = true, isEvent = true)
    }

    fun playPause() {
        val controller = resolveActiveMediaController()
        if (controller != null) {
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            runCatching {
                if (playing) controller.transportControls.pause()
                else controller.transportControls.play()
            }
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        // Optimistically toggle demo or active audio card state immediately
        val current = stackManager.state.value.activities
            .filterIsInstance<IslandActivity.Audio>()
            .firstOrNull()
        if (current != null && controller == null) {
            val nextPlaying = !current.isPlaying
            val autoHideMs = if (nextPlaying) null else stackManager.state.value.settings.autoHideSeconds * 1_000L
            stackManager.upsertActivity(
                current.copy(isPlaying = nextPlaying),
                promoteToFront = false,
                autoHideAfterMillis = autoHideMs,
            )
        } else {
            scope.launch {
                delay(250L)
                emitCurrentState(promote = false, isEvent = true)
            }
        }
    }

    fun skipNext() {
        val controller = resolveActiveMediaController()
        if (controller != null) {
            runCatching { controller.transportControls.skipToNext() }
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        scope.launch {
            delay(300L)
            emitCurrentState(promote = false, isEvent = true)
        }
    }

    fun skipPrevious() {
        val controller = resolveActiveMediaController()
        if (controller != null) {
            runCatching { controller.transportControls.skipToPrevious() }
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        scope.launch {
            delay(300L)
            emitCurrentState(promote = false, isEvent = true)
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun resolveActiveMediaController(): MediaController? {
        val msm = mediaSessionManager ?: return null
        val listenerComponent = ComponentName(context, IslandNotificationListenerService::class.java)
        val sessions = runCatching { msm.getActiveSessions(listenerComponent) }.getOrNull()
            ?: return null
        val playing = sessions.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        }
        val selected = playing ?: sessions.firstOrNull()
        activeController = selected
        return selected
    }

    private fun emitCurrentState(promote: Boolean, isEvent: Boolean) {
        val am = audioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val volPercent = ((curVol * 100f) / maxVol).roundToInt().coerceIn(0, 100)
        val ringer = when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            else -> RingerState.NORMAL
        }

        val controller = resolveActiveMediaController()
        val metadata = controller?.metadata
        val controllerPlaying = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
        val isPlaying = controllerPlaying || am.isMusicActive

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
        val mediaPkg = controller?.packageName

        var artKey: String? = null
        val artBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (artBitmap != null && !artBitmap.isRecycled) {
            val key = "media_art_${mediaPkg ?: "sys"}_${title.hashCode()}"
            AppIconCache.putBitmap(key, artBitmap)
            artKey = key
        }
        val iconKey = mediaPkg?.let {
            AppIconCache.getOrLoadAppIcon(context, it)
            AppIconCache.appKey(it)
        }

        val resolvedTitle = when {
            title.isNotBlank() -> title
            isPlaying -> "Now Playing"
            else -> "Volume"
        }

        val snapshot = AudioSnapshot(
            isPlaying = isPlaying,
            volumePercent = volPercent,
            ringerState = ringer,
            trackTitle = resolvedTitle,
            artist = artist,
            packageName = mediaPkg,
        )

        val wasPlaying = lastSnapshot?.isPlaying == true
        if (!promote && !isEvent && snapshot == lastSnapshot) return
        lastSnapshot = snapshot

        val autoHideMs = stackManager.state.value.settings.autoHideSeconds * 1_000L

        if (!isPlaying && !isEvent) {
            // Music just stopped playing: keep briefly with auto-hide, never pin while idle
            if (wasPlaying && stackManager.state.value.activities.any { it.id == IslandActivity.Audio.ID }) {
                stackManager.upsertActivity(
                    IslandActivity.Audio(
                        isPlaying = false,
                        volumePercent = volPercent,
                        ringerMode = ringer,
                        trackTitle = resolvedTitle,
                        artist = artist,
                        packageName = mediaPkg,
                        iconKey = iconKey,
                        albumArtKey = artKey,
                        hasMediaControls = controller != null,
                    ),
                    promoteToFront = false,
                    autoHideAfterMillis = autoHideMs,
                )
            }
            return
        }

        stackManager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = isPlaying,
                volumePercent = volPercent,
                ringerMode = ringer,
                trackTitle = resolvedTitle,
                artist = artist,
                packageName = mediaPkg,
                iconKey = iconKey,
                albumArtKey = artKey,
                hasMediaControls = controller != null || isPlaying,
            ),
            promoteToFront = promote || (isPlaying && !wasPlaying),
            autoHideAfterMillis = if (isPlaying) null else autoHideMs,
        )
    }

    companion object {
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    }
}

class BluetoothMonitor(
    private val context: Context,
    private val stackManager: ActivityStackManager,
) {
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
            if (device == null) return

            val connected = when (action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> true
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
                else -> return
            }

            val deviceName = readDeviceNameSafely(device)
            val deviceKind = readDeviceKindSafely(device)
            val batteryLevel = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1).takeIf { it in 0..100 }
            val autoHideMs = stackManager.state.value.settings.autoHideSeconds * 1_000L

            stackManager.upsertActivity(
                IslandActivity.Bluetooth(
                    id = IslandActivity.Bluetooth.ID,
                    deviceName = deviceName,
                    isConnected = connected,
                    batteryPercent = batteryLevel,
                    deviceKind = deviceKind,
                ),
                promoteToFront = true,
                autoHideAfterMillis = autoHideMs,
            )
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        registered = true
    }

    fun stop() {
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (ignored: IllegalArgumentException) {
            // Receiver already unregistered
        }
        registered = false
        stackManager.removeActivity(IslandActivity.Bluetooth.ID)
    }

    @SuppressLint("MissingPermission")
    private fun readDeviceNameSafely(device: BluetoothDevice): String {
        if (!hasBluetoothConnectPermission()) return "Bluetooth Device"
        return runCatching { device.name?.takeIf { it.isNotBlank() } }.getOrNull() ?: "Bluetooth Device"
    }

    @SuppressLint("MissingPermission")
    private fun readDeviceKindSafely(device: BluetoothDevice): BluetoothDeviceKind {
        if (!hasBluetoothConnectPermission()) return BluetoothDeviceKind.GENERIC
        val majorClass = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
        val deviceClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
        return when {
            deviceClass == BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER ||
                deviceClass == BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO -> BluetoothDeviceKind.SPEAKER
            majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO -> BluetoothDeviceKind.HEADPHONES
            majorClass == BluetoothClass.Device.Major.WEARABLE -> BluetoothDeviceKind.WATCH
            else -> BluetoothDeviceKind.GENERIC
        }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private companion object {
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}