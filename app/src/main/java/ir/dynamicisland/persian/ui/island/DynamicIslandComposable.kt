package ir.dynamicisland.persian.ui.island

/*
 * Dynamic Island interactive UI combining:
 * - Stack & Carousel card decks, swipe-to-cycle, swipe-up genie funnel gulp dismiss,
 *   and emerge ripple ring (adapted from MIT-licensed rit3zh/genie-island).
 * - Pull-down spring expand on compact pill, swipe-up genie collapse on expanded card,
 *   velocity-stretched satellite blur/darken merge, and liquify bottom-edge drips
 *   (adapted from MIT-licensed rit3zh/expo-scroll-metaball).
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.IslandActivity
import ir.dynamicisland.persian.model.IslandUiState
import ir.dynamicisland.persian.model.RingerState
import ir.dynamicisland.persian.rendering.GenieRippleOverlay
import ir.dynamicisland.persian.rendering.GooeyIslandSurface
import ir.dynamicisland.persian.rendering.GooeyRenderTier
import ir.dynamicisland.persian.rendering.computePullDownTension
import ir.dynamicisland.persian.rendering.computeStretchDropParams
import ir.dynamicisland.persian.rendering.genieFunnelEffect
import ir.dynamicisland.persian.rendering.resolveGooeyRenderTier
import ir.dynamicisland.persian.util.PersianFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs

object IslandTestTags {
    const val ROOT = "island_root"
    const val COMPACT_PILL = "island_compact_pill"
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
    onToggleCardMode: () -> Unit = {},
    onToggleMute: (() -> Unit)? = null,
    renderTier: GooeyRenderTier = resolveGooeyRenderTier(),
) {
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val primary = state.primaryActivity
    val secondary = state.secondaryActivity
    val isExpanded = state.isExpanded && primary != null
    val hasSatellite = !isExpanded && secondary != null

    // Pull-down gesture state on compact pill to spring-expand with liquid tension
    val pullDownDragY = remember { Animatable(0f) }
    val pullExpandThresholdPx = with(density) { 26.dp.toPx() }
    val pullTension = remember(pullDownDragY.value, pullExpandThresholdPx) {
        computePullDownTension(pullDownDragY.value, pullExpandThresholdPx)
    }

    // Emerge / arrival ripple ring animation
    val rippleProgress = remember { Animatable(1f) }
    var rippleActive by remember { mutableStateOf(false) }
    var prevExpanded by remember { mutableStateOf(isExpanded) }
    var lastArrivalId by remember { mutableLongStateOf(state.arrivalEventId) }

    // Liquify bottom-edge drip spring + phase wave (finite animations, zero idle drain)
    val expandDrip = remember { Animatable(if (isExpanded) 0.24f else 0f) }
    val dripPhase = remember { Animatable(0f) }

    LaunchedEffect(isExpanded, state.arrivalEventId, state.settings.liquifyDripsEnabled) {
        val justExpanded = isExpanded && !prevExpanded
        val newArrival = state.arrivalEventId > lastArrivalId
        prevExpanded = isExpanded
        lastArrivalId = state.arrivalEventId

        if (justExpanded) {
            if (state.settings.liquifyDripsEnabled) {
                launch {
                    expandDrip.snapTo(maxOf(expandDrip.value, 0.92f))
                    expandDrip.animateTo(
                        targetValue = 0.26f,
                        animationSpec = spring(
                            dampingRatio = 0.48f,
                            stiffness = Spring.StiffnessLow,
                        ),
                    )
                }
                launch {
                    dripPhase.animateTo(
                        targetValue = dripPhase.value + (PI * 1.4f).toFloat(),
                        animationSpec = tween(durationMillis = 620, easing = LinearOutSlowInEasing),
                    )
                }
            }
        } else if (!isExpanded) {
            launch {
                expandDrip.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 180),
                )
            }
        } else if (state.settings.liquifyDripsEnabled && expandDrip.value < 0.20f) {
            launch {
                expandDrip.animateTo(0.26f, spring(stiffness = Spring.StiffnessLow))
            }
        } else if (!state.settings.liquifyDripsEnabled) {
            launch { expandDrip.snapTo(0f) }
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

    // Genie funnel progress for collapsing the expanded card into the pill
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

    val pullStretchDp = if (!isExpanded) pullTension.stretchYDp.dp else 0.dp
    val pillWidth by animateDpAsState(
        targetValue = when {
            isExpanded -> minOf(336.dp, (screenWidthDp - 32).dp.coerceAtLeast(240.dp))
            primary != null -> 212.dp + (pullTension.progress * 26f).dp
            else -> 136.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandPillWidth",
    )

    val pillHeight by animateDpAsState(
        targetValue = when {
            isExpanded -> if (state.activities.size > 1) 232.dp else 182.dp
            else -> 40.dp + pullStretchDp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandPillHeight",
    )

    val cornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 28.dp else 20.dp,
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

    // Measure transition velocity of satellitePresence to drive stretch-drop + blur/darken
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
    val satelliteDiameter = 38.dp
    val satelliteGap = 10.dp
    val satBaseRadiusPx = with(density) { (satelliteDiameter / 2f).toPx() }
    val stretchDrop = remember(clampedPresence, satVelocity, satBaseRadiusPx) {
        computeStretchDropParams(
            presence = clampedPresence,
            transitionSpeed = satVelocity,
            baseRadiusPx = satBaseRadiusPx,
        )
    }

    // Active drip intensity: driven by pull-down tension, expanded bounce, or swipe-up collapse
    val activeDripAmount = if (state.settings.liquifyDripsEnabled) {
        when {
            isExpanded -> (expandDrip.value * (1f - collapseGenie.value * 0.7f)).coerceIn(0f, 1f)
            else -> pullTension.dripAmount
        }
    } else {
        0f
    }
    val activeDripPhase = dripPhase.value + pullTension.progress * 2.2f

    val extraSatWidth = (satelliteDiameter + satelliteGap) * clampedPresence
    val accentColor = Color(primary?.accentHex ?: 0xFF38BDF8L)
    val surfaceWidth = pillWidth + extraSatWidth + 32.dp
    val surfaceHeight = pillHeight + 48.dp

    val pullDownModifier = Modifier.pointerInput(primary?.id, state.settings.hapticEnabled) {
        if (primary == null) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalY = 0f
            var crossedThreshold = false
            val slopChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                if (over > 0f) {
                    change.consume()
                    totalY = over + viewConfiguration.touchSlop
                }
            }
            if (slopChange != null && totalY > 0f) {
                scope.launch { pullDownDragY.snapTo(totalY) }
                val completed = verticalDrag(slopChange.id) { change ->
                    val dy = change.positionChange().y
                    totalY = (totalY + dy).coerceAtLeast(0f)
                    if (totalY > 0f) {
                        change.consume()
                    }
                    scope.launch { pullDownDragY.snapTo(totalY) }
                    if (!crossedThreshold && totalY >= pullExpandThresholdPx) {
                        crossedThreshold = true
                        if (state.settings.hapticEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                }
                if (completed && totalY >= pullExpandThresholdPx) {
                    if (!crossedThreshold && state.settings.hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    scope.launch { pullDownDragY.snapTo(0f) }
                    onToggleExpand()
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
            satelliteStretchPx = stretchDrop.stretchPx,
            neckHandleBoost = stretchDrop.neckHandleBoost,
            dripAmount = activeDripAmount,
            dripPhase = activeDripPhase,
            maxDripDrop = 14.dp,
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
                targetState = isExpanded,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.align(Alignment.Center),
                label = "islandModeContent",
            ) { expanded ->
                if (expanded && primary != null) {
                    ExpandedIslandContainer(
                        primary = primary,
                        allActivities = state.activities,
                        cardMode = state.settings.expandedCardMode,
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
                        modifier = Modifier
                            .testTag(IslandTestTags.EXPANDED_CARD)
                            .width(pillWidth)
                            .height(pillHeight)
                            .genieFunnelEffect(
                                progress = collapseGenie.value,
                                apertureX = 0.5f,
                                apertureHalfWidth = 0.28f,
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
                                .then(pullDownModifier)
                                .combinedClickable(
                                    onClick = {
                                        if (state.hasMultipleActivities) {
                                            if (state.settings.hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onCycleStack(1)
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
                                    onLongClickLabel = "گسترش کارت جزیره پویا",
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
                                                scaleX = clampedPresence * (1f + stretchDrop.stretchRatio * 0.28f)
                                                scaleY = clampedPresence * (1f - stretchDrop.stretchRatio * 0.14f)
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
                                        Icon(
                                            imageVector = activityIcon(secondary),
                                            contentDescription = secondary.compactTitle,
                                            tint = Color(secondary.accentHex),
                                            modifier = Modifier.size(18.dp),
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
private fun CompactPillContent(
    activity: IslandActivity?,
    accentColor: Color,
    pullProgress: Float,
    modifier: Modifier = Modifier,
) {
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
                    text = "جزیره پویا",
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
                    Icon(
                        imageVector = activityIcon(activity),
                        contentDescription = activity.compactTitle,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activity.compactTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = activity.compactBadge,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    maxLines = 1,
                )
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
    allActivities: List<IslandActivity>,
    cardMode: ExpandedCardMode,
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        color = Color(0xFF161E2E),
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
                                contentDescription = "تغییر حالت نمایش کارت‌ها",
                                tint = Color(primary.accentHex),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = cardMode.persianLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "فعالیت زنده",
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
                            contentDescription = "جابه‌جایی فعالیت زنده",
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
                        contentDescription = "جمع کردن کارت",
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
            hapticEnabled = hapticEnabled,
            onCycleStack = onCycleStack,
            onFocusActivity = onFocusActivity,
            onDismissActivity = onDismissActivity,
            onToggleMute = onToggleMute,
            modifier = Modifier
                .testTag(IslandTestTags.CARD_DECK)
                .fillMaxWidth()
                .weight(1f),
        )

        // Footer with dots and swipe-up collapse grabber bar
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
                    text = if (allActivities.size > 1) {
                        "افقی: جابه‌جایی • بالا: بلعیدن"
                    } else {
                        "کشیدن به بالا: بلعیدن در جزیره"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (allActivities.size > 1) {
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
                    .background(Color(0xFF475569))
            )
        }
    }
}

@Composable
private fun ExpandedActivityDeck(
    primary: IslandActivity,
    allActivities: List<IslandActivity>,
    cardMode: ExpandedCardMode,
    hapticEnabled: Boolean,
    onCycleStack: (Int) -> Unit,
    onFocusActivity: (String) -> Unit,
    onDismissActivity: (String) -> Unit,
    onToggleMute: (() -> Unit)?,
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
                    .height(112.dp)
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
                    totalCount = allActivities.size,
                    onDismissClick = if (isFront) ::gulpAndDismissPrimary else null,
                    onToggleMute = if (isFront) onToggleMute else null,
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
                    totalCount = allActivities.size,
                    onDismissClick = null,
                    onToggleMute = null,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .height(108.dp)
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
                    totalCount = allActivities.size,
                    onDismissClick = null,
                    onToggleMute = null,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .height(108.dp)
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
                totalCount = allActivities.size,
                onDismissClick = ::gulpAndDismissPrimary,
                onToggleMute = onToggleMute,
                modifier = Modifier
                    .testTag(IslandTestTags.ACTIVE_CARD)
                    .fillMaxWidth(if (allActivities.size > 1) 0.84f else 1f)
                    .height(112.dp)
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
    totalCount: Int,
    onDismissClick: (() -> Unit)?,
    onToggleMute: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val accent = Color(activity.accentHex)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isFocused) Color(0xFF111827) else Color(0xFF0D1320),
        border = BorderStroke(
            width = if (isFocused) 1.dp else 0.75.dp,
            color = if (isFocused) accent.copy(alpha = 0.42f) else Color(0xFF1E293B),
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = activityIcon(activity),
                            contentDescription = activity.compactTitle,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activity.compactTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = activity.detailSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (activity is IslandActivity.Audio && onToggleMute != null) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = if (activity.volumePercent == 0 || activity.ringerMode == RingerState.SILENT) {
                                Icons.Rounded.VolumeOff
                            } else {
                                Icons.Rounded.VolumeUp
                            },
                            contentDescription = "تغییر وضعیت صدا",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = activity.compactBadge,
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )

                if (onDismissClick != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.clickable(onClick = onDismissClick),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "بستن فعالیت",
                                tint = Color(0xFFE2E8F0),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "حذف",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "فعالیت‌های زنده: ${PersianFormatters.toPersianDigits(totalCount.toString())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                    )
                }
            }
        }
    }
}

private fun activityIcon(activity: IslandActivity): ImageVector {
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

        is IslandActivity.Timer -> Icons.Rounded.Timer
        is IslandActivity.Notification -> Icons.Rounded.NotificationsActive
    }
}