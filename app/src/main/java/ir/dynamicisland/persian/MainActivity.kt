package ir.dynamicisland.persian.state

import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandDisplayMode
import ir.dynamicisland.persian.model.IslandSettings
import ir.dynamicisland.persian.model.RingerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityStackManagerTest {

    @Test
    fun idleStateIsHiddenWhenHideWhenIdleEnabled() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        val manager = ActivityStackManager(scope, clockMillis = { 1_000L })

        assertEquals(IslandDisplayMode.HIDDEN, manager.state.value.displayMode)
        assertFalse(manager.state.value.isVisible)

        manager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = true,
                volumePercent = 65,
                ringerMode = RingerState.NORMAL,
                trackTitle = "Track",
                artist = "Artist",
                hasMediaControls = true,
            ),
            promoteToFront = true,
        )
        assertEquals(IslandDisplayMode.COMPACT, manager.state.value.displayMode)
        assertTrue(manager.state.value.isVisible)

        manager.clearAllActivities()
        assertEquals(IslandDisplayMode.HIDDEN, manager.state.value.displayMode)
        assertFalse(manager.state.value.isVisible)
    }

    @Test
    fun volumeUpdatesLiveWithoutFreezingAndAutoHidesAfterTimeout() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        var now = 1_000L
        val manager = ActivityStackManager(scope, clockMillis = { now })

        manager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = false,
                volumePercent = 80,
                ringerMode = RingerState.NORMAL,
                trackTitle = "Volume",
            ),
            promoteToFront = true,
            autoHideAfterMillis = 4_000L,
        )
        assertEquals(80, (manager.state.value.primaryActivity as IslandActivity.Audio).volumePercent)

        now = 1_200L
        manager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = false,
                volumePercent = 65,
                ringerMode = RingerState.NORMAL,
                trackTitle = "Volume",
            ),
            promoteToFront = true,
            autoHideAfterMillis = 4_000L,
        )
        assertEquals(65, (manager.state.value.primaryActivity as IslandActivity.Audio).volumePercent)

        now = 1_400L
        manager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = false,
                volumePercent = 40,
                ringerMode = RingerState.NORMAL,
                trackTitle = "Volume",
            ),
            promoteToFront = true,
            autoHideAfterMillis = 4_000L,
        )
        assertEquals(40, (manager.state.value.primaryActivity as IslandActivity.Audio).volumePercent)

        scope.advanceTimeBy(4_100L)
        scope.runCurrent()
        assertNull(manager.state.value.primaryActivity)
        assertEquals(IslandDisplayMode.HIDDEN, manager.state.value.displayMode)
    }

    @Test
    fun priorityOrderingAndCycleAcrossMultipleActivities() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        val manager = ActivityStackManager(scope, clockMillis = { 2_000L })

        manager.upsertActivity(
            IslandActivity.Audio(
                isPlaying = true,
                volumePercent = 70,
                ringerMode = RingerState.NORMAL,
                trackTitle = "Song",
                hasMediaControls = true,
            )
        )
        manager.upsertActivity(
            IslandActivity.Call(
                id = "call_1",
                callerName = "Alex",
                state = CallState.INCOMING,
            )
        )

        assertEquals("call_1", manager.state.value.primaryActivity?.id)
        assertEquals(IslandActivity.Audio.ID, manager.state.value.secondaryActivity?.id)

        manager.cyclePrimaryActivity(1)
        assertEquals(IslandActivity.Audio.ID, manager.state.value.primaryActivity?.id)

        manager.toggleExpanded()
        assertEquals(IslandDisplayMode.EXPANDED, manager.state.value.displayMode)

        manager.toggleMinimal()
        assertEquals(IslandDisplayMode.MINIMAL, manager.state.value.displayMode)
    }

    @Test
    fun countdownTimerTicksPausesResumesAndRemovesAtZero() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        val manager = ActivityStackManager(scope, clockMillis = { 3_000L })

        manager.startCountdownTimer(id = "t1", label = "Timer", durationSeconds = 3L)
        assertEquals(3L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        scope.advanceTimeBy(1_050L)
        scope.runCurrent()
        assertEquals(2L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        manager.toggleTimerPaused("t1")
        assertTrue((manager.state.value.primaryActivity as IslandActivity.Timer).isPaused)

        scope.advanceTimeBy(2_000L)
        scope.runCurrent()
        assertEquals(2L, (manager.state.value.primaryActivity as IslandActivity.Timer).remainingSeconds)

        manager.toggleTimerPaused("t1")
        scope.advanceTimeBy(2_100L)
        scope.runCurrent()
        assertNull(manager.state.value.primaryActivity)
    }

    @Test
    fun acceptCallStartsTickerAndTogglesMuteAndSpeaker() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        val manager = ActivityStackManager(scope, clockMillis = { 4_000L })

        manager.upsertActivity(
            IslandActivity.Call(
                id = "call_live",
                callerName = "Sam",
                state = CallState.INCOMING,
            ),
            promoteToFront = true,
        )

        manager.acceptCall("call_live")
        scope.advanceTimeBy(2_050L)
        scope.runCurrent()

        val ongoing = manager.state.value.primaryActivity as IslandActivity.Call
        assertEquals(CallState.ONGOING, ongoing.state)
        assertEquals(2L, ongoing.elapsedSeconds)

        manager.toggleCallMute("call_live")
        manager.toggleCallSpeaker("call_live")
        val updated = manager.state.value.primaryActivity as IslandActivity.Call
        assertTrue(updated.isMuted)
        assertTrue(updated.isSpeakerOn)

        manager.removeActivity("call_live")
        assertNull(manager.state.value.primaryActivity)
    }

    @Test
    fun settingsSanitizeClampsBoundsCorrectly() {
        val dirty = IslandSettings(
            autoHideSeconds = 999,
            offsetXPx = -9999,
            offsetYPx = -50,
            compactWidthPx = 50,
            compactHeightPx = 999,
            glowIntensity = 3.5f,
        )
        val clean = dirty.sanitized()
        assertEquals(IslandSettings.MAX_AUTO_HIDE_SEC, clean.autoHideSeconds)
        assertEquals(IslandSettings.MIN_OFFSET_X_PX, clean.offsetXPx)
        assertEquals(IslandSettings.MIN_OFFSET_Y_PX, clean.offsetYPx)
        assertEquals(IslandSettings.MIN_WIDTH_PX, clean.compactWidthPx)
        assertEquals(IslandSettings.MAX_HEIGHT_PX, clean.compactHeightPx)
        assertEquals(1f, clean.glowIntensity, 0.0001f)
    }
}