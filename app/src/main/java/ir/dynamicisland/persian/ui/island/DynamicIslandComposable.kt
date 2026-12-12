package ir.dynamicisland.persian.ui.island

/*
 * Dynamic Island interactive UI combining:
 * - Minimal / Compact / Expanded states with pixel-precise dimensions and idle auto-hide
 * - Source app icon rendering via AppIconCache (PackageManager + notification icon fallback)
 * - Rich Apple Dynamic Island activities: Music (controls + live waveform), Calls, Timer,
 *   Charging, Bluetooth, Face ID, Navigation, Live Score, Payment Alerts, and Notifications
 * - Selectable Glassmorphic surface mode across all three Gooey tiers
 * - Stack & Carousel card decks, swipe-to-cycle, pull-down spring expand, swipe-up genie funnel
 *   gulp collapse/dismiss, velocity-stretched satellite merge, and liquify bottom-edge drips
 *   (adapted from MIT-licensed rit3zh/genie-island and rit3zh/expo-scroll-metaball).
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import ir.dynamicisland.persian.R
import ir.dynamicisland.persian.model.BluetoothDeviceKind
import ir.dynamicisland.persian.model.CallState
import ir.dynamicisland.persian.model.ChargeSource
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.FaceIdState
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandDisplayMode
import ir.dynamicisland.persian.model.IslandUiState
import ir.dynamicisland.persian.model.NavDirection
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.rendering.GenieRippleOverlay
import ir.dynamicisland.persian.rendering.GooeyIslandSurface
import ir.dynamicisland.persian.rendering.GooeyRenderTier
import ir.dynamicisland.persian.rendering.computePullDownTension
import ir.dynamicisland.persian.rendering.computeStretchDropParams
import ir.dynamicisland.persian.rendering.genieFunnelEffect
import ir.dynamicisland.persian.rendering.resolveGooeyRenderTier
import ir.dynamicisland.persian.ui.theme.LocalAppLanguage
import ir.dynamicisland.persian.ui.theme.LocalHostContext
import ir.dynamicisland.persian.util.AppIconCache
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.PersianFormatters
import kotlinx.coroutines.delay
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

private enum class DragAxis {
    NONE,
    HORIZONTAL,
    VERTICAL,
}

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

    val pullDownDragY = remember { Animatable(0f) }
    val pullExpandThresholdPx = with(density) { 26.dp.toPx() }
    val pullTension = remember(pullDownDragY.value, pullExpandThresholdPx) {
        computePullDownTension(pullDownDragY.value, pullExpandThresholdPx)
    }

    val rippleProgress = remember { Animatable(1f) }
    var rippleActive by remember { mutableStateOf(false) }
    var prevExpanded by remember { mutableStateOf(isExpanded) }
    var lastArrivalId by remember { mutableLongStateOf(state.arrivalEventId) }

    val expandDrip = remember { Animatable(0f) }
    val dripPhase = remember { Animatable(0f) }

    LaunchedEffect(isExpanded, state.arrivalEventId, state.settings.liquifyDripsEnabled) {
        val justExpanded = isExpanded && !prevExpanded
        val newArrival = state.arrivalEventId > lastArrivalId
        prevExpanded = isExpanded
        lastArrivalId = state.arrivalEventId

        if (justExpanded) {
            if (state.settings.liquifyDripsEnabled) {
                launch {
                    expandDrip.snapTo(maxOf(expandDrip.value, 0.65f))
                    expandDrip.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 360,
                            easing = LinearOutSlowInEasing,
                        ),
                    )
                }
                launch {
                    dripPhase.animateTo(
                        targetValue = dripPhase.value + (PI * 1.2f).toFloat(),
                        animationSpec = tween(durationMillis = 420, easing = LinearOutSlowInEasing),
                    )
                }
            }
        } else if (!isExpanded || !state.settings.liquifyDripsEnabled) {
            launch {
                expandDrip.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 160),
                )
            }
        }

        if (justExpanded || newArrival) {
            rippleActive = true
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = LinearOutSlowInEasing),
            )
            rippleActive = false
        }
    }

    val collapseGenie = remember { Animatable(0f) }
    var isCollapsing by remember { mutableStateOf(false) }

    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            isCollapsing = false
            collapseGenie.snapTo(0f)
            pullDownDragY.snapTo(0f)
        }
    }

    fun triggerGenieCollapse() {
        if (isCollapsing) return
        if (state.settings.hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        isCollapsing = true
        scope.launch {
            val remainingFraction = (1f - collapseGenie.value).coerceIn(0.15f, 1f)
            collapseGenie.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (220f * remainingFraction).toInt().coerceAtLeast(60),
                    easing = FastOutLinearInEasing,
                ),
            )
            onCollapse()
            collapseGenie.snapTo(0f)
            isCollapsing = false
        }
    }

    // Pixel-precise compact pill dimensions persisted in settings
    val maxAllowedWidth = (screenWidthDp - 28).dp.coerceAtLeast(200.dp)
    val configuredCompactW = with(density) { state.settings.compactWidthPx.toDp() }
        .coerceIn(120.dp, maxAllowedWidth)
    val configuredCompactH = with(density) { state.settings.compactHeightPx.toDp() }
        .coerceIn(28.dp, 96.dp)

    val pullStretchDp = if (!isExpanded) pullTension.stretchYDp.dp else 0.dp
    val pillWidth by animateDpAsState(
        targetValue = when {
            isExpanded -> minOf(348.dp, maxAllowedWidth)
            isMinimal -> maxOf(configuredCompactH + 14.dp, 54.dp)
            primary != null -> (configuredCompactW + (pullTension.progress * 22f).dp).coerceAtMost(maxAllowedWidth)
            else -> minOf(140.dp, configuredCompactW)
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandPillWidth",
    )

    val pillHeight by animateDpAsState(
        targetValue = when {
            isExpanded -> if (state.activities.size > 1) 244.dp else 198.dp
            isMinimal -> configuredCompactH.coerceIn(32.dp, 48.dp)
            else -> configuredCompactH + pullStretchDp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandPillHeight",
    )

    val cornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 32.dp else (pillHeight / 2f).coerceAtMost(28.dp),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "islandCornerRadius",
    )

    val satellitePresence by animateFloatAsState(
        targetValue = if (hasSatellite) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandSatellitePresence",
    )

    var lastSatPresence by remember { mutableFloatStateOf(satellitePresence) }
    var lastSatTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    var satVelocity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(satellitePresence) {
        val now = System.nanoTime()
        val dtSec = ((now - lastSatTimeNanos) / 1_000_000_000f).coerceIn(0.004f, 0.2f)
        val instVel = abs(satellitePresence - lastSatPresence) / dtSec
        satVelocity = (satVelocity * 0.45f + instVel * 0.55f).coerceIn(0f, 12f)
        lastSatPresence = satellitePresence
        lastSatTimeNanos = now
        delay(48L)
        satVelocity = 0f
    }

    val clampedPresence = satellitePresence.coerceIn(0f, 1f)
    val satelliteDiameter = (configuredCompactH - 2.dp).coerceIn(32.dp, 46.dp)
    val satelliteGap = 12.dp
    val satBaseRadiusPx = with(density) { (satelliteDiameter / 2f).toPx() }
    val stretchDrop = remember(clampedPresence, satVelocity, satBaseRadiusPx) {
        computeStretchDropParams(
            presence = clampedPresence,
            transitionSpeed = satVelocity,
            baseRadiusPx = satBaseRadiusPx,
        )
    }

    val activeDripAmount = if (state.settings.liquifyDripsEnabled) {
        when {
            isExpanded -> (expandDrip.value * (1f - collapseGenie.value)).coerceIn(0f, 1f)
            else -> pullTension.dripAmount
        }
    } else {
        0f
    }
    val activeDripPhase = dripPhase.value + pullTension.progress * 2.2f

    val extraSatWidth = (satelliteDiameter + satelliteGap) * clampedPresence
    val accentColor = Color(primary?.accentHex ?: 0xFF38BDF8L)
    val surfaceWidth = pillWidth + extraSatWidth + 48.dp
    val surfaceHeight = pillHeight + 56.dp

    val pullAndSwipeCompactModifier = Modifier.pointerInput(primary?.id, isMinimal, state.settings.hapticEnabled) {
        if (primary == null) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalY = 0f
            var crossedThreshold = false
            val slopChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                totalY = over + if (over >= 0f) viewConfiguration.touchSlop else -viewConfiguration.touchSlop
            }
            if (slopChange != null) {
                if (totalY > 0f) {
                    scope.launch { pullDownDragY.snapTo(totalY) }
                }
                val completed = verticalDrag(slopChange.id) { change ->
                    val dy = change.positionChange().y
                    totalY += dy
                    change.consume()
                    if (totalY > 0f) {
                        scope.launch { pullDownDragY.snapTo(totalY) }
                        if (!crossedThreshold && totalY >= pullExpandThresholdPx) {
                            crossedThreshold = true
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    } else {
                        scope.launch { pullDownDragY.snapTo(0f) }
                    }
                }
                if (completed && totalY >= pullExpandThresholdPx) {
                    if (!crossedThreshold && state.settings.hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    scope.launch { pullDownDragY.snapTo(0f) }
                    onToggleExpand()
                } else if (completed && totalY <= -pullExpandThresholdPx) {
                    if (state.settings.hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scope.launch { pullDownDragY.snapTo(0f) }
                    if (isMinimal) {
                        onDismissActivity(primary.id)
                    } else {
                        onToggleMinimal()
                    }
                } else {
                    scope.launch {
                        pullDownDragY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                }
            }
        }
    }

    val expandLabel = stringResource(R.string.island_cd_expand_label)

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
            satelliteStretchPx = stretchDrop.stretchPx,
            neckHandleBoost = stretchDrop.neckHandleBoost,
            dripAmount = activeDripAmount,
            dripPhase = activeDripPhase,
            maxDripDrop = 10.dp,
            glassMode = state.settings.glassMode,
            renderTier = renderTier,
            modifier = Modifier
                .width(surfaceWidth)
                .height(surfaceHeight),
        ) {
            if (rippleActive) {
                GenieRippleOverlay(
                    progress = rippleProgress.value,
                    color = accentColor,
                    modifier = Modifier
                        .testTag(IslandTestTags.RIPPLE_OVERLAY)
                        .matchParentSize(),
                )
            }

            AnimatedContent(
                targetState = Triple(isExpanded, isMinimal, primary?.id),
                transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
                modifier = Modifier.align(Alignment.Center),
                label = "islandModeContent",
            ) { (expanded, minimal, _) ->
                if (expanded && primary != null) {
                    ExpandedIslandContainer(
                        primary = primary,
                        allActivities = state.activities,
                        cardMode = state.settings.expandedCardMode,
                        glassMode = state.settings.glassMode,
                        hapticEnabled = state.settings.hapticEnabled,
                        isCollapsing = isCollapsing,
                        onCollapse = ::triggerGenieCollapse,
                        onCollapseDragProgress = { p ->
                            scope.launch { collapseGenie.snapTo(p) }
                        },
                        onCollapseDragCancel = {
                            scope.launch {
                                collapseGenie.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        },
                        onCycleStack = { step ->
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onCycleStack(step)
                        },
                        onToggleCardMode = {
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onToggleCardMode()
                        },
                        onFocusActivity = { id ->
                            if (state.settings.hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onFocusActivity(id)
                        },
                        onDismissActivity = onDismissActivity,
                        onToggleMute = onToggleMute,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaNext = onMediaNext,
                        onMediaPrevious = onMediaPrevious,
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
                            .clip(RoundedCornerShape(cornerRadius))
                            .genieFunnelEffect(
                                progress = collapseGenie.value,
                                apertureX = 0.5f,
                                apertureHalfWidth = 0.28f,
                            ),
                    )
                } else if (minimal && primary != null) {
                    MinimalPillContent(
                        activity = primary,
                        accentColor = accentColor,
                        modifier = Modifier
                            .testTag(IslandTestTags.MINIMAL_PILL)
                            .width(pillWidth)
                            .height(pillHeight)
                            .clip(RoundedCornerShape(cornerRadius))
                            .then(pullAndSwipeCompactModifier)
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
                        CompactPillContent(
                            activity = primary,
                            accentColor = accentColor,
                            pullProgress = pullTension.progress,
                            modifier = Modifier
                                .testTag(IslandTestTags.COMPACT_PILL)
                                .width(pillWidth)
                                .height(pillHeight)
                                .clip(RoundedCornerShape(cornerRadius))
                                .then(pullAndSwipeCompactModifier)
                                .combinedClickable(
                                    onClick = {
                                        if (state.hasMultipleActivities) {
                                            if (state.settings.hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onCycleStack(1)
                                        } else if (primary != null) {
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
                                    val mergeBlurModifier = if (stretchDrop.mergeBlurDp > 0.25f) {
                                        Modifier.blur(stretchDrop.mergeBlurDp.dp)
                                    } else {
                                        Modifier
                                    }
                                    Box(
                                        modifier = Modifier
                                            .testTag(IslandTestTags.SATELLITE)
                                            .size(satelliteDiameter)
                                            .graphicsLayer {
                                                alpha = clampedPresence
                                                scaleX = clampedPresence * (1f + stretchDrop.stretchRatio * 0.24f)
                                                scaleY = clampedPresence * (1f - stretchDrop.stretchRatio * 0.12f)
                                            }
                                            .clip(CircleShape)
                                            .then(mergeBlurModifier)
                                            .clickable(enabled = hasSatellite) {
                                                if (state.settings.hapticEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                onFocusActivity(secondary.id)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ActivityVisualIcon(
                                            activity = secondary,
                                            accentColor = Color(secondary.accentHex),
                                            size = 20.dp,
                                        )
                                        if (stretchDrop.mergeDarkenAlpha > 0.02f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = stretchDrop.mergeDarkenAlpha))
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
}

@Composable
private fun MinimalPillContent(
    activity: IslandActivity,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ActivityVisualIcon(
            activity = activity,
            accentColor = accentColor,
            size = 20.dp,
        )
        if (activity is IslandActivity.Audio && activity.isPlaying) {
            Spacer(modifier = Modifier.width(5.dp))
            AudioWaveformBars(
                color = accentColor,
                barCount = 3,
                maxBarHeight = 14.dp,
                active = true,
            )
        }
    }
}

@Composable
private fun CompactPillContent(
    activity: IslandActivity?,
    accentColor: Color,
    pullProgress: Float,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    Column(
        modifier = modifier.padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (activity == null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8))
                )
                Text(
                    text = stringResource(R.string.island_idle_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFE2E8F0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    ActivityVisualIcon(
                        activity = activity,
                        accentColor = accentColor,
                        size = 20.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = localizedCompactTitle(activity, language),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    activity is IslandActivity.Audio && activity.isPlaying -> {
                        AudioWaveformBars(
                            color = accentColor,
                            barCount = 4,
                            maxBarHeight = 16.dp,
                            active = true,
                        )
                    }
                    activity is IslandActivity.FaceId && activity.state == FaceIdState.SCANNING -> {
                        FaceIdPulseIndicator(color = accentColor, unlocked = false)
                    }
                    activity is IslandActivity.FaceId && activity.state == FaceIdState.UNLOCKED -> {
                        FaceIdPulseIndicator(color = accentColor, unlocked = true)
                    }
                    else -> {
                        Text(
                            text = localizedCompactBadge(activity, language),
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (pullProgress > 0.15f) {
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .width((26f + pullProgress * 22f).dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = (0.35f + pullProgress * 0.55f).coerceIn(0f, 0.9f)))
            )
        }
    }
}

@Composable
private fun ExpandedIslandContainer(
    primary: IslandActivity,
    allActivities: List&lt;IslandActivity&gt;,
    cardMode: ExpandedCardMode,
    glassMode: Boolean,
    hapticEnabled: Boolean,
    isCollapsing: Boolean,
    onCollapse: () -> Unit,
    onCollapseDragProgress: (Float) -> Unit,
    onCollapseDragCancel: () -> Unit,
    onCycleStack: (Int) -> Unit,
    onToggleCardMode: () -> Unit,
    onFocusActivity: (String) -> Unit,
    onDismissActivity: (String) -> Unit,
    onToggleMute: (() -> Unit)?,
    onMediaPlayPause: (() -> Unit)?,
    onMediaNext: (() -> Unit)?,
    onMediaPrevious: (() -> Unit)?,
    onAcceptCall: ((IslandActivity.Call) -> Unit)?,
    onDeclineCall: ((IslandActivity.Call) -> Unit)?,
    onToggleCallSpeaker: ((IslandActivity.Call) -> Unit)?,
    onToggleCallMute: ((IslandActivity.Call) -> Unit)?,
    onToggleTimerPause: ((String) -> Unit)?,
    onOpenActivity: ((IslandActivity) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val collapseSwipeThresholdPx = with(density) { 68.dp.toPx() }

    val collapseSwipeModifier = Modifier.pointerInput(isCollapsing, hapticEnabled) {
        if (isCollapsing) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var upwardPx = 0f
            val slopChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                if (over < 0f && !change.isConsumed) {
                    change.consume()
                    upwardPx = -over + viewConfiguration.touchSlop
                }
            }
            if (slopChange != null && upwardPx > 0f) {
                onCollapseDragProgress((upwardPx / collapseSwipeThresholdPx).coerceIn(0f, 0.85f))
                val completed = verticalDrag(slopChange.id) { change ->
                    if (!change.isConsumed) {
                        val dy = change.positionChange().y
                        upwardPx = (upwardPx - dy).coerceAtLeast(0f)
                        change.consume()
                        onCollapseDragProgress((upwardPx / collapseSwipeThresholdPx).coerceIn(0f, 0.85f))
                    }
                }
                if (completed && upwardPx >= collapseSwipeThresholdPx * 0.36f) {
                    onCollapse()
                } else {
                    onCollapseDragCancel()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .then(collapseSwipeModifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (allActivities.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (glassMode) Color(0x55FFFFFF) else Color(0xFF161E2E),
                        modifier = Modifier
                            .testTag(IslandTestTags.MODE_TOGGLE_BUTTON)
                            .clickable(onClick = onToggleCardMode),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (cardMode == ExpandedCardMode.STACK) {
                                    Icons.Rounded.Layers
                                } else {
                                    Icons.Rounded.ViewCarousel
                                },
                                contentDescription = stringResource(R.string.island_cd_toggle_mode),
                                tint = Color(primary.accentHex),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (cardMode == ExpandedCardMode.STACK) {
                                        R.string.card_mode_stack
                                    } else {
                                        R.string.card_mode_carousel
                                    }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.island_live_activity),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (allActivities.size > 1) {
                    IconButton(
                        onClick = { onCycleStack(1) },
                        modifier = Modifier
                            .testTag(IslandTestTags.CYCLE_BUTTON)
                            .size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(R.string.island_cd_cycle),
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .testTag(IslandTestTags.COLLAPSE_BUTTON)
                        .size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = stringResource(R.string.island_cd_collapse),
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        ExpandedActivityDeck(
            primary = primary,
            allActivities = allActivities,
            cardMode = cardMode,
            glassMode = glassMode,
            hapticEnabled = hapticEnabled,
            onCycleStack = onCycleStack,
            onFocusActivity = onFocusActivity,
            onDismissActivity = onDismissActivity,
            onToggleMute = onToggleMute,
            onMediaPlayPause = onMediaPlayPause,
            onMediaNext = onMediaNext,
            onMediaPrevious = onMediaPrevious,
            onAcceptCall = onAcceptCall,
            onDeclineCall = onDeclineCall,
            onToggleCallSpeaker = onToggleCallSpeaker,
            onToggleCallMute = onToggleCallMute,
            onToggleTimerPause = onToggleTimerPause,
            onOpenActivity = onOpenActivity,
            modifier = Modifier
                .testTag(IslandTestTags.CARD_DECK)
                .fillMaxWidth()
                .weight(1f),
        )

        Column(
            modifier = Modifier
                .testTag(IslandTestTags.EXPANDED_COLLAPSE_HANDLE)
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (allActivities.size > 1) {
                            R.string.island_hint_multi
                        } else {
                            R.string.island_hint_single
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (allActivities.size > 1) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        allActivities.forEach { item ->
                            val active = item.id == primary.id
                            Box(
                                modifier = Modifier
                                    .size(width = if (active) 12.dp else 5.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) Color(primary.accentHex) else Color(0xFF334155)
                                    )
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF64748B))
            )
        }
    }
}

@Composable
private fun ExpandedActivityDeck(
    primary: IslandActivity,
    allActivities: List&lt;IslandActivity&gt;,
    cardMode: ExpandedCardMode,
    glassMode: Boolean,
    hapticEnabled: Boolean,
    onCycleStack: (Int) -> Unit,
    onFocusActivity: (String) -> Unit,
    onDismissActivity: (String) -> Unit,
    onToggleMute: (() -> Unit)?,
    onMediaPlayPause: (() -> Unit)?,
    onMediaNext: (() -> Unit)?,
    onMediaPrevious: (() -> Unit)?,
    onAcceptCall: ((IslandActivity.Call) -> Unit)?,
    onDeclineCall: ((IslandActivity.Call) -> Unit)?,
    onToggleCallSpeaker: ((IslandActivity.Call) -> Unit)?,
    onToggleCallMute: ((IslandActivity.Call) -> Unit)?,
    onToggleTimerPause: ((String) -> Unit)?,
    onOpenActivity: ((IslandActivity) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val primaryIndex = remember(primary.id, allActivities) {
        allActivities.indexOfFirst { it.id == primary.id }.coerceAtLeast(0)
    }

    val dragX = remember(primary.id) { Animatable(0f) }
    val genieProgress = remember(primary.id) { Animatable(0f) }
    var isDismissing by remember(primary.id) { mutableStateOf(false) }

    val cycleThresholdPx = with(density) { 54.dp.toPx() }
    val dismissThresholdPx = with(density) { 84.dp.toPx() }
    val axisSlopPx = with(density) { 10.dp.toPx() }

    fun gulpAndDismissPrimary() {
        if (isDismissing) return
        isDismissing = true
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        scope.launch {
            genieProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutLinearInEasing),
            )
            onDismissActivity(primary.id)
        }
    }

    val orderedCards = remember(allActivities, primaryIndex) {
        if (allActivities.isEmpty()) {
            emptyList()
        } else {
            List(allActivities.size) { offset ->
                allActivities[(primaryIndex + offset) % allActivities.size]
            }
        }
    }

    val swipeModifier = Modifier.pointerInput(primary.id, allActivities.size, isDismissing) {
        if (isDismissing) return@pointerInput
        var axis = DragAxis.NONE
        var totalX = 0f
        var totalY = 0f
        detectDragGestures(
            onDragStart = {
                axis = DragAxis.NONE
                totalX = 0f
                totalY = 0f
            },
            onDrag = { change, dragAmount ->
                totalX += dragAmount.x
                totalY += dragAmount.y
                if (axis == DragAxis.NONE) {
                    if (abs(totalX) > axisSlopPx || abs(totalY) > axisSlopPx) {
                        axis = if (abs(totalY) >= abs(totalX) && totalY < 0f) {
                            DragAxis.VERTICAL
                        } else if (allActivities.size > 1 && abs(totalX) > abs(totalY)) {
                            DragAxis.HORIZONTAL
                        } else {
                            DragAxis.VERTICAL
                        }
                    }
                }

                when (axis) {
                    DragAxis.HORIZONTAL -> {
                        if (allActivities.size > 1) {
                            change.consume()
                            val clampedX = totalX.coerceIn(-cycleThresholdPx * 1.8f, cycleThresholdPx * 1.8f)
                            scope.launch { dragX.snapTo(clampedX) }
                        }
                    }

                    DragAxis.VERTICAL -> {
                        if (totalY < 0f) {
                            change.consume()
                            val p = (-totalY / dismissThresholdPx).coerceIn(0f, 0.85f)
                            scope.launch { genieProgress.snapTo(p) }
                        }
                    }

                    DragAxis.NONE -> Unit
                }
            },
            onDragEnd = {
                when (axis) {
                    DragAxis.HORIZONTAL -> {
                        val moved = dragX.value
                        if (allActivities.size > 1 && abs(moved) >= cycleThresholdPx) {
                            val step = if (moved < 0f) 1 else -1
                            onCycleStack(step)
                        }
                        scope.launch {
                            dragX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    }

                    DragAxis.VERTICAL -> {
                        if (genieProgress.value >= 0.42f) {
                            gulpAndDismissPrimary()
                        } else {
                            scope.launch {
                                genieProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    }

                    DragAxis.NONE -> Unit
                }
            },
            onDragCancel = {
                scope.launch {
                    dragX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                    genieProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                }
            },
        )
    }

    Box(
        modifier = modifier.padding(top = 4.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (cardMode == ExpandedCardMode.STACK) {
            val visibleStack = orderedCards.take(3)
            visibleStack.reversed().forEachIndexed { reversedIdx, item ->
                val depth = visibleStack.lastIndex - reversedIdx
                val isFront = depth == 0
                val targetScale = (1f - depth * 0.065f).coerceAtLeast(0.84f)
                val targetOffsetY by animateDpAsState(
                    targetValue = (depth * 11).dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "stackDepthOffset_$depth",
                )
                val animatedScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "stackDepthScale_$depth",
                )
                val depthAlpha = (1f - depth * 0.24f).coerceAtLeast(0.45f)

                val cardModifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .zIndex((visibleStack.size - depth).toFloat())
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        translationY = targetOffsetY.toPx()
                        if (isFront) {
                            translationX = dragX.value * 0.65f
                            rotationZ = (dragX.value / 28f).coerceIn(-7f, 7f)
                        }
                        alpha = depthAlpha
                    }
                    .then(
                        if (isFront) {
                            Modifier
                                .testTag(IslandTestTags.ACTIVE_CARD)
                                .genieFunnelEffect(
                                    progress = genieProgress.value,
                                    apertureX = 0.5f,
                                    apertureHalfWidth = 0.20f,
                                )
                                .then(swipeModifier)
                        } else {
                            Modifier.clickable { onFocusActivity(item.id) }
                        }
                    )

                ActivityCardSurface(
                    activity = item,
                    isFocused = isFront,
                    glassMode = glassMode,
                    totalCount = allActivities.size,
                    onDismissClick = if (isFront) ::gulpAndDismissPrimary else null,
                    onToggleMute = if (isFront) onToggleMute else null,
                    onMediaPlayPause = if (isFront) onMediaPlayPause else null,
                    onMediaNext = if (isFront) onMediaNext else null,
                    onMediaPrevious = if (isFront) onMediaPrevious else null,
                    onAcceptCall = if (isFront) onAcceptCall else null,
                    onDeclineCall = if (isFront) onDeclineCall else null,
                    onToggleCallSpeaker = if (isFront) onToggleCallSpeaker else null,
                    onToggleCallMute = if (isFront) onToggleCallMute else null,
                    onToggleTimerPause = if (isFront) onToggleTimerPause else null,
                    onOpenActivity = if (isFront) onOpenActivity else null,
                    modifier = cardModifier,
                )
            }
        } else {
            val sideSpreadPx = with(density) { 126.dp.toPx() }
            val nextCard = if (allActivities.size > 1) {
                allActivities[Math.floorMod(primaryIndex + 1, allActivities.size)]
            } else {
                null
            }
            val prevCard = if (allActivities.size > 2) {
                allActivities[Math.floorMod(primaryIndex - 1, allActivities.size)]
            } else {
                null
            }

            if (prevCard != null) {
                ActivityCardSurface(
                    activity = prevCard,
                    isFocused = false,
                    glassMode = glassMode,
                    totalCount = allActivities.size,
                    onDismissClick = null,
                    onToggleMute = null,
                    onMediaPlayPause = null,
                    onMediaNext = null,
                    onMediaPrevious = null,
                    onAcceptCall = null,
                    onDeclineCall = null,
                    onToggleCallSpeaker = null,
                    onToggleCallMute = null,
                    onToggleTimerPause = null,
                    onOpenActivity = null,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .height(120.dp)
                        .zIndex(1f)
                        .graphicsLayer {
                            translationX = sideSpreadPx + dragX.value * 0.45f
                            scaleX = 0.85f
                            scaleY = 0.85f
                            rotationZ = 4.5f
                            alpha = 0.58f
                        }
                        .clickable { onFocusActivity(prevCard.id) },
                )
            }

            if (nextCard != null) {
                ActivityCardSurface(
                    activity = nextCard,
                    isFocused = false,
                    glassMode = glassMode,
                    totalCount = allActivities.size,
                    onDismissClick = null,
                    onToggleMute = null,
                    onMediaPlayPause = null,
                    onMediaNext = null,
                    onMediaPrevious = null,
                    onAcceptCall = null,
                    onDeclineCall = null,
                    onToggleCallSpeaker = null,
                    onToggleCallMute = null,
                    onToggleTimerPause = null,
                    onOpenActivity = null,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .height(120.dp)
                        .zIndex(1f)
                        .graphicsLayer {
                            translationX = -sideSpreadPx + dragX.value * 0.45f
                            scaleX = 0.85f
                            scaleY = 0.85f
                            rotationZ = -4.5f
                            alpha = 0.58f
                        }
                        .clickable { onFocusActivity(nextCard.id) },
                )
            }

            ActivityCardSurface(
                activity = primary,
                isFocused = true,
                glassMode = glassMode,
                totalCount = allActivities.size,
                onDismissClick = ::gulpAndDismissPrimary,
                onToggleMute = onToggleMute,
                onMediaPlayPause = onMediaPlayPause,
                onMediaNext = onMediaNext,
                onMediaPrevious = onMediaPrevious,
                onAcceptCall = onAcceptCall,
                onDeclineCall = onDeclineCall,
                onToggleCallSpeaker = onToggleCallSpeaker,
                onToggleCallMute = onToggleCallMute,
                onToggleTimerPause = onToggleTimerPause,
                onOpenActivity = onOpenActivity,
                modifier = Modifier
                    .testTag(IslandTestTags.ACTIVE_CARD)
                    .fillMaxWidth(if (allActivities.size > 1) 0.86f else 1f)
                    .height(126.dp)
                    .zIndex(3f)
                    .graphicsLayer {
                        translationX = dragX.value * 0.72f
                        rotationZ = (dragX.value / 32f).coerceIn(-6f, 6f)
                    }
                    .genieFunnelEffect(
                        progress = genieProgress.value,
                        apertureX = 0.5f,
                        apertureHalfWidth = 0.22f,
                    )
                    .then(swipeModifier),
            )
        }
    }
}

@Composable
private fun ActivityCardSurface(
    activity: IslandActivity,
    isFocused: Boolean,
    glassMode: Boolean,
    totalCount: Int,
    onDismissClick: (() -> Unit)?,
    onToggleMute: (() -> Unit)?,
    onMediaPlayPause: (() -> Unit)?,
    onMediaNext: (() -> Unit)?,
    onMediaPrevious: (() -> Unit)?,
    onAcceptCall: ((IslandActivity.Call) -> Unit)?,
    onDeclineCall: ((IslandActivity.Call) -> Unit)?,
    onToggleCallSpeaker: ((IslandActivity.Call) -> Unit)?,
    onToggleCallMute: ((IslandActivity.Call) -> Unit)?,
    onToggleTimerPause: ((String) -> Unit)?,
    onOpenActivity: ((IslandActivity) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val accent = Color(activity.accentHex)
    val language = LocalAppLanguage.current
    val surfaceColor = when {
        glassMode && isFocused -> Color(0x661E293B)
        glassMode -> Color(0x440F172A)
        isFocused -> Color(0xFF111827)
        else -> Color(0xFF0D1320)
    }
    val borderColor = when {
        glassMode && isFocused -> Color.White.copy(alpha = 0.36f)
        glassMode -> Color.White.copy(alpha = 0.16f)
        isFocused -> accent.copy(alpha = 0.42f)
        else -> Color(0xFF1E293B)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = surfaceColor,
        border = BorderStroke(
            width = if (isFocused) 1.dp else 0.75.dp,
            color = borderColor,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Header row: source app/activity visual icon + title + subtitle + trailing live indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        ActivityVisualIcon(
                            activity = activity,
                            accentColor = accent,
                            size = 28.dp,
                            preferAlbumArt = true,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = localizedCompactTitle(activity, language),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = localizedDetailSubtitle(activity, language),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                when (activity) {
                    is IslandActivity.Audio -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AudioWaveformBars(
                                color = accent,
                                barCount = 4,
                                maxBarHeight = 18.dp,
                                active = activity.isPlaying,
                            )
                            if (onToggleMute != null) {
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = onToggleMute,
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = if (activity.volumePercent == 0 || activity.ringerMode == RingerState.SILENT) {
                                            Icons.Rounded.VolumeOff
                                        } else {
                                            Icons.Rounded.VolumeUp
                                        },
                                        contentDescription = stringResource(R.string.island_cd_mute),
                                        tint = accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    is IslandActivity.LiveScore -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFDC2626),
                        ) {
                            Text(
                                text = stringResource(R.string.act_score_live),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    is IslandActivity.FaceId -> {
                        FaceIdPulseIndicator(
                            color = accent,
                            unlocked = activity.state == FaceIdState.UNLOCKED,
                        )
                    }

                    else -> Unit
                }
            }

            // Optional progress strip for Timer & Battery
            when (activity) {
                is IslandActivity.Timer -> {
                    val progress = if (activity.totalSeconds > 0L) {
                        (activity.remainingSeconds.toFloat() / activity.totalSeconds.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = accent,
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                    )
                }

                is IslandActivity.Battery -> {
                    LinearProgressIndicator(
                        progress = { (activity.levelPercent / 100f).coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                    )
                }

                else -> Unit
            }

            // Bottom action/value row tailored per Apple Dynamic Island activity type
            when (activity) {
                is IslandActivity.Audio -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = { onMediaPrevious?.invoke() },
                                enabled = onMediaPrevious != null,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(R.string.island_cd_previous),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.24f),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable(enabled = onMediaPlayPause != null) {
                                        onMediaPlayPause?.invoke()
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (activity.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.island_cd_play_pause),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onMediaNext?.invoke() },
                                enabled = onMediaNext != null,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(R.string.island_cd_next),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = localizedCompactBadge(activity, language),
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                            )
                            if (onDismissClick != null) {
                                CompactDismissChip(onClick = onDismissClick)
                            }
                        }
                    }
                }

                is IslandActivity.Call -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (activity.state == CallState.INCOMING) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFDC2626),
                                modifier = Modifier.clickable { onDeclineCall?.invoke(activity) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CallEnd,
                                        contentDescription = stringResource(R.string.island_cd_decline_call),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.act_call_decline),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF16A34A),
                                modifier = Modifier.clickable { onAcceptCall?.invoke(activity) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = stringResource(R.string.island_cd_accept_call),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.act_call_accept),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = PersianFormatters.formatDurationSeconds(activity.elapsedSeconds, language),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(
                                    onClick = { onToggleCallMute?.invoke(activity) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = if (activity.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = stringResource(R.string.island_cd_mute),
                                        tint = if (activity.isMuted) Color(0xFFF87171) else Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleCallSpeaker?.invoke(activity) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = stringResource(R.string.island_cd_speaker),
                                        tint = if (activity.isSpeakerOn) accent else Color(0xFF94A3B8),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFDC2626),
                                modifier = Modifier.clickable { onDeclineCall?.invoke(activity) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CallEnd,
                                        contentDescription = stringResource(R.string.island_cd_hang_up),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.act_call_end),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                is IslandActivity.Timer -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = localizedCompactBadge(activity, language),
                            style = MaterialTheme.typography.headlineSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (onToggleTimerPause != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { onToggleTimerPause(activity.id) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (activity.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = stringResource(
                                                if (activity.isPaused) R.string.island_cd_resume_timer
                                                else R.string.island_cd_pause_timer
                                            ),
                                            tint = accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (onDismissClick != null) {
                                CompactDismissChip(onClick = onDismissClick)
                            }
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = localizedCompactBadge(activity, language),
                            style = MaterialTheme.typography.headlineSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (onOpenActivity != null && (activity.contentIntentKey != null || activity.packageName != null)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = accent.copy(alpha = 0.22f),
                                    modifier = Modifier.clickable { onOpenActivity(activity) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = stringResource(R.string.island_btn_open),
                                            tint = accent,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.island_btn_open),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                            if (onDismissClick != null) {
                                CompactDismissChip(onClick = onDismissClick)
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.island_live_count,
                                        PersianFormatters.formatDigits(totalCount.toString(), language)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDismissChip(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E293B),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.island_btn_dismiss),
                tint = Color(0xFFE2E8F0),
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.island_btn_dismiss),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFE2E8F0),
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
        val transition = rememberInfiniteTransition(label = "audioWaveform")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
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
                val raw = 0.5f + 0.5f * sin(phase + i * 1.35f)
                (0.28f + 0.72f * raw).coerceIn(0.25f, 1f)
            } else {
                0.28f
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(maxBarHeight * fraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun FaceIdPulseIndicator(
    color: Color,
    unlocked: Boolean,
) {
    if (unlocked) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = stringResource(R.string.act_faceid_unlocked),
            tint = color,
            modifier = Modifier.size(20.dp),
        )
    } else {
        val transition = rememberInfiniteTransition(label = "faceIdPulse")
        val pulse by transition.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "faceIdScale",
        )
        Icon(
            imageVector = Icons.Rounded.Face,
            contentDescription = stringResource(R.string.act_faceid_scanning),
            tint = color,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                },
        )
    }
}

@Composable
private fun ActivityVisualIcon(
    activity: IslandActivity,
    accentColor: Color,
    size: Dp,
    preferAlbumArt: Boolean = false,
) {
    val hostContext = LocalHostContext.current ?: LocalContext.current
    val albumArtKey = (activity as? IslandActivity.Audio)?.albumArtKey
    val isAlbumArt = preferAlbumArt && !albumArtKey.isNullOrBlank()
    val resolvedBitmap = remember(activity.iconKey, activity.packageName, albumArtKey, preferAlbumArt) {
        val primaryKey = if (isAlbumArt) albumArtKey else activity.iconKey
        AppIconCache.resolveIcon(hostContext, primaryKey, activity.packageName)
    }

    if (resolvedBitmap != null) {
        Image(
            bitmap = resolvedBitmap,
            contentDescription = activity.compactTitle,
            contentScale = if (isAlbumArt) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(if (isAlbumArt) 8.dp else 6.dp)),
        )
    } else {
        Icon(
            imageVector = activityFallbackVector(activity),
            contentDescription = activity.compactTitle,
            tint = accentColor,
            modifier = Modifier.size(size),
        )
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
        is IslandActivity.LiveScore -> PersianFormatters.formatDigits("${activity.homeScore} - ${activity.awayScore}", language)
        is IslandActivity.Payment -> PersianFormatters.formatDigits(activity.amountText, language)
        is IslandActivity.Notification -> activity.appName.ifBlank { stringResource(R.string.act_notification_badge) }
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
    }
}

private fun activityFallbackVector(activity: IslandActivity): ImageVector {
    return when (activity) {
        is IslandActivity.Battery -> if (activity.isCharging) {
            Icons.Rounded.BatteryChargingFull
        } else {
            Icons.Rounded.BatteryStd
        }

        is IslandActivity.Audio -> if (activity.isPlaying) {
            Icons.Rounded.GraphicEq
        } else if (activity.volumePercent == 0 || activity.ringerMode == RingerState.SILENT) {
            Icons.Rounded.VolumeOff
        } else {
            Icons.Rounded.VolumeUp
        }

        is IslandActivity.Call -> Icons.Rounded.Call
        is IslandActivity.Timer -> Icons.Rounded.Timer
        is IslandActivity.Bluetooth -> if (!activity.isConnected) {
            Icons.Rounded.BluetoothDisabled
        } else {
            when (activity.deviceKind) {
                BluetoothDeviceKind.HEADPHONES -> Icons.Rounded.Headphones
                BluetoothDeviceKind.SPEAKER -> Icons.Rounded.Speaker
                BluetoothDeviceKind.WATCH -> Icons.Rounded.Watch
                BluetoothDeviceKind.GENERIC -> Icons.Rounded.Bluetooth
            }
        }

        is IslandActivity.FaceId -> if (activity.state == FaceIdState.UNLOCKED) {
            Icons.Rounded.LockOpen
        } else {
            Icons.Rounded.Face
        }

        is IslandActivity.Navigation -> when (activity.direction) {
            NavDirection.LEFT -> Icons.Rounded.ArrowBack
            NavDirection.RIGHT -> Icons.Rounded.ArrowForward
            NavDirection.UTURN -> Icons.Rounded.Undo
            NavDirection.ARRIVE -> Icons.Rounded.Flag
            NavDirection.STRAIGHT -> Icons.Rounded.ArrowUpward
        }

        is IslandActivity.LiveScore -> Icons.Rounded.SportsSoccer
        is IslandActivity.Payment -> Icons.Rounded.CreditCard
        is IslandActivity.Notification -> Icons.Rounded.NotificationsActive
    }
}
