package ir.dynamicisland.persian.state

import android.app.PendingIntent
import android.content.Context
import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.FaceIdState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandSettings
import ir.dynamicisland.persian.model.IslandUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class ActivityStackManager(
    private val scope: CoroutineScope,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val onSettingsPersisted: ((IslandSettings) -> Unit)? = null,
) {
    private val _state = MutableStateFlow(IslandUiState())
    val state: StateFlow&lt;IslandUiState&gt; = _state.asStateFlow()

    private val timerJobs = ConcurrentHashMap<String, Job>()
    private val callTickerJobs = ConcurrentHashMap<String, Job>()
    private val expiryJobs = ConcurrentHashMap<String, Job>()
    private val faceIdJobs = ConcurrentHashMap<String, Job>()
    private var settingsPersistHook: ((IslandSettings) -> Unit)? = onSettingsPersisted

    fun attachSettingsPersistence(
        initialSettings: IslandSettings,
        persist: (IslandSettings) -> Unit,
    ) {
        settingsPersistHook = persist
        _state.update { it.copy(settings = initialSettings.sanitized()) }
    }

    fun upsertActivity(
        activity: IslandActivity,
        promoteToFront: Boolean = false,
        autoHideAfterMillis: Long? = null,
    ) {
        val stamped = stamp(activity, clockMillis())
        _state.update { current ->
            val wasAlreadyPresent = current.activities.any { it.id == stamped.id }
            val updatedList = current.activities
                .filterNot { it.id == stamped.id }
                .plus(stamped)
                .sortedWith(
                    compareByDescending<IslandActivity> { it.priority }
                        .thenByDescending { it.updatedAtMillis }
                )

            val newPrimaryId = when {
                promoteToFront -> stamped.id
                current.primaryActivityId != null && updatedList.any { it.id == current.primaryActivityId } -> {
                    val currentPrimary = updatedList.first { it.id == current.primaryActivityId }
                    if (!wasAlreadyPresent && stamped.priority > currentPrimary.priority) {
                        stamped.id
                    } else {
                        currentPrimary.id
                    }
                }
                else -> updatedList.firstOrNull()?.id
            }

            val isNewArrival = !wasAlreadyPresent || promoteToFront
            val nextArrivalId = if (isNewArrival) {
                current.arrivalEventId + 1L
            } else {
                current.arrivalEventId
            }

            current.copy(
                activities = updatedList,
                primaryActivityId = newPrimaryId,
                isAutoHidden = if (isNewArrival) false else current.isAutoHidden,
                isMinimal = if (promoteToFront) false else current.isMinimal,
                arrivalEventId = nextArrivalId,
            )
        }

        if (autoHideAfterMillis != null && autoHideAfterMillis > 0L) {
            scheduleActivityExpiry(stamped.id, autoHideAfterMillis)
        } else {
            expiryJobs.remove(stamped.id)?.cancel()
        }
    }

    fun removeActivity(activityId: String) {
        timerJobs.remove(activityId)?.cancel()
        callTickerJobs.remove(activityId)?.cancel()
        expiryJobs.remove(activityId)?.cancel()
        faceIdJobs.remove(activityId)?.cancel()
        removeActivityInternal(activityId)
    }

    fun clearDemoActivities() {
        val demoIds = _state.value.activities
            .map { it.id }
            .filter { id ->
                id.startsWith("demo_") ||
                    id == IslandActivity.FaceId.ID
            }
        demoIds.forEach { removeActivity(it) }
    }

    fun clearAllActivities() {
        timerJobs.keys.toList().forEach { timerJobs.remove(it)?.cancel() }
        callTickerJobs.keys.toList().forEach { callTickerJobs.remove(it)?.cancel() }
        expiryJobs.keys.toList().forEach { expiryJobs.remove(it)?.cancel() }
        faceIdJobs.keys.toList().forEach { faceIdJobs.remove(it)?.cancel() }
        _state.update {
            it.copy(
                activities = emptyList(),
                primaryActivityId = null,
                isExpanded = false,
                isMinimal = false,
                isAutoHidden = false,
            )
        }
    }

    private fun removeActivityInternal(activityId: String) {
        _state.update { current ->
            val remaining = current.activities.filterNot { it.id == activityId }
            val nextPrimary = if (current.primaryActivityId == activityId) {
                remaining.firstOrNull()?.id
            } else {
                current.primaryActivityId?.takeIf { id -> remaining.any { it.id == id } }
                    ?: remaining.firstOrNull()?.id
            }
            current.copy(
                activities = remaining,
                primaryActivityId = nextPrimary,
                isExpanded = if (remaining.isEmpty()) false else current.isExpanded,
                isMinimal = if (remaining.isEmpty()) false else current.isMinimal,
                isAutoHidden = if (remaining.isEmpty()) false else current.isAutoHidden,
            )
        }
    }

    private fun scheduleActivityExpiry(activityId: String, delayMillis: Long) {
        expiryJobs.remove(activityId)?.cancel()
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            delay(delayMillis)
            while (isActive && _state.value.isExpanded &&
                _state.value.activities.any { it.id == activityId }
            ) {
                delay(1_000L)
            }
            if (isActive && expiryJobs.remove(activityId, job)) {
                removeActivityInternal(activityId)
            }
        }
        expiryJobs[activityId] = job
        job.start()
    }

    fun cyclePrimaryActivity(step: Int = 1) {
        if (step == 0) return
        _state.update { current ->
            if (current.activities.size < 2) return@update current
            val currentIndex = current.activities.indexOfFirst { it.id == current.primaryActivityId }
                .takeIf { it >= 0 } ?: 0
            val nextIndex = Math.floorMod(currentIndex + step, current.activities.size)
            current.copy(
                primaryActivityId = current.activities[nextIndex].id,
                isMinimal = false,
                isAutoHidden = false,
            )
        }
    }

    fun focusActivity(activityId: String) {
        _state.update { current ->
            if (current.activities.none { it.id == activityId }) return@update current
            current.copy(
                primaryActivityId = activityId,
                isMinimal = false,
                isAutoHidden = false,
            )
        }
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { current ->
            val canExpand = expanded && current.activities.isNotEmpty()
            current.copy(
                isExpanded = canExpand,
                isMinimal = if (canExpand) false else current.isMinimal,
                isAutoHidden = if (canExpand) false else current.isAutoHidden,
            )
        }
    }

    fun toggleExpanded() {
        _state.update { current ->
            val nextExpanded = !current.isExpanded && current.activities.isNotEmpty()
            current.copy(
                isExpanded = nextExpanded,
                isMinimal = if (nextExpanded) false else current.isMinimal,
                isAutoHidden = if (nextExpanded) false else current.isAutoHidden,
            )
        }
    }

    fun setMinimal(minimal: Boolean) {
        _state.update { current ->
            val canMinimize = minimal && current.activities.isNotEmpty()
            current.copy(
                isMinimal = canMinimize,
                isExpanded = if (canMinimize) false else current.isExpanded,
            )
        }
    }

    fun toggleMinimal() {
        _state.update { current ->
            if (current.activities.isEmpty()) return@update current
            val nextMinimal = !current.isMinimal
            current.copy(
                isMinimal = nextMinimal,
                isExpanded = false,
            )
        }
    }

    fun toggleExpandedCardMode() {
        updateSettings { settings ->
            val nextMode = when (settings.expandedCardMode) {
                ExpandedCardMode.STACK -> ExpandedCardMode.CAROUSEL
                ExpandedCardMode.CAROUSEL -> ExpandedCardMode.STACK
            }
            settings.copy(expandedCardMode = nextMode)
        }
    }

    fun setServiceRunning(running: Boolean) {
        _state.update { it.copy(isServiceRunning = running) }
    }

    fun updateSettings(transform: (IslandSettings) -> IslandSettings) {
        var latest: IslandSettings? = null
        _state.update { current ->
            val next = transform(current.settings).sanitized()
            latest = next
            current.copy(settings = next)
        }
        latest?.let { settingsPersistHook?.invoke(it) }
    }

    fun startCountdownTimer(
        id: String,
        label: String,
        durationSeconds: Long,
    ) {
        if (durationSeconds <= 0L) return

        upsertActivity(
            IslandActivity.Timer(
                id = id,
                label = label,
                remainingSeconds = durationSeconds,
                totalSeconds = durationSeconds,
                isPaused = false,
            ),
            promoteToFront = true
        )
        launchTimerJob(id = id, label = label, startRemaining = durationSeconds, totalSeconds = durationSeconds)
    }

    fun toggleTimerPaused(timerId: String) {
        val currentTimer = _state.value.activities
            .filterIsInstance<IslandActivity.Timer>()
            .firstOrNull { it.id == timerId } ?: return

        if (currentTimer.isPaused) {
            upsertActivity(currentTimer.copy(isPaused = false), promoteToFront = false)
            launchTimerJob(
                id = currentTimer.id,
                label = currentTimer.label,
                startRemaining = currentTimer.remainingSeconds,
                totalSeconds = currentTimer.totalSeconds,
            )
        } else {
            timerJobs.remove(timerId)?.cancel()
            upsertActivity(currentTimer.copy(isPaused = true), promoteToFront = false)
        }
    }

    private fun launchTimerJob(
        id: String,
        label: String,
        startRemaining: Long,
        totalSeconds: Long,
    ) {
        lateinit var newJob: Job
        newJob = scope.launch(start = CoroutineStart.LAZY) {
            var remaining = startRemaining
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining -= 1L
                if (!isActive || timerJobs[id] !== newJob) break
                if (remaining > 0L) {
                    upsertActivity(
                        IslandActivity.Timer(
                            id = id,
                            label = label,
                            remainingSeconds = remaining,
                            totalSeconds = totalSeconds,
                            isPaused = false,
                        ),
                        promoteToFront = false
                    )
                } else if (timerJobs.remove(id, newJob)) {
                    removeActivityInternal(id)
                }
            }
        }

        val previousJob = timerJobs.put(id, newJob)
        previousJob?.cancel()
        newJob.start()
    }

    fun acceptCall(callId: String) {
        val call = _state.value.activities
            .filterIsInstance<IslandActivity.Call>()
            .firstOrNull { it.id == callId } ?: return

        val started = call.copy(
            state = CallState.ONGOING,
            startedAtMillis = clockMillis(),
            elapsedSeconds = 0L,
        )
        upsertActivity(started, promoteToFront = true)
        startCallDurationTicker(callId)
    }

    fun toggleCallSpeaker(callId: String) {
        val call = _state.value.activities
            .filterIsInstance<IslandActivity.Call>()
            .firstOrNull { it.id == callId } ?: return
        upsertActivity(call.copy(isSpeakerOn = !call.isSpeakerOn), promoteToFront = false)
    }

    fun toggleCallMute(callId: String) {
        val call = _state.value.activities
            .filterIsInstance<IslandActivity.Call>()
            .firstOrNull { it.id == callId } ?: return
        upsertActivity(call.copy(isMuted = !call.isMuted), promoteToFront = false)
    }

    fun startCallDurationTicker(callId: String) {
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            while (isActive && callTickerJobs[callId] === job) {
                delay(1_000L)
                val active = _state.value.activities
                    .filterIsInstance<IslandActivity.Call>()
                    .firstOrNull { it.id == callId }
                if (active == null || active.state != CallState.ONGOING) {
                    callTickerJobs.remove(callId, job)
                    break
                }
                upsertActivity(
                    active.copy(elapsedSeconds = active.elapsedSeconds + 1L),
                    promoteToFront = false
                )
            }
        }
        val prev = callTickerJobs.put(callId, job)
        prev?.cancel()
        job.start()
    }

    fun triggerFaceIdAlert(
        label: String = "Face ID",
        scanDurationMillis: Long = 1_100L,
        holdUnlockedMillis: Long = 1_600L,
    ) {
        val id = IslandActivity.FaceId.ID
        faceIdJobs.remove(id)?.cancel()
        upsertActivity(
            IslandActivity.FaceId(
                id = id,
                state = FaceIdState.SCANNING,
                label = label,
            ),
            promoteToFront = true,
        )
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            delay(scanDurationMillis)
            if (!isActive || faceIdJobs[id] !== job) return@launch
            upsertActivity(
                IslandActivity.FaceId(
                    id = id,
                    state = FaceIdState.UNLOCKED,
                    label = label,
                ),
                promoteToFront = false,
            )
            delay(holdUnlockedMillis)
            if (isActive && faceIdJobs.remove(id, job)) {
                removeActivityInternal(id)
            }
        }
        faceIdJobs[id] = job
        job.start()
    }

    fun clearAllTimers() {
        val keys = timerJobs.keys.toList()
        for (key in keys) {
            timerJobs.remove(key)?.cancel()
        }
        _state.update { current ->
            val nonTimers = current.activities.filterNot { it is IslandActivity.Timer }
            current.copy(
                activities = nonTimers,
                primaryActivityId = nonTimers.firstOrNull()?.id,
                isExpanded = if (nonTimers.isEmpty()) false else current.isExpanded,
                isMinimal = if (nonTimers.isEmpty()) false else current.isMinimal,
            )
        }
    }

    private fun stamp(activity: IslandActivity, now: Long): IslandActivity {
        val ts = if (activity.updatedAtMillis > 0L) activity.updatedAtMillis else now
        return when (activity) {
            is IslandActivity.Battery -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Audio -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Call -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Timer -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Bluetooth -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.FaceId -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Navigation -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.LiveScore -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Payment -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Notification -> activity.copy(updatedAtMillis = ts)
        }
    }
}

object IslandActionRegistry {
    private val pendingIntents = ConcurrentHashMap<String, PendingIntent>()

    fun put(key: String, intent: PendingIntent?) {
        if (intent == null) {
            pendingIntents.remove(key)
        } else {
            pendingIntents[key] = intent
        }
    }

    fun trigger(key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        val pi = pendingIntents[key] ?: return false
        return runCatching {
            pi.send()
            true
        }.getOrDefault(false)
    }

    fun removePrefix(prefix: String) {
        pendingIntents.keys.filter { it.startsWith(prefix) }.forEach { pendingIntents.remove(it) }
    }

    fun clear() {
        pendingIntents.clear()
    }
}

object ActivityStackRegistry {
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
    private val appScope = CoroutineScope(SupervisorJob() + defaultDispatcher)
    val manager: ActivityStackManager = ActivityStackManager(appScope)

    private val initialized = AtomicBoolean(false)
    @Volatile
    private var settingsRepository: SettingsRepository? = null

    fun ensureInitialized(context: Context) {
        if (initialized.compareAndSet(false, true)) {
            val repo = SettingsRepository(context.applicationContext)
            settingsRepository = repo
            manager.attachSettingsPersistence(
                initialSettings = repo.load(),
                persist = { settings -> repo.save(settings) }
            )
        }
    }

    fun resetPixelLayout(context: Context) {
        ensureInitialized(context)
        val repo = settingsRepository ?: SettingsRepository(context.applicationContext)
        val updated = repo.resetLayoutToDefaults(manager.state.value.settings)
        manager.updateSettings { updated }
    }
}
