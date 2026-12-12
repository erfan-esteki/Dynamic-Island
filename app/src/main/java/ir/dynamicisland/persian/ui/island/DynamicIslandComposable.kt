package ir.dynamicisland.persian.ui.island

/*
 * Apple-spec Dynamic Island UI for Android (v1.3.0):
 * - Compact: 230x36.67pt proportion (respecting pixel overrides), leading/trailing regions around
 *   the centered punch-hole camera read as one cohesive unit.
 * - Minimal & Satellite: 36.67-45x36.67pt matte black (or frosted glass) bubble.
 * - Expanded: 371pt width proportion, 84-160pt height, 44pt outer corner radius, 14pt margin,
 *   concentric inner radii (outer - margin), four regions (leading, trailing, center, bottom),
 *   bold medium+ glanceable typography, minimal linear icons, max 1-2 essential controls.
 * - Default matte black opaque with subtle accent key line; optional real frosted Glass mode.
 * - Smooth spring morph transitions (< 2s, no jumps, no gooey drips, no square corners).
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeDown
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.dynamicisland.persian.R
import ir.dynamicisland.persian.model.BluetoothDeviceKind
import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.FaceIdState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandDisplayMode
import ir.dynamicisland.persian.model.IslandUiState
import ir.dynamicisland.persian.model.NavDirection
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.rendering.GooeyIslandSurface
import ir.dynamicisland.persian.rendering.GooeyRenderTier
import ir.dynamicisland.persian.rendering.resolveGooeyRenderTier
import ir.dynamicisland.persian.ui.theme.IslandDesignTokens
import ir.dynamicisland.persian.ui.theme.LocalAppLanguage
import ir.dynamicisland.persian.ui.theme.LocalHostContext
import ir.dynamicisland.persian.util.AppIconCache
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.PersianFormatters
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object IslandTestTags {
    const val ROOT = "island_root"
    const val COMPACT_PILL = "island_compact_pill"
    const val MINIMAL_PILL = "island_minimal_pill"
    const val SATELLITE = "island_satellite"
    const val EXPANDED_CARD = "island_expanded_card"
    const val COLLAPSE_BUTTON = "island_collapse_button"
    const val EXPANDED_COLLAPSE_HANDLE = "island_expanded_collapse_handle"
    const val CYCLE_BUTTON = "island_cycle_button"
    const val MODE_TOGGLE_BUTTON = "island_mode_toggle_button"
    const val CARD_DECK = "island_card_deck"
    const val ACTIVE_CARD = "island_active_card"
    const val RIPPLE_OVERLAY = "island_ripple_overlay"
}

private enum class ExpandedDragAxis {
    NONE,
    HORIZONTAL,
    VERTICAL,
}

private val AppleMorphDpSpring = spring<Dp>(
    dampingRatio = 0.82f,
    stiffness = 380f,
)

private val AppleMorphFloatSpring = spring<Float>(
    dampingRatio = 0.84f,
    stiffness = 400f,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandView(
    state: IslandUiState,
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onCycleStack: (Int) -> Unit,
    onFocusActivity: (String) -> Unit,
    onDismissActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
    onToggleMinimal: () -> Unit = {},
    onToggleCardMode: () -> Unit = {},
    onToggleMute: (() -> Unit)? = null,
    onMediaPlayPause: (() -> Unit)? = null,
    onMediaNext: (() -> Unit)? = null,
    onMediaPrevious: (() -> Unit)? = null,
    onAcceptCall: ((IslandActivity.Call) -> Unit)? = null,
    onDeclineCall: ((IslandActivity.Call) -> Unit)? = null,
    onToggleCallSpeaker: ((IslandActivity.Call) -> Unit)? = null,
    onToggleCallMute: ((IslandActivity.Call) -> Unit)? = null,
    onToggleTimerPause: ((String) -> Unit)? = null,
    onOpenActivity: ((IslandActivity) -> Unit)? = null,
    renderTier: GooeyRenderTier = resolveGooeyRenderTier(),
) {
    if (!state.isVisible) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val primary = state.primaryActivity
    val secondary = state.secondaryActivity
    val mode = state.displayMode
    val isExpanded = mode == IslandDisplayMode.EXPANDED && primary != null
    val isMinimal = mode == IslandDisplayMode.MINIMAL && primary != null
    val hasSatellite = !isExpanded && !isMinimal && secondary != null
    val glassMode = state.settings.glassMode

    // Scale Apple reference proportions cleanly to Android device width
    val screenScale = (screenWidthDp / IslandDesignTokens.ReferenceScreenWidthDp).coerceIn(0.86f, 1.12f)
    val horizontalSafeMargin = 11.dp
    val maxExpandedWidth = minOf(
        (IslandDesignTokens.ExpandedReferenceWidth.value * screenScale).dp,
        (screenWidthDp.dp - horizontalSafeMargin * 2).coerceAtLeast(280.dp),
    )

    // Pixel-precise compact pill dimensions persisted in Settings
    val configuredCompactW = with(density) { state.settings.compactWidthPx.toDp() }
        .coerceIn(148.dp, maxExpandedWidth)
    val configuredCompactH = with(density) { state.settings.compactHeightPx.toDp() }
        .coerceIn(32.dp, 56.dp)

    val pullDragY = remember { Animatable(0f) }
    val pullExpandThresholdPx = with(density) { 26.dp.toPx() }
    val pullProgress = (pullDragY.value / pullExpandThresholdPx).coerceIn(0f, 1f)

    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            pullDragY.snapTo(0f)
        }
    }

    val targetExpandedHeight = remember(primary, state.activities.size) {
        expandedHeightForActivity(
            activity = primary,
            hasMultiple = state.activities.size > 1,
        )
    }

    val targetPillWidth = when {
        isExpanded -> maxExpandedWidth
        isMinimal -> IslandDesignTokens.MinimalDefaultWidth
        primary != null -> (configuredCompactW + (pullProgress * 14f).dp).coerceAtMost(maxExpandedWidth)
        else -> minOf(140.dp, configuredCompactW)
    }

    val targetPillHeight = when {
        isExpanded -> targetExpandedHeight
        isMinimal -> configuredCompactH.coerceIn(34.dp, 42.dp)
        else -> configuredCompactH + (pullProgress * 8f).dp
    }

    val pillWidth by animateDpAsState(
        targetValue = targetPillWidth,
        animationSpec = AppleMorphDpSpring,
        label = "appleIslandWidth",
    )

    val pillHeight by animateDpAsState(
        targetValue = targetPillHeight,
        animationSpec = AppleMorphDpSpring,
        label = "appleIslandHeight",
    )

    // Apple spec: pill fully rounded (height / 2), expanded = 44dp (clamped to height / 2 for 84-88dp cards)
    val targetCornerRadius = if (isExpanded) {
        minOf(IslandDesignTokens.ExpandedCornerRadius, targetPillHeight / 2f)
    } else {
        targetPillHeight / 2f
    }

    val cornerRadius by animateDpAsState(
        targetValue = targetCornerRadius,
        animationSpec = AppleMorphDpSpring,
        label = "appleIslandCornerRadius",
    )

    val satellitePresence by animateFloatAsState(
        targetValue = if (hasSatellite) 1f else 0f,
        animationSpec = AppleMorphFloatSpring,
        label = "appleSatellitePresence",
    )

    val clampedPresence = satellitePresence.coerceIn(0f, 1f)
    val satelliteDiameter = configuredCompactH.coerceIn(34.dp, 42.dp)
    val satelliteGap = IslandDesignTokens.SatelliteGap
    val extraSatWidth = (satelliteDiameter + satelliteGap) * clampedPresence

    val accentColor = resolveActivityAccent(primary)
    val surfacePadding = 16.dp
    val surfaceWidth = pillWidth + extraSatWidth + surfacePadding * 2
    val surfaceHeight = pillHeight + surfacePadding * 2
    val expandLabel = stringResource(R.string.island_cd_expand_label)

    val compactVerticalGesture = Modifier.pointerInput(primary?.id, isMinimal, state.settings.hapticEnabled) {
        if (primary == null) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalY = 0f
            var hapticFired = false
            val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                totalY = over + if (over >= 0f) viewConfiguration.touchSlop else -viewConfiguration.touchSlop
            }
            if (slop != null) {
                if (totalY > 0f) {
                    scope.launch { pullDragY.snapTo(totalY) }
                }
                val finished = verticalDrag(slop.id) { change ->
                    val dy = change.positionChange().y
                    totalY += dy
                    change.consume()
                    if (totalY > 0f) {
                        scope.launch { pullDragY.snapTo(totalY) }
                        if (!hapticFired && totalY >= pullExpandThresholdPx) {
                            hapticFired = true
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    } else {
                        scope.launch { pullDragY.snapTo(0f) }
                    }
                }
                if (finished && totalY >= pullExpandThresholdPx) {
                    scope.launch { pullDragY.snapTo(0f) }
                    onToggleExpand()
                } else if (finished && totalY <= -pullExpandThresholdPx) {
                    if (state.settings.hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scope.launch { pullDragY.snapTo(0f) }
                    if (isMinimal) {
                        onDismissActivity(primary.id)
                    } else {
                        onToggleMinimal()
                    }
                } else {
                    scope.launch {
                        pullDragY.animateTo(
                            targetValue = 0f,
                            animationSpec = AppleMorphFloatSpring,
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .testTag(IslandTestTags.ROOT)
            .width(surfaceWidth)
            .height(surfaceHeight),
        contentAlignment = Alignment.Center,
    ) {
        GooeyIslandSurface(
            pillWidth = pillWidth,
            pillHeight = pillHeight,
            pillCornerRadius = cornerRadius,
            satellitePresence = clampedPresence,
            satelliteDiameter = satelliteDiameter,
            satelliteGap = satelliteGap,
            glowColor = accentColor,
            glowIntensity = state.settings.glowIntensity,
            satelliteOnLeft = isRtl,
            glassMode = glassMode,
            renderTier = renderTier,
            modifier = Modifier
                .width(surfaceWidth)
                .height(surfaceHeight),
        ) {
            AnimatedContent(
                targetState = Triple(isExpanded, isMinimal, primary?.id),
                transitionSpec = {
                    (fadeIn(animationSpec = tween(durationMillis = 190, easing = LinearOutSlowInEasing)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 120, easing = LinearOutSlowInEasing)))
                        .using(SizeTransform(clip = false))
                },
                modifier = Modifier.align(Alignment.Center),
                label = "appleIslandContentMorph",
            ) { (expanded, minimal, _) ->
                if (expanded && primary != null) {
                    AppleExpandedIslandContent(
                        primary = primary,
                        allActivities = state.activities,
                        outerCornerRadius = cornerRadius,
                        glassMode = glassMode,
                        hapticEnabled = state.settings.hapticEnabled,
                        onCollapse = {
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onCollapse()
                        },
                        onCycleStack = { step ->
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onCycleStack(step)
                        },
                        onDismissActivity = { id ->
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onDismissActivity(id)
                        },
                        onToggleMute = onToggleMute,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaNext = onMediaNext,
                        onAcceptCall = onAcceptCall,
                        onDeclineCall = onDeclineCall,
                        onToggleCallSpeaker = onToggleCallSpeaker,
                        onToggleCallMute = onToggleCallMute,
                        onToggleTimerPause = onToggleTimerPause,
                        onOpenActivity = onOpenActivity,
                        modifier = Modifier
                            .testTag(IslandTestTags.EXPANDED_CARD)
                            .width(pillWidth)
                            .height(pillHeight)
                            .clip(RoundedCornerShape(cornerRadius)),
                    )
                } else if (minimal && primary != null) {
                    AppleMinimalBubbleContent(
                        activity = primary,
                        accentColor = accentColor,
                        modifier = Modifier
                            .testTag(IslandTestTags.MINIMAL_PILL)
                            .width(pillWidth)
                            .height(pillHeight)
                            .clip(RoundedCornerShape(cornerRadius))
                            .then(compactVerticalGesture)
                            .combinedClickable(
                                onClick = {
                                    if (state.settings.hapticEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onToggleMinimal()
                                },
                                onLongClick = {
                                    if (state.settings.hapticEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onToggleExpand()
                                },
                                onLongClickLabel = expandLabel,
                            ),
                    )
                } else {
                    Row(
                        modifier = Modifier.width(pillWidth + extraSatWidth),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        AppleCompactPillContent(
                            activity = primary,
                            accentColor = accentColor,
                            modifier = Modifier
                                .testTag(IslandTestTags.COMPACT_PILL)
                                .width(pillWidth)
                                .height(pillHeight)
                                .clip(RoundedCornerShape(cornerRadius))
                                .then(compactVerticalGesture)
                                .combinedClickable(
                                    onClick = {
                                        if (primary != null) {
                                            if (state.settings.hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onToggleExpand()
                                        }
                                    },
                                    onLongClick = {
                                        if (primary != null) {
                                            if (state.settings.hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            onToggleExpand()
                                        }
                                    },
                                    onLongClickLabel = expandLabel,
                                ),
                        )

                        if (extraSatWidth > 0.dp) {
                            Box(
                                modifier = Modifier
                                    .width(extraSatWidth)
                                    .height(satelliteDiameter),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                if (secondary != null && clampedPresence > 0.05f) {
                                    Box(
                                        modifier = Modifier
                                            .testTag(IslandTestTags.SATELLITE)
                                            .size(satelliteDiameter)
                                            .graphicsLayer {
                                                alpha = clampedPresence
                                                scaleX = 0.75f + 0.25f * clampedPresence
                                                scaleY = 0.75f + 0.25f * clampedPresence
                                            }
                                            .clip(CircleShape)
                                            .clickable(enabled = hasSatellite) {
                                                if (state.settings.hapticEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                onFocusActivity(secondary.id)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ActivityVisualGlyph(
                                            activity = secondary,
                                            accentColor = resolveActivityAccent(secondary),
                                            size = 18.dp,
                                            preferAlbumArt = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Minimal state: 36.67–45pt x 36.67pt clean detached bubble displaying a single glanceable glyph.
 */
@Composable
private fun AppleMinimalBubbleContent(
    activity: IslandActivity,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        ActivityVisualGlyph(
            activity = activity,
            accentColor = accentColor,
            size = 18.dp,
            preferAlbumArt = false,
        )
    }
}

/**
 * Compact state: 230x36.67pt proportion with Leading region (left of centered punch-hole camera)
 * and Trailing region (right of camera) read together as a single cohesive Apple pill.
 */
@Composable
private fun AppleCompactPillContent(
    activity: IslandActivity?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current

    Row(
        modifier = modifier.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (activity == null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(IslandDesignTokens.VolumeBlue)
            )
            Spacer(modifier = Modifier.width(IslandDesignTokens.CameraCutoutSafeGap))
            Text(
                text = stringResource(R.string.island_idle_title),
                style = MaterialTheme.typography.labelMedium,
                color = IslandDesignTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            // LEADING region (left of centered punch-hole camera)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier.weight(1f),
            ) {
                ActivityVisualGlyph(
                    activity = activity,
                    accentColor = accentColor,
                    size = 20.dp,
                    preferAlbumArt = activity is IslandActivity.Audio && activity.isPlaying,
                )
                if (shouldShowCompactLeadingLabel(activity)) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = compactLeadingLabel(activity, language),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = IslandDesignTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Centered punch-hole camera exclusion zone so content never sits under the lens
            Spacer(modifier = Modifier.width(IslandDesignTokens.CameraCutoutSafeGap))

            // TRAILING region (right of centered punch-hole camera)
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                when {
                    activity is IslandActivity.Audio && isVolumeOnlyAudio(activity) -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SlimProgressBar(
                                progress = activity.volumePercent / 100f,
                                fillColor = IslandDesignTokens.TextPrimary,
                                trackColor = IslandDesignTokens.TrackBackground,
                                height = 4.dp,
                                modifier = Modifier.width(30.dp),
                            )
                            Text(
                                text = PersianFormatters.formatPercent(activity.volumePercent, language),
                                style = MaterialTheme.typography.labelLarge,
                                color = IslandDesignTokens.TextPrimary,
                                maxLines = 1,
                            )
                        }
                    }

                    activity is IslandActivity.Audio && activity.isPlaying -> {
                        AudioWaveformBars(
                            color = accentColor,
                            barCount = 4,
                            maxBarHeight = 14.dp,
                            active = true,
                        )
                    }

                    activity is IslandActivity.FaceId -> {
                        FaceIdPulseIndicator(
                            color = accentColor,
                            unlocked = activity.state == FaceIdState.UNLOCKED,
                        )
                    }

                    else -> {
                        Text(
                            text = localizedCompactBadge(activity, language),
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Expanded state: 371pt width, 84-160pt height, 44pt corner radius, 14pt margin,
 * concentric inner radii, four regions (leading, trailing, center, bottom),
 * bold medium+ glanceable info, and max 1-2 essential controls.
 */
@Composable
private fun AppleExpandedIslandContent(
    primary: IslandActivity,
    allActivities: List<IslandActivity>,
    outerCornerRadius: Dp,
    glassMode: Boolean,
    hapticEnabled: Boolean,
    onCollapse: () -> Unit,
    onCycleStack: (Int) -> Unit,
    onDismissActivity: (String) -> Unit,
    onToggleMute: (() -> Unit)?,
    onMediaPlayPause: (() -> Unit)?,
    onMediaNext: (() -> Unit)?,
    onAcceptCall: ((IslandActivity.Call) -> Unit)?,
    onDeclineCall: ((IslandActivity.Call) -> Unit)?,
    onToggleCallSpeaker: ((IslandActivity.Call) -> Unit)?,
    onToggleCallMute: ((IslandActivity.Call) -> Unit)?,
    onToggleTimerPause: ((String) -> Unit)?,
    onOpenActivity: ((IslandActivity) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val innerMargin = IslandDesignTokens.ExpandedInnerMargin
    // Official Apple concentric geometry: innerRadius = outerRadius - margin
    val concentricRadius = (outerCornerRadius - innerMargin).coerceIn(14.dp, 30.dp)

    val dragX = remember(primary.id) { Animatable(0f) }
    val dragY = remember(primary.id) { Animatable(0f) }
    val cycleThresholdPx = with(density) { 52.dp.toPx() }
    val collapseThresholdPx = with(density) { 44.dp.toPx() }
    val axisSlopPx = with(density) { 10.dp.toPx() }

    val gestureModifier = Modifier.pointerInput(primary.id, allActivities.size, hapticEnabled) {
        var axis = ExpandedDragAxis.NONE
        var totalX = 0f
        var totalY = 0f
        detectDragGestures(
            onDragStart = {
                axis = ExpandedDragAxis.NONE
                totalX = 0f
                totalY = 0f
            },
            onDrag = { change, dragAmount ->
                totalX += dragAmount.x
                totalY += dragAmount.y
                if (axis == ExpandedDragAxis.NONE && (abs(totalX) > axisSlopPx || abs(totalY) > axisSlopPx)) {
                    axis = if (abs(totalY) >= abs(totalX) && totalY < 0f) {
                        ExpandedDragAxis.VERTICAL
                    } else if (allActivities.size > 1 && abs(totalX) > abs(totalY)) {
                        ExpandedDragAxis.HORIZONTAL
                    } else {
                        ExpandedDragAxis.VERTICAL
                    }
                }
                when (axis) {
                    ExpandedDragAxis.HORIZONTAL -> {
                        if (allActivities.size > 1) {
                            change.consume()
                            scope.launch {
                                dragX.snapTo(totalX.coerceIn(-cycleThresholdPx * 1.4f, cycleThresholdPx * 1.4f))
                            }
                        }
                    }

                    ExpandedDragAxis.VERTICAL -> {
                        if (totalY < 0f) {
                            change.consume()
                            scope.launch {
                                dragY.snapTo(totalY.coerceIn(-collapseThresholdPx * 1.5f, 0f))
                            }
                        }
                    }

                    ExpandedDragAxis.NONE -> Unit
                }
            },
            onDragEnd = {
                when (axis) {
                    ExpandedDragAxis.HORIZONTAL -> {
                        if (allActivities.size > 1 && abs(dragX.value) >= cycleThresholdPx) {
                            onCycleStack(if (dragX.value < 0f) 1 else -1)
                        }
                        scope.launch { dragX.animateTo(0f, AppleMorphFloatSpring) }
                    }

                    ExpandedDragAxis.VERTICAL -> {
                        if (dragY.value <= -collapseThresholdPx) {
                            onCollapse()
                        }
                        scope.launch { dragY.animateTo(0f, AppleMorphFloatSpring) }
                    }

                    ExpandedDragAxis.NONE -> Unit
                }
            },
            onDragCancel = {
                scope.launch {
                    dragX.animateTo(0f, AppleMorphFloatSpring)
                    dragY.animateTo(0f, AppleMorphFloatSpring)
                }
            },
        )
    }

    Column(
        modifier = modifier
            .testTag(IslandTestTags.CARD_DECK)
            .then(gestureModifier)
            .graphicsLayer {
                translationX = dragX.value * 0.25f
                translationY = dragY.value * 0.22f
            }
            .padding(innerMargin),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .testTag(IslandTestTags.ACTIVE_CARD)
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (primary) {
                is IslandActivity.Call -> ExpandedCallContent(
                    call = primary,
                    concentricRadius = concentricRadius,
                    glassMode = glassMode,
                    onAccept = onAcceptCall,
                    onDecline = onDeclineCall,
                    onToggleMute = onToggleCallMute,
                    onToggleSpeaker = onToggleCallSpeaker,
                )

                is IslandActivity.Audio -> {
                    if (isVolumeOnlyAudio(primary)) {
                        ExpandedVolumeContent(
                            audio = primary,
                            glassMode = glassMode,
                            onToggleMute = onToggleMute,
                        )
                    } else {
                        ExpandedMusicContent(
                            audio = primary,
                            concentricRadius = concentricRadius,
                            glassMode = glassMode,
                            onPlayPause = onMediaPlayPause,
                            onNext = onMediaNext,
                            onOpen = onOpenActivity,
                        )
                    }
                }

                is IslandActivity.Timer -> ExpandedTimerContent(
                    timer = primary,
                    glassMode = glassMode,
                    onTogglePause = onToggleTimerPause,
                    onDismiss = { onDismissActivity(primary.id) },
                )

                is IslandActivity.Battery -> ExpandedBatteryContent(
                    battery = primary,
                    concentricRadius = concentricRadius,
                )

                is IslandActivity.Bluetooth -> ExpandedBluetoothContent(
                    bluetooth = primary,
                    concentricRadius = concentricRadius,
                )

                is IslandActivity.FaceId -> ExpandedFaceIdContent(
                    faceId = primary,
                )

                is IslandActivity.Navigation -> ExpandedNavigationContent(
                    navigation = primary,
                    concentricRadius = concentricRadius,
                    glassMode = glassMode,
                    onOpen = onOpenActivity,
                )

                is IslandActivity.LiveScore -> ExpandedLiveScoreContent(
                    score = primary,
                    concentricRadius = concentricRadius,
                )

                is IslandActivity.Payment -> ExpandedPaymentContent(
                    payment = primary,
                    concentricRadius = concentricRadius,
                )

                is IslandActivity.Notification -> ExpandedNotificationContent(
                    notification = primary,
                    concentricRadius = concentricRadius,
                    glassMode = glassMode,
                    onOpen = onOpenActivity,
                    onDismiss = { onDismissActivity(primary.id) },
                )

                is IslandActivity.Volume -> ExpandedVolumeContent(
                    audio = IslandActivity.Audio(
                        isPlaying = false,
                        volumePercent = primary.volumePercent,
                        ringerMode = primary.ringerMode,
                        updatedAtMillis = primary.updatedAtMillis,
                    ),
                    glassMode = glassMode,
                    onToggleMute = onToggleMute,
                )
            }
        }

        // Subtle multi-activity page indicator dots only when 2+ live activities exist
        if (allActivities.size > 1) {
            Row(
                modifier = Modifier
                    .testTag(IslandTestTags.EXPANDED_COLLAPSE_HANDLE)
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag(IslandTestTags.CYCLE_BUTTON)
                        .clickable { onCycleStack(1) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    allActivities.forEach { item ->
                        val active = item.id == primary.id
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 14.dp else 5.dp, height = 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) resolveActivityAccent(primary)
                                    else IslandDesignTokens.TrackBackground
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Apple Expanded Incoming / Ongoing Call:
 * Height ~88dp, outer radius 44dp, 14dp margin -> concentric 52dp avatar & call circles.
 * Leading: Avatar + Caller Name & subtitle. Trailing: Red Decline/End & Green Accept (or Mute).
 */
@Composable
private fun ExpandedCallContent(
    call: IslandActivity.Call,
    concentricRadius: Dp,
    glassMode: Boolean,
    onAccept: ((IslandActivity.Call) -> Unit)?,
    onDecline: ((IslandActivity.Call) -> Unit)?,
    onToggleMute: ((IslandActivity.Call) -> Unit)?,
    onToggleSpeaker: ((IslandActivity.Call) -> Unit)?,
) {
    val language = LocalAppLanguage.current
    val initial = call.callerName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Leading + Center: Concentric circular avatar + bold caller name & subtitle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(concentricRadius.coerceAtMost(26.dp)))
                    .background(Color(0xFF2C2C2E)),
                contentAlignment = Alignment.Center,
            ) {
                val hostContext = LocalHostContext.current ?: LocalContext.current
                val avatarBitmap = remember(call.iconKey, call.packageName) {
                    AppIconCache.resolveIcon(hostContext, call.iconKey, call.packageName)
                }
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = call.callerName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleLarge,
                        color = IslandDesignTokens.TextPrimary,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = if (call.state == CallState.ONGOING) {
                        PersianFormatters.formatDurationSeconds(call.elapsedSeconds, language)
                    } else {
                        localizedDetailSubtitle(call, language)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (call.state == CallState.ONGOING) {
                        IslandDesignTokens.CallAcceptGreen
                    } else {
                        IslandDesignTokens.TextSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = localizedCompactTitle(call, language),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    ),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Trailing: Max 2 concentric circular call buttons (Red & Green for incoming; Mute/Speaker & Red End for ongoing)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (call.state == CallState.INCOMING) {
                CircularActionButton(
                    icon = Icons.Rounded.CallEnd,
                    contentDescription = stringResource(R.string.island_cd_decline_call),
                    backgroundColor = IslandDesignTokens.CallDeclineRed,
                    iconTint = Color.White,
                    size = 48.dp,
                    onClick = { onDecline?.invoke(call) },
                )
                CircularActionButton(
                    icon = Icons.Rounded.Call,
                    contentDescription = stringResource(R.string.island_cd_accept_call),
                    backgroundColor = IslandDesignTokens.CallAcceptGreen,
                    iconTint = Color.White,
                    size = 48.dp,
                    onClick = { onAccept?.invoke(call) },
                )
            } else {
                val muteBg = if (call.isMuted) {
                    IslandDesignTokens.TextPrimary
                } else if (glassMode) {
                    IslandDesignTokens.GlassControlFill
                } else {
                    IslandDesignTokens.MatteControlFill
                }
                CircularActionButton(
                    icon = if (call.isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    contentDescription = stringResource(R.string.island_cd_mute),
                    backgroundColor = muteBg,
                    iconTint = if (call.isMuted) Color.Black else Color.White,
                    size = 44.dp,
                    onClick = {
                        if (onToggleMute != null) {
                            onToggleMute(call)
                        } else {
                            onToggleSpeaker?.invoke(call)
                        }
                    },
                )
                CircularActionButton(
                    icon = Icons.Rounded.CallEnd,
                    contentDescription = stringResource(R.string.island_cd_hang_up),
                    backgroundColor = IslandDesignTokens.CallDeclineRed,
                    iconTint = Color.White,
                    size = 48.dp,
                    onClick = { onDecline?.invoke(call) },
                )
            }
        }
    }
}

/**
 * Apple Expanded Music Player:
 * Height ~152dp, outer radius 44dp, 14dp margin.
 * Leading: Album art (concentric rounded tile). Center: Bold track title + artist.
 * Trailing: Live waveform. Bottom: Slim progress/volume bar + 2 essential controls (Play/Pause, Next).
 */
@Composable
private fun ExpandedMusicContent(
    audio: IslandActivity.Audio,
    concentricRadius: Dp,
    glassMode: Boolean,
    onPlayPause: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onOpen: ((IslandActivity) -> Unit)?,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(audio)
    val artCorner = (concentricRadius * 0.62f).coerceIn(12.dp, 18.dp)
    val controlBg = if (glassMode) IslandDesignTokens.GlassControlFill else IslandDesignTokens.MatteControlFill

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top row: Leading album art + Center title/artist + Trailing live waveform
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = onOpen != null) { onOpen?.invoke(audio) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(artCorner))
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    ActivityVisualGlyph(
                        activity = audio,
                        accentColor = accent,
                        size = 54.dp,
                        preferAlbumArt = true,
                        fallbackIconSize = 26.dp,
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = localizedCompactTitle(audio, language),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = IslandDesignTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = localizedDetailSubtitle(audio, language),
                        style = MaterialTheme.typography.bodySmall,
                        color = IslandDesignTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AudioWaveformBars(
                color = accent,
                barCount = 4,
                maxBarHeight = 20.dp,
                active = audio.isPlaying,
            )
        }

        // Bottom region: Slim live volume/level bar + 2 essential controls (Play/Pause, Skip Next)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                SlimProgressBar(
                    progress = audio.volumePercent / 100f,
                    fillColor = IslandDesignTokens.TextPrimary,
                    trackColor = IslandDesignTokens.TrackBackground,
                    height = 5.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = PersianFormatters.formatPercent(audio.volumePercent, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = IslandDesignTokens.TextSecondary,
                    maxLines = 1,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularActionButton(
                    icon = if (audio.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.island_cd_play_pause),
                    backgroundColor = IslandDesignTokens.TextPrimary,
                    iconTint = Color.Black,
                    size = 44.dp,
                    onClick = { onPlayPause?.invoke() },
                )
                CircularActionButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.island_cd_next),
                    backgroundColor = controlBg,
                    iconTint = IslandDesignTokens.TextPrimary,
                    size = 44.dp,
                    onClick = { onNext?.invoke() },
                )
            }
        }
    }
}

/**
 * Apple Expanded Volume Island:
 * Speaker icon + bold live percentage (e.g. 65%) + slim animated volume bar + Mute button.
 */
@Composable
private fun ExpandedVolumeContent(
    audio: IslandActivity.Audio,
    glassMode: Boolean,
    onToggleMute: (() -> Unit)?,
) {
    val language = LocalAppLanguage.current
    val isMuted = audio.volumePercent == 0 || audio.ringerMode == RingerState.SILENT
    val accent = resolveActivityAccent(audio)
    val controlBg = if (glassMode) IslandDesignTokens.GlassControlFill else IslandDesignTokens.MatteControlFill

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Leading: Circular speaker / ringer icon (tap to toggle mute)
        CircularActionButton(
            icon = volumeIconForAudio(audio),
            contentDescription = stringResource(R.string.island_cd_mute),
            backgroundColor = if (isMuted) IslandDesignTokens.CallDeclineRed.copy(alpha = 0.24f) else controlBg,
            iconTint = if (isMuted) IslandDesignTokens.CallDeclineRed else IslandDesignTokens.TextPrimary,
            size = 46.dp,
            onClick = { onToggleMute?.invoke() },
        )

        Spacer(modifier = Modifier.width(14.dp))

        // Center + Bottom: Title + live % + smooth slim volume bar
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = localizedCompactTitle(audio, language),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = PersianFormatters.formatPercent(audio.volumePercent, language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isMuted) IslandDesignTokens.CallDeclineRed else accent,
                    maxLines = 1,
                )
            }

            SlimProgressBar(
                progress = audio.volumePercent / 100f,
                fillColor = if (isMuted) IslandDesignTokens.CallDeclineRed else IslandDesignTokens.TextPrimary,
                trackColor = IslandDesignTokens.TrackBackground,
                height = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Apple Expanded Timer:
 * Leading: 2 circular controls (Pause/Resume & Cancel).
 * Trailing: Label + bold tabular countdown (e.g. 01:29) + slim progress bar.
 */
@Composable
private fun ExpandedTimerContent(
    timer: IslandActivity.Timer,
    glassMode: Boolean,
    onTogglePause: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val accent = IslandDesignTokens.TimerAmber
    val progress = if (timer.totalSeconds > 0L) {
        (timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val cancelBg = if (glassMode) IslandDesignTokens.GlassControlFill else IslandDesignTokens.MatteControlFill

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Leading: 2 essential circular controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularActionButton(
                    icon = if (timer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = stringResource(
                        if (timer.isPaused) R.string.island_cd_resume_timer
                        else R.string.island_cd_pause_timer
                    ),
                    backgroundColor = accent.copy(alpha = 0.24f),
                    iconTint = accent,
                    size = 48.dp,
                    onClick = { onTogglePause?.invoke(timer.id) },
                )
                CircularActionButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.island_btn_dismiss),
                    backgroundColor = cancelBg,
                    iconTint = IslandDesignTokens.TextPrimary,
                    size = 48.dp,
                    onClick = onDismiss,
                )
            }

            // Trailing: Timer label + large bold tabular countdown
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (timer.isPaused) {
                        stringResource(R.string.act_timer_paused)
                    } else {
                        timer.label
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = IslandDesignTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = PersianFormatters.formatDurationSeconds(timer.remainingSeconds, language),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = accent,
                    maxLines = 1,
                )
            }
        }

        SlimProgressBar(
            progress = progress,
            fillColor = accent,
            trackColor = IslandDesignTokens.TrackBackground,
            height = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ExpandedBatteryContent(
    battery: IslandActivity.Battery,
    concentricRadius: Dp,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(battery)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(concentricRadius.coerceAtMost(22.dp)))
                        .background(accent.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (battery.isCharging) {
                            Icons.Outlined.BatteryChargingFull
                        } else {
                            Icons.Outlined.BatteryStd
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = localizedCompactTitle(battery, language),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = IslandDesignTokens.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = localizedDetailSubtitle(battery, language),
                        style = MaterialTheme.typography.bodySmall,
                        color = IslandDesignTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = PersianFormatters.formatPercent(battery.levelPercent, language),
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = accent,
                maxLines = 1,
            )
        }

        SlimProgressBar(
            progress = battery.levelPercent / 100f,
            fillColor = accent,
            trackColor = IslandDesignTokens.TrackBackground,
            height = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ExpandedBluetoothContent(
    bluetooth: IslandActivity.Bluetooth,
    concentricRadius: Dp,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(bluetooth)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(concentricRadius.coerceAtMost(24.dp)))
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = activityLinearIcon(bluetooth),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = bluetooth.deviceName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = localizedDetailSubtitle(bluetooth, language),
                    style = MaterialTheme.typography.bodySmall,
                    color = IslandDesignTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text = localizedCompactBadge(bluetooth, language),
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExpandedFaceIdContent(faceId: IslandActivity.FaceId) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(faceId)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FaceIdPulseIndicator(
                color = accent,
                unlocked = faceId.state == FaceIdState.UNLOCKED,
                size = 36.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = localizedCompactTitle(faceId, language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                )
                Text(
                    text = localizedDetailSubtitle(faceId, language),
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun ExpandedNavigationContent(
    navigation: IslandActivity.Navigation,
    concentricRadius: Dp,
    glassMode: Boolean,
    onOpen: ((IslandActivity) -> Unit)?,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(navigation)
    val openBg = if (glassMode) IslandDesignTokens.GlassControlFill else IslandDesignTokens.MatteControlFill

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(concentricRadius.coerceAtMost(26.dp)))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = activityLinearIcon(navigation),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = PersianFormatters.formatDigits(navigation.distanceText, language),
                    style = MaterialTheme.typography.titleLarge,
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = navigation.maneuver,
                    style = MaterialTheme.typography.titleSmall,
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (navigation.etaText.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.act_nav_eta,
                            PersianFormatters.formatDigits(navigation.etaText, language),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = IslandDesignTokens.TextSecondary,
                        maxLines = 1,
                    )
                }
            }
        }

        if (onOpen != null && (navigation.contentIntentKey != null || navigation.packageName != null)) {
            CircularActionButton(
                icon = Icons.Outlined.OpenInNew,
                contentDescription = stringResource(R.string.island_btn_open),
                backgroundColor = openBg,
                iconTint = IslandDesignTokens.TextPrimary,
                size = 44.dp,
                onClick = { onOpen(navigation) },
            )
        }
    }
}

@Composable
private fun ExpandedLiveScoreContent(
    score: IslandActivity.LiveScore,
    concentricRadius: Dp,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(score)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = localizedDetailSubtitle(score, language),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(concentricRadius.coerceAtMost(18.dp)))
                    .background(IslandDesignTokens.MatteControlFill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = score.homeTeam,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                )
            }

            Text(
                text = PersianFormatters.formatDigits("${score.homeScore}  –  ${score.awayScore}", language),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 26.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = IslandDesignTokens.TextPrimary,
                maxLines = 1,
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(concentricRadius.coerceAtMost(18.dp)))
                    .background(IslandDesignTokens.MatteControlFill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = score.awayTeam,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExpandedPaymentContent(
    payment: IslandActivity.Payment,
    concentricRadius: Dp,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(payment)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(concentricRadius.coerceAtMost(24.dp)))
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreditCard,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = payment.merchant,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = localizedDetailSubtitle(payment, language),
                    style = MaterialTheme.typography.bodySmall,
                    color = IslandDesignTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text = PersianFormatters.formatDigits(payment.amountText, language),
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExpandedNotificationContent(
    notification: IslandActivity.Notification,
    concentricRadius: Dp,
    glassMode: Boolean,
    onOpen: ((IslandActivity) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val accent = resolveActivityAccent(notification)
    val iconCorner = (concentricRadius * 0.55f).coerceIn(12.dp, 18.dp)
    val actionBg = if (glassMode) IslandDesignTokens.GlassControlFill else IslandDesignTokens.MatteControlFill

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = onOpen != null) { onOpen?.invoke(notification) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(iconCorner))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                ActivityVisualGlyph(
                    activity = notification,
                    accentColor = accent,
                    size = 38.dp,
                    preferAlbumArt = false,
                    fallbackIconSize = 22.dp,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = localizedCompactTitle(notification, language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = IslandDesignTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.body.ifBlank { notification.appName },
                    style = MaterialTheme.typography.bodySmall,
                    color = IslandDesignTokens.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Max 1-2 essential controls: Open + Dismiss (or Dismiss only if no launch intent)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onOpen != null && (notification.contentIntentKey != null || notification.packageName != null)) {
                CircularActionButton(
                    icon = Icons.Outlined.OpenInNew,
                    contentDescription = stringResource(R.string.island_btn_open),
                    backgroundColor = accent.copy(alpha = 0.24f),
                    iconTint = accent,
                    size = 40.dp,
                    onClick = { onOpen(notification) },
                )
            }
            CircularActionButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.island_btn_dismiss),
                backgroundColor = actionBg,
                iconTint = IslandDesignTokens.TextPrimary,
                size = 40.dp,
                onClick = onDismiss,
            )
        }
    }
}

@Composable
private fun CircularActionButton(
    icon: ImageVector,
    contentDescription: String,
    backgroundColor: Color,
    iconTint: Color,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size((size.value * 0.48f).dp),
        )
    }
}

@Composable
private fun SlimProgressBar(
    progress: Float,
    fillColor: Color,
    trackColor: Color,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "slimProgressFill",
    )

    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (animatedProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillColor),
            )
        }
    }
}

@Composable
private fun AudioWaveformBars(
    color: Color,
    barCount: Int,
    maxBarHeight: Dp,
    active: Boolean,
) {
    val phase = if (active) {
        val transition = rememberInfiniteTransition(label = "appleWaveform")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 780, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "appleWavePhase",
        ).value
    } else {
        0f
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(maxBarHeight),
    ) {
        for (i in 0 until barCount) {
            val fraction = if (active) {
                val raw = 0.5f + 0.5f * sin(phase + i * 1.4f)
                (0.26f + 0.74f * raw).coerceIn(0.24f, 1f)
            } else {
                0.28f
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(maxBarHeight * fraction)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun FaceIdPulseIndicator(
    color: Color,
    unlocked: Boolean,
    size: Dp = 20.dp,
) {
    if (unlocked) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = stringResource(R.string.act_faceid_unlocked),
            tint = color,
            modifier = Modifier.size(size),
        )
    } else {
        val transition = rememberInfiniteTransition(label = "faceIdPulse")
        val pulse by transition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 560, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "faceIdScale",
        )
        Icon(
            imageVector = Icons.Outlined.Face,
            contentDescription = stringResource(R.string.act_faceid_scanning),
            tint = color,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                },
        )
    }
}

@Composable
private fun ActivityVisualGlyph(
    activity: IslandActivity,
    accentColor: Color,
    size: Dp,
    preferAlbumArt: Boolean,
    fallbackIconSize: Dp = size,
) {
    val hostContext = LocalHostContext.current ?: LocalContext.current
    val albumArtKey = (activity as? IslandActivity.Audio)?.albumArtKey
    val useAlbumArt = preferAlbumArt && !albumArtKey.isNullOrBlank()
    val useAppLogo = activity is IslandActivity.Notification ||
        (activity is IslandActivity.Audio && activity.isPlaying)

    val resolvedBitmap = remember(activity.iconKey, activity.packageName, albumArtKey, useAlbumArt, useAppLogo) {
        when {
            useAlbumArt -> AppIconCache.resolveIcon(hostContext, albumArtKey, activity.packageName)
            useAppLogo -> AppIconCache.resolveIcon(hostContext, activity.iconKey, activity.packageName)
            else -> null
        }
    }

    if (resolvedBitmap != null) {
        Image(
            bitmap = resolvedBitmap,
            contentDescription = activity.compactTitle,
            contentScale = if (useAlbumArt) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(if (useAlbumArt) (size * 0.24f) else 6.dp)),
        )
    } else {
        Icon(
            imageVector = activityLinearIcon(activity),
            contentDescription = activity.compactTitle,
            tint = accentColor,
            modifier = Modifier.size(fallbackIconSize),
        )
    }
}

private fun expandedHeightForActivity(
    activity: IslandActivity?,
    hasMultiple: Boolean,
): Dp {
    val base = when (activity) {
        is IslandActivity.Call -> 88.dp
        is IslandActivity.Audio -> if (isVolumeOnlyAudio(activity)) 88.dp else 154.dp
        is IslandActivity.Timer -> 120.dp
        is IslandActivity.Battery -> 104.dp
        is IslandActivity.Bluetooth -> 88.dp
        is IslandActivity.FaceId -> 88.dp
        is IslandActivity.Navigation -> 112.dp
        is IslandActivity.LiveScore -> 118.dp
        is IslandActivity.Payment -> 88.dp
        is IslandActivity.Notification -> 102.dp
        is IslandActivity.Volume -> 88.dp
        null -> 88.dp
    }
    val withDots = if (hasMultiple) base + 14.dp else base
    return withDots.coerceIn(IslandDesignTokens.ExpandedMinHeight, IslandDesignTokens.ExpandedMaxHeight)
}

private fun isVolumeOnlyAudio(audio: IslandActivity.Audio): Boolean {
    if (audio.isPlaying) return false
    if (audio.artist.isNotBlank()) return false
    return !audio.hasMediaControls ||
        audio.trackTitle.equals("Volume", ignoreCase = true) ||
        audio.trackTitle.equals("Call Volume", ignoreCase = true) ||
        audio.ringerMode != RingerState.NORMAL
}

private fun shouldShowCompactLeadingLabel(activity: IslandActivity): Boolean {
    return when (activity) {
        is IslandActivity.Call -> true
        is IslandActivity.Notification -> true
        is IslandActivity.LiveScore -> true
        else -> false
    }
}

@Composable
private fun compactLeadingLabel(activity: IslandActivity, language: AppLanguage): String {
    return when (activity) {
        is IslandActivity.Call -> activity.callerName.ifBlank { stringResource(R.string.act_call_incoming) }
        is IslandActivity.LiveScore -> activity.homeTeam
        is IslandActivity.Notification -> activity.title.ifBlank { activity.appName }
        is IslandActivity.Volume -> activity.compactTitle
        else -> localizedCompactTitle(activity, language)
    }
}

private fun resolveActivityAccent(activity: IslandActivity?): Color {
    return when (activity) {
        is IslandActivity.Call -> IslandDesignTokens.CallAcceptGreen
        is IslandActivity.Timer -> IslandDesignTokens.TimerAmber
        is IslandActivity.Audio -> if (isVolumeOnlyAudio(activity)) {
            IslandDesignTokens.VolumeBlue
        } else {
            IslandDesignTokens.MusicPink
        }
        is IslandActivity.Battery -> when {
            activity.isCharging -> IslandDesignTokens.BatteryGreen
            activity.levelPercent <= 20 -> IslandDesignTokens.BatteryRed
            else -> IslandDesignTokens.VolumeBlue
        }
        is IslandActivity.FaceId -> if (activity.state == FaceIdState.UNLOCKED) {
            IslandDesignTokens.BatteryGreen
        } else {
            IslandDesignTokens.VolumeBlue
        }
        null -> IslandDesignTokens.VolumeBlue
        else -> Color(activity.accentHex)
    }
}

private fun volumeIconForAudio(audio: IslandActivity.Audio): ImageVector {
    return when {
        audio.ringerMode == RingerState.SILENT || audio.volumePercent == 0 -> Icons.Outlined.VolumeOff
        audio.ringerMode == RingerState.VIBRATE -> Icons.Outlined.Vibration
        audio.volumePercent < 45 -> Icons.Outlined.VolumeDown
        else -> Icons.Outlined.VolumeUp
    }
}

private fun activityLinearIcon(activity: IslandActivity): ImageVector {
    return when (activity) {
        is IslandActivity.Battery -> if (activity.isCharging) {
            Icons.Outlined.BatteryChargingFull
        } else {
            Icons.Outlined.BatteryStd
        }

        is IslandActivity.Audio -> if (isVolumeOnlyAudio(activity)) {
            volumeIconForAudio(activity)
        } else {
            Icons.Outlined.MusicNote
        }

        is IslandActivity.Call -> Icons.Rounded.Call
        is IslandActivity.Timer -> Icons.Outlined.Timer
        is IslandActivity.Bluetooth -> if (!activity.isConnected) {
            Icons.Outlined.BluetoothDisabled
        } else {
            when (activity.deviceKind) {
                BluetoothDeviceKind.HEADPHONES -> Icons.Outlined.Headphones
                BluetoothDeviceKind.SPEAKER -> Icons.Outlined.Speaker
                BluetoothDeviceKind.WATCH -> Icons.Outlined.Watch
                BluetoothDeviceKind.GENERIC -> Icons.Outlined.Bluetooth
            }
        }

        is IslandActivity.FaceId -> if (activity.state == FaceIdState.UNLOCKED) {
            Icons.Outlined.LockOpen
        } else {
            Icons.Outlined.Face
        }

        is IslandActivity.Navigation -> when (activity.direction) {
            NavDirection.LEFT -> Icons.Outlined.ArrowBack
            NavDirection.RIGHT -> Icons.Outlined.ArrowForward
            NavDirection.UTURN -> Icons.Outlined.Undo
            NavDirection.ARRIVE -> Icons.Outlined.Flag
            NavDirection.STRAIGHT -> Icons.Outlined.ArrowUpward
        }

        is IslandActivity.LiveScore -> Icons.Outlined.SportsSoccer
        is IslandActivity.Payment -> Icons.Outlined.CreditCard
        is IslandActivity.Notification -> Icons.Outlined.Notifications
        is IslandActivity.Volume -> Icons.Outlined.VolumeUp
    }
}

@Composable
private fun localizedCompactTitle(activity: IslandActivity, language: AppLanguage): String {
    return when (activity) {
        is IslandActivity.Battery -> when {
            activity.isCharging -> stringResource(R.string.act_charging)
            activity.levelPercent <= 20 -> stringResource(R.string.act_low_battery)
            else -> stringResource(R.string.act_battery)
        }

        is IslandActivity.Audio -> when {
            activity.isPlaying -> activity.trackTitle.ifBlank { stringResource(R.string.act_media_playing) }
            activity.ringerMode == RingerState.SILENT -> stringResource(R.string.act_silent_mode)
            activity.ringerMode == RingerState.VIBRATE -> stringResource(R.string.act_vibrate_mode)
            else -> activity.trackTitle.ifBlank { stringResource(R.string.act_sound) }
        }

        is IslandActivity.Call -> activity.callerName.ifBlank { stringResource(R.string.act_call_incoming) }
        is IslandActivity.Timer -> activity.label
        is IslandActivity.Bluetooth -> activity.deviceName
        is IslandActivity.FaceId -> activity.label.ifBlank { stringResource(R.string.act_faceid_title) }
        is IslandActivity.Navigation -> activity.maneuver
        is IslandActivity.LiveScore -> "${activity.homeTeam} vs ${activity.awayTeam}"
        is IslandActivity.Payment -> activity.merchant
        is IslandActivity.Notification -> activity.title.ifBlank { activity.appName }
        is IslandActivity.Volume -> activity.compactTitle
    }
}

@Composable
private fun localizedCompactBadge(activity: IslandActivity, language: AppLanguage): String {
    return when (activity) {
        is IslandActivity.Battery -> PersianFormatters.formatPercent(activity.levelPercent, language)
        is IslandActivity.Audio -> PersianFormatters.formatPercent(activity.volumePercent, language)
        is IslandActivity.Call -> if (activity.state == CallState.ONGOING) {
            PersianFormatters.formatDurationSeconds(activity.elapsedSeconds, language)
        } else {
            stringResource(R.string.act_call_incoming)
        }

        is IslandActivity.Timer -> PersianFormatters.formatDurationSeconds(activity.remainingSeconds, language)
        is IslandActivity.Bluetooth -> when {
            !activity.isConnected -> stringResource(R.string.act_bt_disconnected)
            activity.batteryPercent != null -> PersianFormatters.formatPercent(activity.batteryPercent, language)
            else -> stringResource(R.string.act_bt_connected)
        }

        is IslandActivity.FaceId -> stringResource(
            if (activity.state == FaceIdState.UNLOCKED) R.string.act_faceid_unlocked
            else R.string.act_faceid_scanning
        )

        is IslandActivity.Navigation -> PersianFormatters.formatDigits(activity.distanceText, language)
        is IslandActivity.LiveScore -> PersianFormatters.formatDigits("${activity.homeScore}-${activity.awayScore}", language)
        is IslandActivity.Payment -> PersianFormatters.formatDigits(activity.amountText, language)
        is IslandActivity.Notification -> activity.appName.ifBlank { stringResource(R.string.act_notification_badge) }
        is IslandActivity.Volume -> PersianFormatters.formatPercent(activity.volumePercent, language)
    }
}

@Composable
private fun localizedDetailSubtitle(activity: IslandActivity, language: AppLanguage): String {
    return when (activity) {
        is IslandActivity.Battery -> {
            val source = when (activity.chargeSource) {
                ChargeSource.AC -> stringResource(R.string.act_charge_ac)
                ChargeSource.USB -> stringResource(R.string.act_charge_usb)
                ChargeSource.WIRELESS -> stringResource(R.string.act_charge_wireless)
                ChargeSource.NONE -> stringResource(R.string.act_charge_none)
            }
            val temp = PersianFormatters.formatTemperatureCelsius(activity.temperatureTenthsC, language)
            stringResource(R.string.act_temp_format, source, temp)
        }

        is IslandActivity.Audio -> {
            if (activity.artist.isNotBlank()) return activity.artist
            val playback = stringResource(if (activity.isPlaying) R.string.act_media_playing else R.string.act_media_paused)
            val ringer = when (activity.ringerMode) {
                RingerState.NORMAL -> stringResource(R.string.act_ringer_normal)
                RingerState.VIBRATE -> stringResource(R.string.act_ringer_vibrate)
                RingerState.SILENT -> stringResource(R.string.act_ringer_silent)
            }
            "$playback • $ringer"
        }

        is IslandActivity.Call -> activity.subtitle.ifBlank {
            stringResource(
                if (activity.state == CallState.INCOMING) R.string.act_call_incoming
                else R.string.act_call_ongoing
            )
        }

        is IslandActivity.Timer -> {
            val rem = PersianFormatters.formatDurationSeconds(activity.remainingSeconds, language)
            val tot = PersianFormatters.formatDurationSeconds(activity.totalSeconds, language)
            if (activity.isPaused) {
                "${stringResource(R.string.act_timer_paused)} • $rem"
            } else {
                stringResource(R.string.act_timer_remaining, rem, tot)
            }
        }

        is IslandActivity.Bluetooth -> {
            if (!activity.isConnected) {
                stringResource(R.string.act_bt_disconnected)
            } else if (activity.batteryPercent != null) {
                val pct = PersianFormatters.formatPercent(activity.batteryPercent, language)
                "${stringResource(R.string.act_bt_connected)} • ${stringResource(R.string.act_bt_battery, pct)}"
            } else {
                stringResource(R.string.act_bt_connected)
            }
        }

        is IslandActivity.FaceId -> stringResource(
            if (activity.state == FaceIdState.UNLOCKED) R.string.act_faceid_unlocked
            else R.string.act_faceid_scanning
        )

        is IslandActivity.Navigation -> {
            val dist = PersianFormatters.formatDigits(activity.distanceText, language)
            if (activity.etaText.isNotBlank()) {
                "$dist • ${stringResource(R.string.act_nav_eta, PersianFormatters.formatDigits(activity.etaText, language))}"
            } else {
                dist
            }
        }

        is IslandActivity.LiveScore -> {
            listOf(activity.league, activity.statusText)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { stringResource(R.string.act_score_live) }
        }

        is IslandActivity.Payment -> {
            val status = stringResource(
                if (activity.approved) R.string.act_payment_paid else R.string.act_payment_failed
            )
            if (activity.cardLabel.isNotBlank()) "$status • ${activity.cardLabel}" else status
        }

        is IslandActivity.Notification -> {
            if (activity.body.isNotBlank()) "${activity.appName} • ${activity.body}" else activity.appName
        }

        is IslandActivity.Volume -> activity.detailSubtitle
    }
}