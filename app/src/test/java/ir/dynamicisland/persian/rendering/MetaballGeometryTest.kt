package ir.dynamicisland.persian.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandSettings
import ir.dynamicisland.persian.model.IslandUiState
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.rendering.GooeyRenderTier
import ir.dynamicisland.persian.ui.island.DynamicIslandView
import ir.dynamicisland.persian.ui.island.IslandTestTags
import ir.dynamicisland.persian.ui.theme.DynamicIslandTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DynamicIslandUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun idleStateHidesIslandCompletely() {
        val idleState = IslandUiState(
            activities = emptyList(),
            settings = IslandSettings(hideWhenIdle = true),
        )

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = idleState,
                    onToggleExpand = {},
                    onCollapse = {},
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.ROOT).assertDoesNotExist()
    }

    @Test
    fun compactPillAndSatelliteRenderAndFocusSecondaryOnClick() {
        var focusedId: String? = null
        var expandClicked = false

        val music = IslandActivity.Audio(
            isPlaying = true,
            volumePercent = 72,
            ringerMode = RingerState.NORMAL,
            trackTitle = "Midnight City",
            artist = "M83",
            hasMediaControls = true,
        )
        val timer = IslandActivity.Timer(
            id = "timer_1",
            label = "Focus",
            remainingSeconds = 45L,
            totalSeconds = 60L,
        )

        val state = IslandUiState(
            activities = listOf(music, timer),
            primaryActivityId = music.id,
            isExpanded = false,
            isMinimal = false,
        )

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = { expandClicked = true },
                    onCollapse = {},
                    onCycleStack = {},
                    onFocusActivity = { focusedId = it },
                    onDismissActivity = {},
                    renderTier = GooeyRenderTier.CANVAS_METABALL_NECK,
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL).assertIsDisplayed()
        composeRule.onNodeWithTag(IslandTestTags.SATELLITE).assertIsDisplayed()

        composeRule.onNodeWithTag(IslandTestTags.SATELLITE).performClick()
        assertEquals(timer.id, focusedId)

        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL).performClick()
        assertTrue(expandClicked)
    }

    @Test
    fun minimalBubbleRendersCleanly() {
        val timer = IslandActivity.Timer(
            id = "timer_min",
            label = "Timer",
            remainingSeconds = 30L,
            totalSeconds = 60L,
        )
        val state = IslandUiState(
            activities = listOf(timer),
            primaryActivityId = timer.id,
            isMinimal = true,
        )

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = {},
                    onCollapse = {},
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.MINIMAL_PILL).assertIsDisplayed()
    }

    @Test
    fun expandedVolumeUpdatesLivePercentageInMatteAndGlassModes() {
        var currentState by mutableStateOf(
            IslandUiState(
                activities = listOf(
                    IslandActivity.Audio(
                        isPlaying = false,
                        volumePercent = 65,
                        ringerMode = RingerState.NORMAL,
                        trackTitle = "Volume",
                        hasMediaControls = false,
                    )
                ),
                primaryActivityId = IslandActivity.Audio.ID,
                isExpanded = true,
                settings = IslandSettings(glassMode = false),
            )
        )

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = currentState,
                    onToggleExpand = {},
                    onCollapse = {},
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.EXPANDED_CARD).assertIsDisplayed()
        composeRule.onNodeWithText("65%").assertIsDisplayed()

        composeRule.runOnIdle {
            currentState = currentState.copy(
                activities = listOf(
                    IslandActivity.Audio(
                        isPlaying = false,
                        volumePercent = 40,
                        ringerMode = RingerState.NORMAL,
                        trackTitle = "Volume",
                        hasMediaControls = false,
                    )
                ),
                settings = currentState.settings.copy(glassMode = true),
            )
        }

        composeRule.onNodeWithText("40%").assertIsDisplayed()
        composeRule.onNodeWithTag(IslandTestTags.EXPANDED_CARD).assertIsDisplayed()
    }

    @Test
    fun expandedIncomingCallDisplaysCallerName() {
        val call = IslandActivity.Call(
            id = "call_ui",
            callerName = "Alex Rivera",
            subtitle = "Mobile",
            state = CallState.INCOMING,
        )
        val state = IslandUiState(
            activities = listOf(call),
            primaryActivityId = call.id,
            isExpanded = true,
        )

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = {},
                    onCollapse = {},
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.EXPANDED_CARD).assertIsDisplayed()
        composeRule.onNodeWithTag(IslandTestTags.ACTIVE_CARD).assertIsDisplayed()
        composeRule.onNodeWithText("Alex Rivera").assertIsDisplayed()
    }
}