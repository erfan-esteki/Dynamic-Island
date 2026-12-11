package ir.dynamicisland.persian.state

import ir.dynamicisland.persian.model.ExpandedCardMode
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

class ActivityStackManager(
    private val scope: CoroutineScope,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(IslandUiState())
    val state: StateFlow<IslandUiState> = _state.asStateFlow()

    private val timerJobs = ConcurrentHashMap<String, Job>()

    fun upsertActivity(activity: IslandActivity, promoteToFront: Boolean = false) {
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

            val nextArrivalId = if (!wasAlreadyPresent || promoteToFront) {
                current.arrivalEventId + 1L
            } else {
                current.arrivalEventId
            }

            current.copy(
                activities = updatedList,
                primaryActivityId = newPrimaryId,
                arrivalEventId = nextArrivalId,
            )
        }
    }

    fun removeActivity(activityId: String) {
        timerJobs.remove(activityId)?.cancel()
        removeActivityInternal(activityId)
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
                isExpanded = if (remaining.isEmpty()) false else current.isExpanded
            )
        }
    }

    fun cyclePrimaryActivity(step: Int = 1) {
        if (step == 0) return
        _state.update { current ->
            if (current.activities.size < 2) return@update current
            val currentIndex = current.activities.indexOfFirst { it.id == current.primaryActivityId }
                .takeIf { it >= 0 } ?: 0
            val nextIndex = Math.floorMod(currentIndex + step, current.activities.size)
            current.copy(primaryActivityId = current.activities[nextIndex].id)
        }
    }

    fun focusActivity(activityId: String) {
        _state.update { current ->
            if (current.activities.none { it.id == activityId }) return@update current
            current.copy(primaryActivityId = activityId)
        }
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { current ->
            current.copy(isExpanded = expanded && current.activities.isNotEmpty())
        }
    }

    fun toggleExpanded() {
        _state.update { current ->
            current.copy(isExpanded = !current.isExpanded && current.activities.isNotEmpty())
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
        _state.update { it.copy(settings = transform(it.settings)) }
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
            ),
            promoteToFront = true
        )

        lateinit var newJob: Job
        newJob = scope.launch(start = CoroutineStart.LAZY) {
            var remaining = durationSeconds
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
                            totalSeconds = durationSeconds,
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
                isExpanded = if (nonTimers.isEmpty()) false else current.isExpanded
            )
        }
    }

    private fun stamp(activity: IslandActivity, now: Long): IslandActivity {
        val ts = if (activity.updatedAtMillis > 0L) activity.updatedAtMillis else now
        return when (activity) {
            is IslandActivity.Battery -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Audio -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Timer -> activity.copy(updatedAtMillis = ts)
            is IslandActivity.Notification -> activity.copy(updatedAtMillis = ts)
        }
    }
}

object ActivityStackRegistry {
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
    private val appScope = CoroutineScope(SupervisorJob() + defaultDispatcher)
    val manager: ActivityStackManager = ActivityStackManager(appScope)
}