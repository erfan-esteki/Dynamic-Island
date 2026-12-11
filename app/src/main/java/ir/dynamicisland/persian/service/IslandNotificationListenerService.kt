package ir.dynamicisland.persian.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.state.ActivityStackRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class IslandNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val expiryJobs = ConcurrentHashMap<String, Job>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            activeNotifications?.forEach { sbn -> handlePosted(sbn, promote = false) }
        } catch (ignored: SecurityException) {
            // Listener access revoked between connect and query
        }
    }

    override fun onListenerDisconnected() {
        expiryJobs.values.forEach { job -> job.cancel() }
        expiryJobs.clear()
        val manager = ActivityStackRegistry.manager
        manager.state.value.activities
            .filterIsInstance<IslandActivity.Notification>()
            .forEach { activity -> manager.removeActivity(activity.id) }
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        handlePosted(posted, promote = true)
    }

    private fun handlePosted(posted: StatusBarNotification, promote: Boolean) {
        if (posted.packageName == packageName) return
        if (posted.isOngoing) return
        val notification = posted.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appName = resolveAppLabel(posted.packageName)
        val activityId = "notif_${posted.key}"
        val manager = ActivityStackRegistry.manager
        manager.upsertActivity(
            IslandActivity.Notification(
                id = activityId,
                appName = appName,
                title = title.ifBlank { appName },
                body = text,
            ),
            promoteToFront = promote
        )
        enforceCap()
        scheduleExpiry(activityId)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val removed = sbn ?: return
        val activityId = "notif_${removed.key}"
        expiryJobs.remove(activityId)?.cancel()
        ActivityStackRegistry.manager.removeActivity(activityId)
    }

    private fun enforceCap() {
        val manager = ActivityStackRegistry.manager
        val notifications = manager.state.value.activities
            .filterIsInstance<IslandActivity.Notification>()
            .sortedBy { activity -> activity.updatedAtMillis }
        if (notifications.size <= MAX_NOTIFICATION_ACTIVITIES) return
        notifications
            .take(notifications.size - MAX_NOTIFICATION_ACTIVITIES)
            .forEach { activity ->
                expiryJobs.remove(activity.id)?.cancel()
                manager.removeActivity(activity.id)
            }
    }

    private fun scheduleExpiry(activityId: String) {
        expiryJobs.remove(activityId)?.cancel()
        expiryJobs[activityId] = scope.launch {
            delay(EXPIRY_MILLIS)
            val manager = ActivityStackRegistry.manager
            while (isActive && manager.state.value.isExpanded &&
                manager.state.value.activities.any { activity -> activity.id == activityId }
            ) {
                delay(1_000L)
            }
            if (isActive) {
                expiryJobs.remove(activityId)
                manager.removeActivity(activityId)
            }
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (ignored: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    private companion object {
        const val MAX_NOTIFICATION_ACTIVITIES = 5
        const val EXPIRY_MILLIS = 15_000L
    }
}
