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
import android.database.ContentObserver
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import ir.dynamicisland.persian.model.BluetoothDeviceKind
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.model.VolumeStreamKind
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
                emitFromIntent(intent, isInitialSticky = isInitialStickyBroadcast)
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

        if (isInitialSticky) return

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
            lowTransition -> {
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
            isCharging &&
                stackManager.state.value.activities.any { it.id == IslandActivity.Battery.ID } -> {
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

/**
 * Monitors both:
 * 1) Live hardware volume changes across active audio streams (STREAM_VOICE_CALL / BLUETOOTH_SCO
 *    during phone/VoIP calls, STREAM_MUSIC normally, plus RING and ALARM), combining
 *    RECEIVER_EXPORTED system broadcasts, a Settings.System ContentObserver, and fallback polling
 *    so the Volume island NEVER freezes or gets stuck on a stale percentage.
 * 2) Active media sessions (Now Playing title, artist, album art, live track progress, controls).
 */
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
    private var observerRegistered = false
    private var pollJob: Job? = null
    private var lastMediaSnapshot: MediaSnapshot? = null
    private var activeController: MediaController? = null

    private val lastStreamVolumes = mutableMapOf<Int, Int>()
    private var lastRingerMode: Int? = null
    private var lastDisplayedStream: Int = AudioManager.STREAM_MUSIC

    private data class MediaSnapshot(
        val isPlaying: Boolean,
        val trackTitle: String,
        val artist: String,
        val packageName: String?,
        val elapsedSeconds: Long,
        val durationSeconds: Long,
    )

    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            detectAndEmitStreamVolumeChange(reportedStream = null, reportedValue = -1)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (isInitialStickyBroadcast) return
            when (intent?.action) {
                ACTION_VOLUME_CHANGED -> {
                    val stream = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
                    val newVal = intent.getIntExtra(EXTRA_VOLUME_STREAM_VALUE, -1)
                    val prevVal = intent.getIntExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, -1)
                    // Emit whenever the volume changed OR user hit min/max boundary during active interaction
                    if (stream >= 0) {
                        detectAndEmitStreamVolumeChange(
                            reportedStream = stream,
                            reportedValue = newVal,
                            forceEmit = newVal != prevVal || newVal == 0 || newVal == readMaxVolume(stream),
                        )
                    } else {
                        detectAndEmitStreamVolumeChange(reportedStream = null, reportedValue = -1)
                    }
                }
                ACTION_STREAM_MUTE_CHANGED -> {
                    val stream = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, resolvePreferredStream())
                    detectAndEmitStreamVolumeChange(
                        reportedStream = stream,
                        reportedValue = -1,
                        forceEmit = true,
                    )
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val am = audioManager ?: return
                    val currentRinger = am.ringerMode
                    if (lastRingerMode != null && currentRinger != lastRingerMode) {
                        lastRingerMode = currentRinger
                        val stream = if (isVoiceCallActive()) {
                            AudioManager.STREAM_VOICE_CALL
                        } else {
                            AudioManager.STREAM_RING
                        }
                        emitVolumeActivity(stream = stream, explicitValue = -1)
                    } else {
                        lastRingerMode = currentRinger
                    }
                }
            }
        }
    }

    fun start() {
        if (registered) return
        snapshotInitialVolumes()

        val filter = IntentFilter().apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(ACTION_VOLUME_CHANGED)
            addAction(ACTION_STREAM_MUTE_CHANGED)
        }
        // System volume broadcasts require RECEIVER_EXPORTED on Android 13+ (API 33+)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        registered = true

        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver
            )
            observerRegistered = true
        }

        emitMediaState(promote = false)

        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                // Safety fallback: catch hardware volume changes even on restrictive OEMs
                detectAndEmitStreamVolumeChange(reportedStream = null, reportedValue = -1)
                emitMediaState(promote = false)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        lastMediaSnapshot = null
        activeController = null
        lastStreamVolumes.clear()
        lastRingerMode = null
        stackManager.removeActivity(IslandActivity.Audio.ID)
        stackManager.removeActivity(IslandActivity.Volume.ID)

        if (observerRegistered) {
            runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
            observerRegistered = false
        }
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
        val stream = resolvePreferredStream()
        try {
            val isMuted = am.isStreamMute(stream) || am.getStreamVolume(stream) == 0
            am.adjustStreamVolume(
                stream,
                if (isMuted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE,
                0
            )
        } catch (ignored: SecurityException) {
            // Restricted by Do Not Disturb policy on some OEMs
        }
        emitVolumeActivity(stream = stream, explicitValue = -1)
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
                delay(220L)
                emitMediaState(promote = false)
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
            delay(280L)
            emitMediaState(promote = false)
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
            delay(280L)
            emitMediaState(promote = false)
        }
    }

    private fun snapshotInitialVolumes() {
        val am = audioManager ?: return
        lastStreamVolumes.clear()
        for (stream in TRACKED_STREAMS) {
            runCatching {
                lastStreamVolumes[stream] = am.getStreamVolume(stream)
            }
        }
        lastRingerMode = am.ringerMode
    }

    private fun isVoiceCallActive(): Boolean {
        val am = audioManager
        val audioModeInCall = am != null && (
            am.mode == AudioManager.MODE_IN_CALL ||
                am.mode == AudioManager.MODE_IN_COMMUNICATION
            )
        val hasActiveCallActivity = stackManager.state.value.activities.any {
            it is IslandActivity.Call
        }
        return audioModeInCall || hasActiveCallActivity
    }

    private fun resolvePreferredStream(): Int {
        return if (isVoiceCallActive()) {
            if (lastDisplayedStream == STREAM_BLUETOOTH_SCO) {
                STREAM_BLUETOOTH_SCO
            } else {
                AudioManager.STREAM_VOICE_CALL
            }
        } else {
            AudioManager.STREAM_MUSIC
        }
    }

    private fun readMaxVolume(stream: Int): Int {
        val am = audioManager ?: return 1
        return runCatching { am.getStreamMaxVolume(stream) }.getOrDefault(1).coerceAtLeast(1)
    }

    private fun detectAndEmitStreamVolumeChange(
        reportedStream: Int?,
        reportedValue: Int,
        forceEmit: Boolean = false,
    ) {
        val am = audioManager ?: return

        if (reportedStream != null && reportedStream in TRACKED_STREAMS) {
            val maxVol = readMaxVolume(reportedStream)
            val currentVol = if (reportedValue in 0..maxVol) {
                reportedValue
            } else {
                runCatching { am.getStreamVolume(reportedStream) }.getOrDefault(0).coerceIn(0, maxVol)
            }
            val prevVol = lastStreamVolumes[reportedStream]
            lastStreamVolumes[reportedStream] = currentVol

            if (forceEmit || (prevVol != null && prevVol != currentVol)) {
                emitVolumeActivity(stream = reportedStream, explicitValue = currentVol)
            }
            return
        }

        // No explicit stream provided (e.g. ContentObserver or fallback poll):
        // Check active call streams first when on a call, then music/ring/alarm.
        val orderedStreams = if (isVoiceCallActive()) {
            listOf(
                AudioManager.STREAM_VOICE_CALL,
                STREAM_BLUETOOTH_SCO,
                AudioManager.STREAM_MUSIC,
                AudioManager.STREAM_RING,
                AudioManager.STREAM_ALARM,
            )
        } else {
            listOf(
                AudioManager.STREAM_MUSIC,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.STREAM_RING,
                AudioManager.STREAM_ALARM,
                STREAM_BLUETOOTH_SCO,
            )
        }

        var changedStream: Int? = null
        var changedValue = -1
        for (stream in orderedStreams) {
            val cur = runCatching { am.getStreamVolume(stream) }.getOrNull() ?: continue
            val prev = lastStreamVolumes[stream]
            lastStreamVolumes[stream] = cur
            if (changedStream == null && prev != null && prev != cur) {
                changedStream = stream
                changedValue = cur
            }
        }

        if (changedStream != null) {
            emitVolumeActivity(stream = changedStream, explicitValue = changedValue)
        }
    }

    private fun emitVolumeActivity(stream: Int, explicitValue: Int) {
        val am = audioManager ?: return
        val maxVol = readMaxVolume(stream)
        val curVol = if (explicitValue in 0..maxVol) {
            explicitValue
        } else {
            runCatching { am.getStreamVolume(stream) }.getOrDefault(0).coerceIn(0, maxVol)
        }
        lastStreamVolumes[stream] = curVol
        lastDisplayedStream = stream

        val ringer = when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            else -> RingerState.NORMAL
        }
        val streamKind = when (stream) {
            AudioManager.STREAM_VOICE_CALL, STREAM_BLUETOOTH_SCO -> VolumeStreamKind.VOICE_CALL
            AudioManager.STREAM_RING -> VolumeStreamKind.RING
            AudioManager.STREAM_ALARM -> VolumeStreamKind.ALARM
            else -> VolumeStreamKind.MEDIA
        }

        val percent = computeVolumePercent(current = curVol, max = maxVol)
        val muted = curVol == 0 ||
            (streamKind != VolumeStreamKind.VOICE_CALL && runCatching { am.isStreamMute(stream) }.getOrDefault(false))

        val hudDurationMs = (stackManager.state.value.settings.autoHideSeconds * 1_000L)
            .coerceIn(2_400L, 3_200L)

        stackManager.upsertActivity(
            IslandActivity.Volume(
                volumePercent = if (muted) 0 else percent,
                streamKind = streamKind,
                isMuted = muted,
                ringerMode = ringer,
            ),
            promoteToFront = true,
            autoHideAfterMillis = hudDurationMs,
        )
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

    private fun emitMediaState(promote: Boolean) {
        val am = audioManager ?: return
        val controller = resolveActiveMediaController()
        val metadata = controller?.metadata
        val playbackState = controller?.playbackState
        val controllerPlaying = playbackState?.state == PlaybackState.STATE_PLAYING
        val isPlaying = controllerPlaying || am.isMusicActive

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
        val mediaPkg = controller?.packageName

        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val rawPosMs = playbackState?.position?.coerceAtLeast(0L) ?: 0L
        val livePosMs = if (controllerPlaying && playbackState != null && playbackState.lastPositionUpdateTime > 0L) {
            val delta = (SystemClock.elapsedRealtime() - playbackState.lastPositionUpdateTime).coerceAtLeast(0L)
            (rawPosMs + (delta * playbackState.playbackSpeed).toLong()).coerceAtLeast(0L)
        } else {
            rawPosMs
        }
        val clampedPosMs = if (durationMs > 0L) livePosMs.coerceAtMost(durationMs) else livePosMs
        val progress = if (durationMs > 0L) (clampedPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        val elapsedSec = clampedPosMs / 1_000L
        val durationSec = durationMs / 1_000L

        val resolvedTitle = title.ifBlank { "Now Playing" }

        val snapshot = MediaSnapshot(
            isPlaying = isPlaying,
            trackTitle = resolvedTitle,
            artist = artist,
            packageName = mediaPkg,
            elapsedSeconds = elapsedSec,
            durationSeconds = durationSec,
        )

        val wasPlaying = lastMediaSnapshot?.isPlaying == true
        if (!promote && snapshot == lastMediaSnapshot) return
        lastMediaSnapshot = snapshot

        val autoHideMs = stackManager.state.value.settings.autoHideSeconds * 1_000L

        if (!isPlaying) {
            if (wasPlaying && stackManager.state.value.activities.any { it.id == IslandActivity.Audio.ID }) {
                val existing = stackManager.state.value.activities
                    .filterIsInstance<IslandActivity.Audio>()
                    .firstOrNull()
                if (existing != null) {
                    stackManager.upsertActivity(
                        existing.copy(
                            isPlaying = false,
                            progressFraction = progress,
                            elapsedSeconds = elapsedSec,
                            durationSeconds = durationSec,
                        ),
                        promoteToFront = false,
                        autoHideAfterMillis = autoHideMs,
                    )
                }
            }
            return
        }

        var artKey: String? = null
        val artBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (artBitmap != null && !artBitmap.isRecycled) {
            val key = "media_art_${mediaPkg ?: "sys"}_${resolvedTitle.hashCode()}"
            AppIconCache.putBitmap(key, artBitmap)
            artKey = key
        }
        val iconKey = mediaPkg?.let {
            AppIconCache.getOrLoadAppIcon(context, it)
            AppIconCache.appKey(it)
        }

        val maxVol = readMaxVolume(AudioManager.STREAM_MUSIC)
        val curVol = runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
        val volPercent = computeVolumePercent(curVol, maxVol)
        val ringer = when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            else -> RingerState.NORMAL
        }

        stackManager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = true,
                volumePercent = volPercent,
                ringerMode = ringer,
                trackTitle = resolvedTitle,
                artist = artist,
                progressFraction = progress,
                elapsedSeconds = elapsedSec,
                durationSeconds = durationSec,
                packageName = mediaPkg,
                iconKey = iconKey,
                albumArtKey = artKey,
                hasMediaControls = true,
            ),
            promoteToFront = promote || !wasPlaying,
            autoHideAfterMillis = null,
        )
    }

    companion object {
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val ACTION_STREAM_MUTE_CHANGED = "android.media.STREAM_MUTE_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
        private const val EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE"
        private const val STREAM_BLUETOOTH_SCO = 6

        private val TRACKED_STREAMS = intArrayOf(
            AudioManager.STREAM_VOICE_CALL,
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_RING,
            AudioManager.STREAM_ALARM,
            STREAM_BLUETOOTH_SCO,
        )

        fun computeVolumePercent(current: Int, max: Int): Int {
            val safeMax = max.coerceAtLeast(1)
            val safeCur = current.coerceIn(0, safeMax)
            return ((safeCur * 100f) / safeMax).roundToInt().coerceIn(0, 100)
        }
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
