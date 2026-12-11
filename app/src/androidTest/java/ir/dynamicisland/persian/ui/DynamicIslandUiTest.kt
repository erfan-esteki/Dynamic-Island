package ir.dynamicisland.persian.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandUiState
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.rendering.GooeyRenderTier
import ir.dynamicisland.persian.ui.island.DynamicIslandView
import ir.dynamicisland.persian.ui.island.IslandTestTags
import ir.dynamicisland.persian.ui.theme.DynamicIslandTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DynamicIslandUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleStackedState(expanded: Boolean = false): IslandUiState {
        val audio = IslandActivity.Audio(
            isPlaying = true,
            volumePercent = 70,
            ringerMode = RingerState.NORMAL,
            trackTitle = "پخش موسیقی",
            updatedAtMillis = 200L,
        )
        val battery = IslandActivity.Battery(
            levelPercent = 88,
            isCharging = true,
            chargeSource = ChargeSource.AC,
            updatedAtMillis = 100L,
        )
        return IslandUiState(
            activities = listOf(audio, battery),
            primaryActivityId = audio.id,
            isExpanded = expanded,
        )
    }

    @Test
    fun compactPillDisplaysPersianContentAndSatelliteForStackedActivities() {
        val state = sampleStackedState()

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = {},
                    onCollapse = {},
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                    renderTier = GooeyRenderTier.CANVAS_METABALL_NECK,
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL).assertIsDisplayed()
        composeRule.onNodeWithTag(IslandTestTags.SATELLITE).assertIsDisplayed()
        composeRule.onNodeWithText("پخش موسیقی").assertIsDisplayed()
        composeRule.onNodeWithText("۷۰٪").assertIsDisplayed()
    }

    @Test
    fun longPressExpandsCardAndGenieCollapseReturnsToCompactPill() {
        var state by mutableStateOf(sampleStackedState())

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = { state = state.copy(isExpanded = !state.isExpanded) },
                    onCollapse = { state = state.copy(isExpanded = false) },
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                    renderTier = GooeyRenderTier.CANVAS_METABALL_NECK,
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL)
            .performTouchInput { longClick() }

        composeRule.onNodeWithTag(IslandTestTags.EXPANDED_CARD).assertIsDisplayed()
        composeRule.onNodeWithTag(IslandTestTags.COLLAPSE_BUTTON).performClick()
        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL).assertIsDisplayed()
    }

    @Test
    fun pullDownOnCompactPillSpringsOpenAndSwipeUpOnHandleCollapsesWithGenieGulp() {
        var state by mutableStateOf(sampleStackedState())

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = { state = state.copy(isExpanded = !state.isExpanded) },
                    onCollapse = { state = state.copy(isExpanded = false) },
                    onCycleStack = {},
                    onFocusActivity = {},
                    onDismissActivity = {},
                    renderTier = GooeyRenderTier.CANVAS_METABALL_NECK,
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL)
            .performTouchInput { swipeDown(startY = top, endY = bottom + 80f) }

        composeRule.onNodeWithTag(IslandTestTags.EXPANDED_CARD).assertIsDisplayed()

        composeRule.onNodeWithTag(IslandTestTags.EXPANDED_COLLAPSE_HANDLE)
            .performTouchInput { swipeUp(startY = bottom, endY = top - 120f) }

        composeRule.onNodeWithTag(IslandTestTags.COMPACT_PILL).assertIsDisplayed()
    }

    @Test
    fun tappingSatelliteCyclesPrimaryActivityInStack() {
        var state by mutableStateOf(sampleStackedState())

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = {},
                    onCollapse = {},
                    onCycleStack = {
                        val nextId = state.secondaryActivity?.id ?: state.primaryActivityId
                        state = state.copy(primaryActivityId = nextId)
                    },
                    onFocusActivity = {},
                    onDismissActivity = {},
                    renderTier = GooeyRenderTier.CANVAS_METABALL_NECK,
                )
            }
        }

        composeRule.onNodeWithTag(IslandTestTags.SATELLITE).performClick()
        composeRule.onNodeWithText("در حال شارژ").assertIsDisplayed()
        composeRule.onNodeWithText("۸۸٪").assertIsDisplayed()
    }

    @Test
    fun expandedModeTogglesBetweenStackAndCarouselAndSwipesUpToGenieDismiss() {
        var state by mutableStateOf(sampleStackedState(expanded = true))

        composeRule.setContent {
            DynamicIslandTheme {
                DynamicIslandView(
                    state = state,
                    onToggleExpand = {},
                    onCollapse = { state = state.copy(isExpanded = false) },
                    onCycleStack = {},
                    onFocusActivity = { id -> state = state.copy(primaryActivityId = id) },
                    onDismissActivity = { id ->
                        val remaining = state.activities.filterNot { it.id == id }
                        state = state.copy(
                            activities = remaining,
                            primaryActivityId = remaining.firstOrNull()?.id,
                            isExpanded = remaining.isNotEmpty(),
                        )
                    },
                    onToggleCardMode = {
                        val nextMode = if (state.settings.expandedCardMode == ExpandedCardMode.STACK) {
                            ExpandedCardMode.CAROUSEL
                        } else {
                            ExpandedCardMode.STACK
                        }
                        state = state.copy(settings = state.settings.copy(expandedCardMode = nextMode))
                    },
                    renderTier = GooeyRenderTier.CANVAS_METABALL_NECK,
                )
            }
        }

        composeRule.onNodeWithText("پشته").assertIsDisplayed()
        composeRule.onNodeWithTag(IslandTestTags.MODE_TOGGLE_BUTTON).performClick()
        composeRule.onNodeWithText("چرخ‌وفلک").assertIsDisplayed()

        composeRule.onNodeWithTag(IslandTestTags.ACTIVE_CARD)
            .performTouchInput { swipeUp() }

        composeRule.onNodeWithText("در حال شارژ").assertIsDisplayed()
        composeRule.onNodeWithText("۸۸٪").assertIsDisplayed()
    }
}