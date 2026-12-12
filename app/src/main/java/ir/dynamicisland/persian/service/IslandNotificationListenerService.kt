package ir.dynamicisland.persian.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.NavDirection
import ir.dynamicisland.persian.state.ActivityStackRegistry
import ir.dynamicisland.persian.state.IslandActionRegistry
import ir.dynamicisland.persian.util.AppIconCache
import java.util.Locale

class IslandNotificationListenerService : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        ActivityStackRegistry.ensureInitialized(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        ActivityStackRegistry.ensureInitialized(this)
        // Do NOT replay old notifications already sitting in the shade so the island stays hidden while idle.
    }

    override fun onListenerDisconnected() {
        val manager = ActivityStackRegistry.manager
        manager.state.value.activities
            .filter {
                it.id.startsWith(PREFIX_NOTIF) ||
                    it.id.startsWith(PREFIX_CALL) ||
                    it.id.startsWith(PREFIX_NAV) ||
                    it.id.startsWith(PREFIX_SCORE) ||
                    it.id.startsWith(PREFIX_PAYMENT)
            }
            .forEach { activity ->
                cleanupActivityResources(activity.id)
                manager.removeActivity(activity.id)
            }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        handlePosted(posted, promote = true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val removed = sbn ?: return
        val manager = ActivityStackRegistry.manager
        val candidateIds = listOf(
            "$PREFIX_NOTIF${removed.key}",
            "$PREFIX_CALL${removed.key}",
            "$PREFIX_NAV${removed.key}",
            "$PREFIX_SCORE${removed.key}",
            "$PREFIX_PAYMENT${removed.key}",
        )
        for (id in candidateIds) {
            cleanupActivityResources(id)
            manager.removeActivity(id)
        }
    }

    private fun handlePosted(posted: StatusBarNotification, promote: Boolean) {
        if (posted.packageName == packageName) return
        val notification = posted.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        // Media playback is handled directly by AudioMonitor + MediaSessionManager
        if (notification.category == Notification.CATEGORY_TRANSPORT ||
            notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        ) {
            return
        }

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val body = text.ifBlank { bigText }
        if (title.isBlank() && body.isBlank()) return

        val appName = resolveAppLabel(posted.packageName)
        val iconKey = resolveSourceIconKey(posted, notification)
        val manager = ActivityStackRegistry.manager
        val autoHideMs = manager.state.value.settings.autoHideSeconds * 1_000L

        // 1. Incoming / Ongoing Calls
        if (isCallNotification(posted, notification)) {
            val activityId = "$PREFIX_CALL${posted.key}"
            val contentKey = registerContentIntent(activityId, notification)
            val (acceptKey, declineKey, ongoing) = registerCallActions(activityId, notification, posted.isOngoing)
            val callState = if (ongoing) CallState.ONGOING else CallState.INCOMING
            val existing = manager.state.value.activities
                .filterIsInstance<IslandActivity.Call>()
                .firstOrNull { it.id == activityId }

            manager.upsertActivity(
                IslandActivity.Call(
                    id = activityId,
                    callerName = title.ifBlank { appName },
                    subtitle = body.ifBlank { subText.ifBlank { appName } },
                    state = callState,
                    startedAtMillis = existing?.startedAtMillis ?: System.currentTimeMillis(),
                    elapsedSeconds = existing?.elapsedSeconds ?: 0L,
                    packageName = posted.packageName,
                    iconKey = iconKey,
                    acceptActionKey = acceptKey,
                    declineActionKey = declineKey,
                    contentIntentKey = contentKey,
                ),
                promoteToFront = promote,
                autoHideAfterMillis = null,
            )
            if (callState == CallState.ONGOING && existing?.state != CallState.ONGOING) {
                manager.startCallDurationTicker(activityId)
            }
            return
        }

        // 2. Turn-by-Turn Navigation
        if (isNavigationNotification(posted, notification)) {
            val activityId = "$PREFIX_NAV${posted.key}"
            val contentKey = registerContentIntent(activityId, notification)
            val combined = "$title $body $subText"
            val distance = DISTANCE_REGEX.find(combined)?.value ?: ""
            val eta = ETA_REGEX.find(combined)?.value ?: subText
            val direction = detectDirection(combined)
            manager.upsertActivity(
                IslandActivity.Navigation(
                    id = activityId,
                    maneuver = title.ifBlank { body },
                    distanceText = distance.ifBlank { body.take(18) },
                    etaText = eta,
                    direction = direction,
                    packageName = posted.packageName,
                    iconKey = iconKey,
                    contentIntentKey = contentKey,
                ),
                promoteToFront = promote,
                autoHideAfterMillis = if (posted.isOngoing) null else autoHideMs,
            )
            return
        }

        // 3. Live Sports Scores
        val parsedScore = parseLiveScore(posted.packageName, title, body, subText)
        if (parsedScore != null) {
            val activityId = "$PREFIX_SCORE${posted.key}"
            val contentKey = registerContentIntent(activityId, notification)
            manager.upsertActivity(
                parsedScore.copy(
                    id = activityId,
                    packageName = posted.packageName,
                    iconKey = iconKey,
                    contentIntentKey = contentKey,
                ),
                promoteToFront = promote,
                autoHideAfterMillis = if (posted.isOngoing) null else autoHideMs,
            )
            return
        }

        // Skip other persistent background ongoing notifications so the island stays hidden when idle
        if (posted.isOngoing) return

        // 4. Payment Alerts
        val parsedPayment = parsePaymentAlert(title, body, appName)
        if (parsedPayment != null) {
            val activityId = "$PREFIX_PAYMENT${posted.key}"
            val contentKey = registerContentIntent(activityId, notification)
            manager.upsertActivity(
                parsedPayment.copy(
                    id = activityId,
                    packageName = posted.packageName,
                    iconKey = iconKey,
                    contentIntentKey = contentKey,
                ),
                promoteToFront = promote,
                autoHideAfterMillis = autoHideMs,
            )
            return
        }

        // 5. Standard Notification with Source App Logo/Icon
        val activityId = "$PREFIX_NOTIF${posted.key}"
        val contentKey = registerContentIntent(activityId, notification)
        manager.upsertActivity(
            IslandActivity.Notification(
                id = activityId,
                appName = appName,
                title = title.ifBlank { appName },
                body = body,
                packageName = posted.packageName,
                iconKey = iconKey,
                contentIntentKey = contentKey,
            ),
            promoteToFront = promote,
            autoHideAfterMillis = autoHideMs,
        )
        enforceNotificationCap()
    }

    private fun resolveSourceIconKey(
        posted: StatusBarNotification,
        notification: Notification,
    ): String? {
        // Primary: load the real source app launcher icon via PackageManager
        val appBitmap = AppIconCache.getOrLoadAppIcon(this, posted.packageName)
        if (appBitmap != null) {
            return AppIconCache.appKey(posted.packageName)
        }
        // Fallback 1: notification large icon
        val largeKey = "large_${posted.key}"
        if (AppIconCache.putNotificationIcon(this, largeKey, notification.getLargeIcon(), posted.packageName) != null) {
            return largeKey
        }
        // Fallback 2: notification small icon
        val smallKey = "small_${posted.key}"
        if (AppIconCache.putNotificationIcon(this, smallKey, notification.smallIcon, posted.packageName) != null) {
            return smallKey
        }
        return null
    }

    private fun registerContentIntent(activityId: String, notification: Notification): String? {
        val intent = notification.contentIntent ?: return null
        val key = "${activityId}_open"
        IslandActionRegistry.put(key, intent)
        return key
    }

    private fun registerCallActions(
        activityId: String,
        notification: Notification,
        isOngoing: Boolean,
    ): Triple<String?, String?, Boolean> {
        var acceptKey: String? = null
        var declineKey: String? = null
        val actions = notification.actions ?: emptyArray()
        for (action in actions) {
            val label = action.title?.toString()?.lowercase(Locale.ROOT).orEmpty()
            val intent = action.actionIntent ?: continue
            if (acceptKey == null && ACCEPT_KEYWORDS.any { label.contains(it) }) {
                acceptKey = "${activityId}_accept"
                IslandActionRegistry.put(acceptKey, intent)
            } else if (declineKey == null && DECLINE_KEYWORDS.any { label.contains(it) }) {
                declineKey = "${activityId}_decline"
                IslandActionRegistry.put(declineKey, intent)
            }
        }
        val ongoing = isOngoing && acceptKey == null
        return Triple(acceptKey, declineKey, ongoing)
    }

    private fun isCallNotification(posted: StatusBarNotification, notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_CALL) return true
        val actions = notification.actions ?: return false
        val labels = actions.mapNotNull { it.title?.toString()?.lowercase(Locale.ROOT) }
        val hasAccept = labels.any { lbl -> ACCEPT_KEYWORDS.any { lbl.contains(it) } }
        val hasDecline = labels.any { lbl -> DECLINE_KEYWORDS.any { lbl.contains(it) } }
        return hasAccept && hasDecline
    }

    private fun isNavigationNotification(posted: StatusBarNotification, notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_NAVIGATION) return true
        val pkg = posted.packageName.lowercase(Locale.ROOT)
        return NAV_PACKAGES.any { pkg.contains(it) } && posted.isOngoing
    }

    private fun detectDirection(text: String): NavDirection {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("u-turn") || lower.contains("uturn") || lower.contains("دور برگردان") -> NavDirection.UTURN
            lower.contains("left") || lower.contains("چپ") || lower.contains("links") || lower.contains("izquierda") || lower.contains("налево") -> NavDirection.LEFT
            lower.contains("right") || lower.contains("راست") || lower.contains("rechts") || lower.contains("derecha") || lower.contains("направо") -> NavDirection.RIGHT
            lower.contains("arrive") || lower.contains("destination") || lower.contains("مقصد") -> NavDirection.ARRIVE
            else -> NavDirection.STRAIGHT
        }
    }

    private fun parseLiveScore(
        packageName: String,
        title: String,
        body: String,
        subText: String,
    ): IslandActivity.LiveScore? {
        val pkgLower = packageName.lowercase(Locale.ROOT)
        val combined = "$title\n$body"
        val isSportsApp = SPORTS_PACKAGES.any { pkgLower.contains(it) }
        val hasLiveHint = LIVE_SCORE_HINTS.any { combined.lowercase(Locale.ROOT).contains(it) }
        if (!isSportsApp && !hasLiveHint) return null

        val match = SCORE_REGEX.find(title) ?: SCORE_REGEX.find(body) ?: return null
        val home = match.groupValues[1].trim()
        val homeScore = match.groupValues[2].trim()
        val awayScore = match.groupValues[3].trim()
        val away = match.groupValues[4].trim()
        if (home.isBlank() || away.isBlank()) return null

        val status = MINUTE_REGEX.find(combined)?.value
            ?: if (subText.isNotBlank()) subText else "LIVE"
        return IslandActivity.LiveScore(
            id = IslandActivity.LiveScore.ID,
            homeTeam = home.take(10),
            awayTeam = away.take(10),
            homeScore = homeScore,
            awayScore = awayScore,
            statusText = status.take(14),
            league = if (body != title && !SCORE_REGEX.containsMatchIn(body)) body.take(24) else "",
        )
    }

    private fun parsePaymentAlert(
        title: String,
        body: String,
        appName: String,
    ): IslandActivity.Payment? {
        val combined = "$title $body"
        val lower = combined.lowercase(Locale.ROOT)
        val isPayment = PAYMENT_KEYWORDS.any { lower.contains(it) }
        if (!isPayment) return null

        val amount = CURRENCY_REGEX.find(combined)?.value?.trim() ?: return null
        val declined = DECLINED_PAYMENT_KEYWORDS.any { lower.contains(it) }
        val merchant = title.takeIf { it.isNotBlank() && !it.equals(amount, ignoreCase = true) } ?: appName

        return IslandActivity.Payment(
            id = "",
            merchant = merchant.take(26),
            amountText = amount.take(18),
            cardLabel = appName,
            approved = !declined,
        )
    }

    private fun enforceNotificationCap() {
        val manager = ActivityStackRegistry.manager
        val notifications = manager.state.value.activities
            .filterIsInstance<IslandActivity.Notification>()
            .sortedBy { it.updatedAtMillis }
        if (notifications.size <= MAX_NOTIFICATION_ACTIVITIES) return
        notifications
            .take(notifications.size - MAX_NOTIFICATION_ACTIVITIES)
            .forEach { activity ->
                cleanupActivityResources(activity.id)
                manager.removeActivity(activity.id)
            }
    }

    private fun cleanupActivityResources(activityId: String) {
        IslandActionRegistry.removePrefix(activityId)
        val rawKey = activityId
            .removePrefix(PREFIX_NOTIF)
            .removePrefix(PREFIX_CALL)
            .removePrefix(PREFIX_NAV)
            .removePrefix(PREFIX_SCORE)
            .removePrefix(PREFIX_PAYMENT)
        AppIconCache.remove("large_$rawKey")
        AppIconCache.remove("small_$rawKey")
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
        const val PREFIX_NOTIF = "notif_"
        const val PREFIX_CALL = "call_"
        const val PREFIX_NAV = "nav_"
        const val PREFIX_SCORE = "score_"
        const val PREFIX_PAYMENT = "pay_"
        const val MAX_NOTIFICATION_ACTIVITIES = 5

        val ACCEPT_KEYWORDS = listOf("answer", "accept", "پاسخ", "ответить", "contestar", "aceptar", "annehmen")
        val DECLINE_KEYWORDS = listOf("decline", "reject", "hang up", "end", "dismiss", "رد", "قطع", "отклонить", "сбросить", "rechazar", "colgar", "ablehnen", "auflegen")
        val NAV_PACKAGES = listOf("maps", "waze", "neshan", "balad", "yandex.navi", "osmand", "here.app")
        val SPORTS_PACKAGES = listOf("sofascore", "fotmob", "flashscore", "espn", "livescore", "onefootball", "varzesh3")
        val LIVE_SCORE_HINTS = listOf("live", "ht", "ft", "vs", "goal", "halftime", "زنده", "گل")
        val PAYMENT_KEYWORDS = listOf(
            "paid", "payment", "purchase", "charged", "debited", "credited", "transaction",
            "wallet", "google pay", "apple pay", "tap to pay", "card",
            "پرداخت", "تراکنش", "برداشت", "واریز", "خرید",
            "оплата", "списание", "покупка", "pago", "compra", "zahlung", "bezahlt"
        )
        val DECLINED_PAYMENT_KEYWORDS = listOf("declined", "failed", "rejected", "ناموفق", "رد شد", "отклонена", "rechazado", "abgelehnt")

        val DISTANCE_REGEX = Regex("""\b\d+(?:[.,]\d+)?\s?(?:m|km|ft|mi|متر|کیلومتر)\b""", RegexOption.IGNORE_CASE)
        val ETA_REGEX = Regex("""\b\d{1,2}\s?(?:min|hr|h|دقیقه|ساعت)\b""", RegexOption.IGNORE_CASE)
        val SCORE_REGEX = Regex("""([A-Za-z0-9\u0600-\u06FF.\-]{2,12})\s+(\d{1,3})\s*[-:]\s*(\d{1,3})\s+([A-Za-z0-9\u0600-\u06FF.\-]{2,12})""")
        val MINUTE_REGEX = Regex("""\b(?:\d{1,3}['’]|HT|FT|Q[1-4]|LIVE)\b""")
        val CURRENCY_REGEX = Regex("""(?:[$€£¥₽]\s?\d[\d,.]*|\d[\d,.]*\s?(?:USD|EUR|GBP|RUB|IRR|تومان|ریال|€|\$))""", RegexOption.IGNORE_CASE)
    }
}
