package ir.dynamicisland.persian.state

import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.FaceIdState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandDisplayMode
import ir.dynamicisland.persian.model.IslandSettings
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.PersianFormatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityStackManagerTest {

    @Test
    fun `island starts hidden when idle and becomes visible on event then auto-hides`() = runTest {
        val manager = ActivityStackManager(backgroundScope)

        assertEquals(IslandDisplayMode.HIDDEN, manager.state.value.displayMode)
        assertFalse(manager.state.value.isVisible)

        manager.upsertActivity(
            IslandActivity.Notification(
                id = "n_auto",
                appName = "Chat",
                title = "New Message",
                body = "Hello",
            ),
            promoteToFront = true,
            autoHideAfterMillis = 3_000L,
        )

        assertEquals(IslandDisplayMode.COMPACT, manager.state.value.displayMode)
        assertTrue(manager.state.value.isVisible)

        advanceTimeBy(3_000L)
        runCurrent()

        assertTrue(manager.state.value.activities.isEmpty())
        assertEquals(IslandDisplayMode.HIDDEN, manager.state.value.displayMode)
        assertFalse(manager.state.value.isVisible)
    }

    @Test
    fun `simultaneous activities stack by priority and cycle bidirectionally`() = runTest {
        var fakeTime = 1_000L
        val manager = ActivityStackManager(backgroundScope) { fakeTime++ }

        manager.upsertActivity(
            IslandActivity.Battery(
                levelPercent = 74,
                isCharging = false,
                chargeSource = ChargeSource.NONE,
            )
        )
        manager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = true,
                volumePercent = 80,
                ringerMode = RingerState.NORMAL,
            )
        )
        manager.upsertActivity(
            IslandActivity.Notification(
                id = "n1",
                appName = "Messages",
                title = "Alex",
                body = "Hello",
            )
        )

        val state = manager.state.value
        assertEquals(3, state.activities.size)
        assertTrue(state.hasMultipleActivities)
        assertEquals("n1", state.primaryActivity?.id)
        assertEquals(IslandActivity.Audio.ID, state.secondaryActivity?.id)

        manager.cyclePrimaryActivity(step = 1)
        assertEquals(IslandActivity.Audio.ID, manager.state.value.primaryActivity?.id)

        manager.cyclePrimaryActivity(step = 1)
        assertEquals(IslandActivity.Battery.ID, manager.state.value.primaryActivity?.id)

        manager.cyclePrimaryActivity(step = -1)
        assertEquals(IslandActivity.Audio.ID, manager.state.value.primaryActivity?.id)

        manager.cyclePrimaryActivity(step = -1)
        assertEquals("n1", manager.state.value.primaryActivity?.id)

        // Wrap backward from index 0 to last item
        manager.cyclePrimaryActivity(step = -1)
        assertEquals(IslandActivity.Battery.ID, manager.state.value.primaryActivity?.id)
    }

    @Test
    fun `minimal compact and expanded display modes transition cleanly`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        manager.upsertActivity(IslandActivity.Battery(levelPercent = 80, isCharging = true))

        assertEquals(IslandDisplayMode.COMPACT, manager.state.value.displayMode)

        manager.toggleMinimal()
        assertEquals(IslandDisplayMode.MINIMAL, manager.state.value.displayMode)

        manager.toggleExpanded()
        assertEquals(IslandDisplayMode.EXPANDED, manager.state.value.displayMode)
        assertFalse(manager.state.value.isMinimal)

        manager.setExpanded(false)
        assertEquals(IslandDisplayMode.COMPACT, manager.state.value.displayMode)
    }

    @Test
    fun `incoming call accepts into ongoing state and ticks elapsed seconds`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        manager.upsertActivity(
            IslandActivity.Call(
                id = "call_1",
                callerName = "Sam",
                state = CallState.INCOMING,
            ),
            promoteToFront = true,
        )

        manager.acceptCall("call_1")
        val ongoing = manager.state.value.primaryActivity as IslandActivity.Call
        assertEquals(CallState.ONGOING, ongoing.state)
        assertEquals(0L, ongoing.elapsedSeconds)

        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(3L, (manager.state.value.primaryActivity as IslandActivity.Call).elapsedSeconds)

        manager.removeActivity("call_1")
        assertTrue(manager.state.value.activities.isEmpty())
    }

    @Test
    fun `face id alert transitions from scanning to unlocked and auto dismisses`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        manager.triggerFaceIdAlert(
            label = "Face ID",
            scanDurationMillis = 1_000L,
            holdUnlockedMillis = 1_500L,
        )

        assertEquals(FaceIdState.SCANNING, (manager.state.value.primaryActivity as IslandActivity.FaceId).state)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(FaceIdState.UNLOCKED, (manager.state.value.primaryActivity as IslandActivity.FaceId).state)

        advanceTimeBy(1_500L)
        runCurrent()
        assertTrue(manager.state.value.activities.isEmpty())
    }

    @Test
    fun `arrivalEventId increments on new or promoted activity but not on silent ticks`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        assertEquals(0L, manager.state.value.arrivalEventId)

        manager.startCountdownTimer(id = "t1", label = "Timer", durationSeconds = 4L)
        val afterStart = manager.state.value.arrivalEventId
        assertEquals(1L, afterStart)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(afterStart, manager.state.value.arrivalEventId)

        manager.upsertActivity(
            IslandActivity.Notification(id = "n2", appName = "App", title = "Fresh", body = "Body"),
            promoteToFront = true,
        )
        assertEquals(2L, manager.state.value.arrivalEventId)
    }

    @Test
    fun `toggleExpandedCardMode switches between stack and carousel`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        assertEquals(ExpandedCardMode.STACK, manager.state.value.settings.expandedCardMode)

        manager.toggleExpandedCardMode()
        assertEquals(ExpandedCardMode.CAROUSEL, manager.state.value.settings.expandedCardMode)

        manager.toggleExpandedCardMode()
        assertEquals(ExpandedCardMode.STACK, manager.state.value.settings.expandedCardMode)
    }

    @Test
    fun `countdown timer ticks every second supports pause and removes itself at zero`() = runTest {
        val manager = ActivityStackManager(backgroundScope)

        manager.startCountdownTimer(
            id = "timer_1",
            label = "Coffee Timer",
            durationSeconds = 3L,
        )

        val initial = manager.state.value.primaryActivity as IslandActivity.Timer
        assertEquals(3L, initial.remainingSeconds)
        assertEquals("00:03", initial.compactBadge)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(2L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        manager.toggleTimerPaused("timer_1")
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(2L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        manager.toggleTimerPaused("timer_1")
        advanceTimeBy(2_000L)
        runCurrent()
        assertTrue(manager.state.value.activities.isEmpty())
    }

    @Test
    fun `pixel layout settings are sanitized and persisted via hook`() = runTest {
        var persisted: IslandSettings? = null
        val manager = ActivityStackManager(
            scope = backgroundScope,
            onSettingsPersisted = { persisted = it },
        )

        manager.updateSettings {
            it.copy(
                language = AppLanguage.GERMAN,
                glassMode = true,
                offsetXPx = 9999,
                offsetYPx = -50,
                compactWidthPx = 50,
                compactHeightPx = 999,
            )
        }

        val s = manager.state.value.settings
        assertEquals(AppLanguage.GERMAN, s.language)
        assertTrue(s.glassMode)
        assertEquals(IslandSettings.MAX_OFFSET_X_PX, s.offsetXPx)
        assertEquals(IslandSettings.MIN_OFFSET_Y_PX, s.offsetYPx)
        assertEquals(IslandSettings.MIN_WIDTH_PX, s.compactWidthPx)
        assertEquals(IslandSettings.MAX_HEIGHT_PX, s.compactHeightPx)
        assertEquals(s, persisted)
    }

    @Test
    fun `formatters support English default and Persian localized digits`() {
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianFormatters.toPersianDigits("1234567890"))
        assertEquals("85%", PersianFormatters.formatPercent(85, AppLanguage.ENGLISH))
        assertEquals("۸۵٪", PersianFormatters.formatPercent(85, AppLanguage.PERSIAN))
        assertEquals("01:30", PersianFormatters.formatDurationSeconds(90L, AppLanguage.ENGLISH))
        assertEquals("۰۱:۳۰", PersianFormatters.formatDurationSeconds(90L, AppLanguage.PERSIAN))
        assertEquals("32°C", PersianFormatters.formatTemperatureCelsius(320, AppLanguage.ENGLISH))
        assertEquals("۳۲°C", PersianFormatters.formatTemperatureCelsius(320, AppLanguage.PERSIAN))
    }
}