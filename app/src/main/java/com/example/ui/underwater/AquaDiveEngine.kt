package com.example.ui.underwater

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

const val MAX_BUILDING_FLOORS = 10

enum class DiveDirection {
    DIVE_DOWN,
    SURFACE_UP
}

@Immutable
data class FloorEntry(
    val route: String,
    val label: String,
    val workoutId: String? = null
)

@Immutable
data class DiveTransitionRequest(
    val id: Long,
    val direction: DiveDirection,
    val targetFloor: Int,
    val targetLabel: String,
    val onCommitAtBlackout: () -> Unit
)

private val SlowOceanSwellEasing = CubicBezierEasing(0.32f, 0.0f, 0.24f, 1.0f)
private val SlowZoomDiveEasing = CubicBezierEasing(0.38f, 0.0f, 0.20f, 1.0f)
private val SlowEmergeEasing = CubicBezierEasing(0.20f, 0.0f, 0.22f, 1.0f)
private val SlowPullOutEasing = CubicBezierEasing(0.36f, 0.0f, 0.64f, 1.0f)

/**
 * Orchestrates the calm ~3-second 10-floor background-swell dive & camera-zoom transition:
 * - Forward dive (~3.05s):
 *   1) A deep wave swell rises slowly from the background under the finger (0.00 -> 0.50, 1450ms), gently dispersing surrounding Liquid Glass cards.
 *   2) Camera glides smoothly into the submerged option (0.50 -> 0.72, 750ms).
 *   3) At peak zoom (0.72), the new deeper floor drifts smoothly into focus (0.72 -> 1.00, 850ms).
 * - Reverse (Back / Ascend, ~2.35s):
 *   1) Current floor pulls back gently (0.00 -> 0.48, 1050ms).
 *   2) Previous floor surfaces slowly as scattered Liquid Glass cards glide back into place (0.48 -> 1.00, 1300ms).
 */
@Composable
fun AquaDiveViewport(
    activeTransition: DiveTransitionRequest?,
    onTransitionFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val soundEngine = LocalAquaSoundEngine.current
    val originTracker = LocalDiveOriginTracker.current
    val progressAnim = remember { Animatable(0f) }
    var committedPhase by remember(activeTransition?.id) { mutableStateOf(false) }

    var viewportRootPos by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    LaunchedEffect(activeTransition?.id) {
        if (activeTransition == null) {
            committedPhase = false
            progressAnim.snapTo(0f)
            originTracker?.isTransitioning = false
            originTracker?.isCommitted = false
            originTracker?.transitionProgress?.floatValue = 0f
            originTracker?.activeElementToken = null
            return@LaunchedEffect
        }

        val isDive = activeTransition.direction == DiveDirection.DIVE_DOWN
        committedPhase = false
        progressAnim.snapTo(0f)

        originTracker?.isTransitioning = true
        originTracker?.isDiveDown = isDive
        originTracker?.isCommitted = false
        originTracker?.transitionProgress?.floatValue = 0f

        val syncJob = launch {
            snapshotFlow { progressAnim.value }.collect { value ->
                originTracker?.transitionProgress?.floatValue = value
            }
        }

        try {
            if (isDive) {
                // Phase 1: Deep background wave swells slowly & gently disperses surrounding Liquid Glass cards (0f -> 0.50f, ~1.45s)
                progressAnim.animateTo(
                    targetValue = 0.50f,
                    animationSpec = tween(durationMillis = 1450, easing = SlowOceanSwellEasing)
                )
                // Phase 2: Silky slow camera zoom straight into the submerged spot (0.50f -> 0.72f, ~0.75s)
                progressAnim.animateTo(
                    targetValue = 0.72f,
                    animationSpec = tween(durationMillis = 750, easing = SlowZoomDiveEasing)
                )

                // Switch floor at peak zoom (no blackout)
                committedPhase = true
                originTracker?.isCommitted = true
                soundEngine?.playDive()
                activeTransition.onCommitAtBlackout()

                // Phase 3: New deeper floor drifts slowly & calmly out of the zoom (0.72f -> 1f, ~0.85s)
                progressAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 850, easing = SlowEmergeEasing)
                )
            } else {
                // Reverse Back / Surface: camera pulls back slowly (0f -> 0.48f, ~1.05s)
                progressAnim.animateTo(
                    targetValue = 0.48f,
                    animationSpec = tween(durationMillis = 1050, easing = SlowPullOutEasing)
                )
                committedPhase = true
                originTracker?.isCommitted = true
                soundEngine?.playSurface()
                activeTransition.onCommitAtBlackout()

                // Previous floor surfaces slowly & scattered glass cards glide gently back into rest (0.48f -> 1f, ~1.30s)
                progressAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1300, easing = SlowEmergeEasing)
                )
            }
            onTransitionFinished(activeTransition.id)
        } finally {
            syncJob.cancel()
            originTracker?.isTransitioning = false
            originTracker?.isCommitted = false
            originTracker?.transitionProgress?.floatValue = 0f
            originTracker?.activeElementToken = null
        }
    }

    val isTransitioning = activeTransition != null

    val viewportBounds = remember {
        object {
            var rootX = 0f
            var rootY = 0f
            var width = 1f
            var height = 1f
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                viewportBounds.rootX = pos.x
                viewportBounds.rootY = pos.y
                viewportBounds.width = coords.size.width.toFloat().coerceAtLeast(1f)
                viewportBounds.height = coords.size.height.toFloat().coerceAtLeast(1f)
            }
    ) {
        // Active Floor Content with Stone-Fade + Smooth Camera Zoom (zero per-frame recomposition)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!isTransitioning) return@graphicsLayer
                    val p = progressAnim.value
                    val isDive = activeTransition.direction == DiveDirection.DIVE_DOWN
                    val tapRoot = originTracker?.lastTapRootOffset
                    transformOrigin = if (tapRoot != null) {
                        val fx = ((tapRoot.x - viewportBounds.rootX) / viewportBounds.width).coerceIn(0.02f, 0.98f)
                        val fy = ((tapRoot.y - viewportBounds.rootY) / viewportBounds.height).coerceIn(0.02f, 0.98f)
                        TransformOrigin(fx, fy)
                    } else {
                        TransformOrigin.Center
                    }

                    if (isDive) {
                        if (!committedPhase && p < 0.72f) {
                            if (p < 0.50f) {
                                // Swell rises slowly from background while tapped item sinks; camera barely drifts closer
                                val drift = (p / 0.50f).coerceIn(0f, 1f)
                                val s = 1f + 0.035f * drift
                                scaleX = s
                                scaleY = s
                                alpha = 1f
                            } else {
                                // Silky slow camera zoom straight into the submerged spot
                                val zoomT = ((p - 0.50f) / 0.22f).coerceIn(0f, 1f)
                                val easedZoom = zoomT * zoomT * (3f - 2f * zoomT)
                                val s = 1.035f + 0.82f * easedZoom
                                scaleX = s
                                scaleY = s
                                alpha = (1f - zoomT * 1.08f).coerceIn(0f, 1f)
                            }
                        } else {
                            // New deeper floor drifts softly out of the zoom
                            val openT = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                            val easedOpen = openT * (2f - openT)
                            val s = 0.80f + 0.20f * easedOpen
                            scaleX = s
                            scaleY = s
                            alpha = (easedOpen * 1.18f).coerceIn(0f, 1f)
                        }
                    } else {
                        // Reverse zoom-out on Back / Surface
                        if (!committedPhase && p < 0.48f) {
                            val outT = (p / 0.48f).coerceIn(0f, 1f)
                            val easedOut = outT * outT * (3f - 2f * outT)
                            val s = 1f - 0.24f * easedOut
                            scaleX = s
                            scaleY = s
                            alpha = (1f - easedOut * 1.06f).coerceIn(0f, 1f)
                        } else {
                            val backT = ((p - 0.48f) / 0.52f).coerceIn(0f, 1f)
                            val easedBack = backT * (2f - backT)
                            val s = 1.56f - 0.56f * easedBack
                            scaleX = s
                            scaleY = s
                            alpha = (easedBack * 1.18f).coerceIn(0f, 1f)
                        }
                    }
                }
        ) {
            content()
        }
    }
}

/**
 * Minimalist 10-story submerged building HUD bar showing current depth,
 * 10-pip floor gauge, quick Ascend-1-Floor control, and quick Settings access.
 */
@Composable
fun SubmergedFloorHud(
    currentFloor: Int,
    floorLabel: String,
    canAscend: Boolean,
    showSettingsButton: Boolean,
    onAscend: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current || isSystemInDarkTheme()
    val soundEngine = LocalAquaSoundEngine.current
    val originTracker = LocalDiveOriginTracker.current
    val clampedFloor = currentFloor.coerceIn(1, MAX_BUILDING_FLOORS)
    val depthMeters = (clampedFloor - 1) * 10

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .oceanWaveSheet(amplitude = 0.20f)
            .clip(RoundedCornerShape(20.dp))
            .liquidGlassSheen(
                cornerRadiusDp = 20.dp,
                accentColor = AquaCyan,
                waveAmplitude = 0.20f
            ),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.44f else 0.56f),
        border = BorderStroke(
            1.1.dp,
            Color.White.copy(alpha = if (isDark) 0.32f else 0.80f)
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AnimatedVisibility(
                    visible = canAscend,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(200))
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .underwaterInteractive(
                                enabled = canAscend,
                                sinkDepthDp = 5.dp,
                                drownOnClick = true,
                                testTag = "floor_ascend_button",
                                onClick = onAscend
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = AquaMint.copy(alpha = if (isDark) 0.22f else 0.16f),
                        border = BorderStroke(1.dp, AquaMint.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Ascend one floor",
                                tint = AquaMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "F${clampedFloor - 1}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = AquaMint
                            )
                        }
                    }
                }

                if (!canAscend) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = AquaCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SURFACE",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AquaCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = floorLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (floor in 1..MAX_BUILDING_FLOORS) {
                        val isCurrent = floor == clampedFloor
                        val isVisited = floor <= clampedFloor
                        Box(
                            modifier = Modifier
                                .width(if (isCurrent) 10.dp else 4.dp)
                                .height(if (isCurrent) 10.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCurrent -> AquaCyan
                                        isVisited -> AquaCyan.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
                                    }
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "F$clampedFloor • -${depthMeters}m",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                if (showSettingsButton) {
                    IconButton(
                        onClick = {
                            soundEngine?.playDing()
                            originTracker?.activeElementToken = null
                            originTracker?.livePointerRootOffset?.let { ptr ->
                                if ((System.currentTimeMillis() - originTracker.livePointerTimeMs) < 1500L) {
                                    originTracker.lastTapRootOffset = ptr
                                }
                            }
                            onOpenSettings()
                        },
                        modifier = Modifier.testTag("hud_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
