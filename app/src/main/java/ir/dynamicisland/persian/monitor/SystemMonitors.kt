package ir.dynamicisland.persian.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.state.ActivityStackManager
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

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                emitFromIntent(intent)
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
            emitFromIntent(sticky)
        } else {
            emitFromBatteryManager()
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
        stackManager.removeActivity(IslandActivity.Battery.ID)
    }

    private fun emitFromIntent(intent: Intent) {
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
        wasCharging = isCharging
        if (isCharging || percent <= 20) {
            stackManager.upsertActivity(
                IslandActivity.Battery(
                    levelPercent = percent,
                    isCharging = isCharging,
                    chargeSource = source,
                    temperatureTenthsC = temp,
                ),
                promoteToFront = plugInTransition
            )
        } else {
            stackManager.removeActivity(IslandActivity.Battery.ID)
        }
    }

    private fun emitFromBatteryManager() {
        val percent = readCapacityFallback()
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val isCharging = bm?.isCharging ?: false
        wasCharging = isCharging
        if (isCharging || percent <= 20) {
            stackManager.upsertActivity(
                IslandActivity.Battery(
                    levelPercent = percent,
                    isCharging = isCharging,
                    chargeSource = if (isCharging) ChargeSource.AC else ChargeSource.NONE,
                ),
                promoteToFront = false
            )
        } else {
            stackManager.removeActivity(IslandActivity.Battery.ID)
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

    private var registered = false
    private var pollJob: Job? = null
    private var lastSnapshot: AudioSnapshot? = null
    private var idleRemovalJob: Job? = null

    private data class AudioSnapshot(
        val isPlaying: Boolean,
        val volumePercent: Int,
        val ringerState: RingerState,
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
        emitCurrentState(promote = false)

        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(2_000L)
                emitCurrentState(promote = false)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        idleRemovalJob?.cancel()
        idleRemovalJob = null
        lastSnapshot = null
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

    private fun emitCurrentState(promote: Boolean, isEvent: Boolean = false) {
        val am = audioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val volPercent = ((curVol * 100f) / maxVol).roundToInt().coerceIn(0, 100)
        val isPlaying = am.isMusicActive
        val ringer = when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            else -> RingerState.NORMAL
        }

        val snapshot = AudioSnapshot(isPlaying, volPercent, ringer)
        if (!promote && snapshot == lastSnapshot) return
        lastSnapshot = snapshot

        if (!isPlaying && !isEvent) {
            // Idle audio is transient only: keep an event-shown card briefly,
            // then remove it instead of pinning a permanent satellite.
            if (idleRemovalJob?.isActive != true &&
                stackManager.state.value.activities.any { it.id == IslandActivity.Audio.ID }
            ) {
                scheduleIdleRemoval()
            }
            return
        }
        if (isPlaying) {
            idleRemovalJob?.cancel()
            idleRemovalJob = null
        }

        stackManager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = isPlaying,
                volumePercent = volPercent,
                ringerMode = ringer,
                trackTitle = if (isPlaying) "در حال پخش صدا" else "تنظیمات صدا",
            ),
            promoteToFront = promote
        )
        if (!isPlaying) {
            scheduleIdleRemoval()
        }
    }

    private fun scheduleIdleRemoval() {
        idleRemovalJob?.cancel()
        idleRemovalJob = scope.launch {
            delay(4_000L)
            if (audioManager?.isMusicActive != true) {
                lastSnapshot = null
                stackManager.removeActivity(IslandActivity.Audio.ID)
            }
        }
    }

    companion object {
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    }
}
