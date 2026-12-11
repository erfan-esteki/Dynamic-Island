package ir.dynamicisland.persian.state

import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.RingerState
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
                appName = "پیام",
                title = "علی",
                body = "سلام",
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
    fun `arrivalEventId increments on new or promoted activity but not on silent ticks`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        assertEquals(0L, manager.state.value.arrivalEventId)

        manager.startCountdownTimer(id = "t1", label = "تایمر", durationSeconds = 4L)
        val afterStart = manager.state.value.arrivalEventId
        assertEquals(1L, afterStart)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(afterStart, manager.state.value.arrivalEventId)

        manager.upsertActivity(
            IslandActivity.Notification(id = "n2", appName = "اپ", title = "تازه", body = "متن"),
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
    fun `expand and collapse transitions respect non-empty stack`() = runTest {
        val manager = ActivityStackManager(backgroundScope)

        manager.setExpanded(true)
        assertFalse(manager.state.value.isExpanded)

        manager.upsertActivity(
            IslandActivity.Battery(levelPercent = 50, isCharging = true)
        )
        manager.toggleExpanded()
        assertTrue(manager.state.value.isExpanded)

        manager.removeActivity(IslandActivity.Battery.ID)
        assertFalse(manager.state.value.isExpanded)
        assertNull(manager.state.value.primaryActivity)
    }

    @Test
    fun `countdown timer ticks every second and removes itself at zero`() = runTest {
        val manager = ActivityStackManager(backgroundScope)

        manager.startCountdownTimer(
            id = "timer_1",
            label = "تایمر قهوه",
            durationSeconds = 3L,
        )

        val initial = manager.state.value.primaryActivity as IslandActivity.Timer
        assertEquals(3L, initial.remainingSeconds)
        assertEquals("۰۰:۰۳", initial.compactBadge)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(2L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(1L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        advanceTimeBy(1_000L)
        runCurrent()
        assertTrue(manager.state.value.activities.isEmpty())
    }

    @Test
    fun `timer ticks do not steal focus after user manually focuses another activity`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        manager.upsertActivity(IslandActivity.Battery(levelPercent = 64, isCharging = false))
        manager.startCountdownTimer(id = "timer_focus", label = "تایمر", durationSeconds = 5L)

        manager.focusActivity(IslandActivity.Battery.ID)
        assertEquals(IslandActivity.Battery.ID, manager.state.value.primaryActivity?.id)

        advanceTimeBy(2_000L)
        runCurrent()

        assertEquals(IslandActivity.Battery.ID, manager.state.value.primaryActivity?.id)
        val timer = manager.state.value.activities.first { it.id == "timer_focus" } as IslandActivity.Timer
        assertEquals(3L, timer.remainingSeconds)
    }

    @Test
    fun `restarting timer with same id cancels previous job cleanly`() = runTest {
        val manager = ActivityStackManager(backgroundScope)
        manager.startCountdownTimer(id = "demo_timer", label = "تایمر ۱", durationSeconds = 2L)

        advanceTimeBy(1_000L)
        runCurrent()
        manager.startCountdownTimer(id = "demo_timer", label = "تایمر ۲", durationSeconds = 4L)

        advanceTimeBy(2_000L)
        runCurrent()

        val active = manager.state.value.primaryActivity as IslandActivity.Timer
        assertEquals("تایمر ۲", active.label)
        assertEquals(2L, active.remainingSeconds)
    }

    @Test
    fun `persian formatters convert digits percentages and durations`() {
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianFormatters.toPersianDigits("1234567890"))
        assertEquals("۸۵٪", PersianFormatters.formatPercent(85))
        assertEquals("۰۱:۳۰", PersianFormatters.formatDurationSeconds(90L))
        assertEquals("۱:۰۵:۰۹", PersianFormatters.formatDurationSeconds(3909L))
        assertEquals("۳۲°C", PersianFormatters.formatTemperatureCelsius(320))
    }
}