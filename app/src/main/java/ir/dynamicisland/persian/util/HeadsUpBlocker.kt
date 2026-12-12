package ir.dynamicisland.persian.util

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Suppresses native Android heads-up (peek) notification banners using Do Not Disturb
 * Notification Policy Access so only the Dynamic Island overlay appears, while notifications
 * still reach IslandNotificationListenerService.
 *
 * Saves the user's previous DND interruption filter and policy before applying, and restores
 * them cleanly when disabled or when DynamicIslandService stops.
 */
object HeadsUpBlocker {

    private const val PREFS_NAME = "dynamic_island_dnd_state_v120"
    private const val KEY_APPLIED = "dnd_applied"
    private const val KEY_PREV_FILTER = "prev_filter"
    private const val KEY_PREV_CATEGORIES = "prev_categories"
    private const val KEY_PREV_CALL_SENDERS = "prev_call_senders"
    private const val KEY_PREV_MSG_SENDERS = "prev_msg_senders"
    private const val KEY_PREV_SUPPRESSED_VISUAL = "prev_suppressed_visual"

    fun hasPolicyAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun createPolicyAccessIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    }

    fun isCurrentlyApplied(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_APPLIED, false)
    }

    fun enable(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentPolicy = runCatching { nm.notificationPolicy }.getOrNull()

        // Snapshot previous DND state only once so repeated enable() calls never overwrite it.
        if (!prefs.getBoolean(KEY_APPLIED, false)) {
            val prevFilter = nm.currentInterruptionFilter
            val prevCategories = currentPolicy?.priorityCategories
                ?: (NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
                    NotificationManager.Policy.PRIORITY_CATEGORY_SYSTEM or
                    NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES or
                    NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS)
            val prevCallSenders = currentPolicy?.priorityCallSenders
                ?: NotificationManager.Policy.PRIORITY_SENDERS_ANY
            val prevMsgSenders = currentPolicy?.priorityMessageSenders
                ?: NotificationManager.Policy.PRIORITY_SENDERS_ANY
            val prevVisual = currentPolicy?.suppressedVisualEffects ?: 0

            prefs.edit()
                .putBoolean(KEY_APPLIED, true)
                .putInt(KEY_PREV_FILTER, prevFilter)
                .putInt(KEY_PREV_CATEGORIES, prevCategories)
                .putInt(KEY_PREV_CALL_SENDERS, prevCallSenders)
                .putInt(KEY_PREV_MSG_SENDERS, prevMsgSenders)
                .putInt(KEY_PREV_SUPPRESSED_VISUAL, prevVisual)
                .apply()
        }

        val peekSuppressionFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK
        } else {
            @Suppress("DEPRECATION")
            NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_ON
        }

        val baseCategories = prefs.getInt(
            KEY_PREV_CATEGORIES,
            NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
                NotificationManager.Policy.PRIORITY_CATEGORY_SYSTEM or
                NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES
        )
        val baseCallSenders = prefs.getInt(
            KEY_PREV_CALL_SENDERS,
            NotificationManager.Policy.PRIORITY_SENDERS_ANY
        )
        val baseMsgSenders = prefs.getInt(
            KEY_PREV_MSG_SENDERS,
            NotificationManager.Policy.PRIORITY_SENDERS_ANY
        )
        val baseVisual = prefs.getInt(KEY_PREV_SUPPRESSED_VISUAL, 0)

        val suppressPolicy = NotificationManager.Policy(
            baseCategories,
            baseCallSenders,
            baseMsgSenders,
            baseVisual or peekSuppressionFlag
        )

        return runCatching {
            nm.setNotificationPolicy(suppressPolicy)
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            true
        }.getOrDefault(false)
    }

    fun disableAndRestore(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_APPLIED, false)) return false

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val restored = if (nm != null && nm.isNotificationPolicyAccessGranted) {
            val prevFilter = prefs.getInt(KEY_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
            val prevCategories = prefs.getInt(KEY_PREV_CATEGORIES, 0)
            val prevCallSenders = prefs.getInt(
                KEY_PREV_CALL_SENDERS,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY
            )
            val prevMsgSenders = prefs.getInt(
                KEY_PREV_MSG_SENDERS,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY
            )
            val prevVisual = prefs.getInt(KEY_PREV_SUPPRESSED_VISUAL, 0)

            runCatching {
                nm.setNotificationPolicy(
                    NotificationManager.Policy(
                        prevCategories,
                        prevCallSenders,
                        prevMsgSenders,
                        prevVisual
                    )
                )
                nm.setInterruptionFilter(prevFilter)
                true
            }.getOrDefault(false)
        } else {
            false
        }

        prefs.edit().putBoolean(KEY_APPLIED, false).apply()
        return restored
    }
}
