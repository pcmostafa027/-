package com.example.ui.underwater

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AquaSoundEngine
import com.example.ui.theme.LocalGlassColorIntensity
import com.example.ui.theme.LocalIconGlassColors
import com.example.ui.theme.resolveGlassColor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class UnderwaterIntensity(val label: String, val factor: Float) {
    SUBTLE("Subtle", 0.55f),
    BALANCED("Balanced", 1.0f),
    DEEP("Deep Refraction", 1.45f)
}

class DiveOriginTracker {
    var lastTapRootOffset by mutableStateOf<Offset?>(null)
    var livePointerRootOffset by mutableStateOf<Offset?>(null)
    var livePointerTimeMs: Long = 0L
    var backdropRootPos by mutableStateOf(Offset.Zero)
    var activeElementToken by mutableStateOf<Any?>(null)
    val transitionProgress = mutableFloatStateOf(0f)
    var isTransitioning by mutableStateOf(false)
    var isDiveDown by mutableStateOf(true)
    var isCommitted by mutableStateOf(false)
}

val LocalUnderwaterIntensity = compositionLocalOf { UnderwaterIntensity.BALANCED }
val LocalAmbientCausticsEnabled = compositionLocalOf { true }
val LocalIsDarkTheme = compositionLocalOf { false }
val LocalFloorDepth = compositionLocalOf { 1 }
val LocalAquaSoundEngine = staticCompositionLocalOf<AquaSoundEngine?> { null }
val LocalDiveOriginTracker = staticCompositionLocalOf<DiveOriginTracker?> { null }
val LocalOceanWaveTime = staticCompositionLocalOf<State<Float>?> { null }

private val SinkEasing = CubicBezierEasing(0.30f, 0.0f, 0.25f, 1.0f)

/**
 * Root underwater environment backdrop with GPU-accelerated AGSL caustics (API 33+)
 * and soft ocean depth gradients that darken progressively from Floor 1 to Floor 10.
 */
@Composable
fun UnderwaterBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current || isSystemInDarkTheme()
    val causticsEnabled = LocalAmbientCausticsEnabled.current
    val intensity = LocalUnderwaterIntensity.current
    val floorDepth = LocalFloorDepth.current.coerceIn(1, 10)
    val diveOriginTracker = LocalDiveOriginTracker.current
    val depthFraction = (floorDepth - 1) / 9f

    val targetTopColor = if (isDark) {
        lerp(Color(0xFF052A3C), Color(0xFF010B13), depthFraction)
    } else {
        lerp(Color(0xFFDDF4F7), Color(0xFF8BC4D4), depthFraction)
    }
    val targetBottomColor = if (isDark) {
        lerp(Color(0xFF02141F), Color(0xFF000408), depthFraction)
    } else {
        lerp(Color(0xFFEAF7F9), Color(0xFFA7D4E0), depthFraction)
    }
    val targetCausticColor = if (isDark) {
        lerp(Color(0xFF4CE8E0), Color(0xFF1594B8), depthFraction)
    } else {
        lerp(Color(0xFF00A8B5), Color(0xFF006D8F), depthFraction)
    }

    val topColor by animateColorAsState(targetTopColor, tween(1900), label = "depth_top")
    val bottomColor by animateColorAsState(targetBottomColor, tween(1900), label = "depth_bottom")
    val causticColor by animateColorAsState(targetCausticColor, tween(1900), label = "depth_caustic")

    var shaderReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(350L)
        shaderReady = true
    }

    val waveTimeState = if (shaderReady) {
        val infiniteTransition = rememberInfiniteTransition(label = "ocean_wave_master")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 62.83185f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 72_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ocean_wave_time"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val gyroTiltState = LocalGyroTiltState.current

    var backdropCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    CompositionLocalProvider(LocalOceanWaveTime provides waveTimeState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        backdropCoords = coords
                        diveOriginTracker?.backdropRootPos = coords.positionInRoot()
                    }
                }
                .pointerInput(diveOriginTracker) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press || event.type == PointerEventType.Move) {
                                event.changes.firstOrNull()?.let { change ->
                                    if (change.pressed && diveOriginTracker?.isTransitioning != true) {
                                        val rootOffset = backdropCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                                            ?: change.position
                                        diveOriginTracker?.livePointerRootOffset = rootOffset
                                        diveOriginTracker?.livePointerTimeMs = System.currentTimeMillis()
                                    }
                                }
                            }
                        }
                    }
                }
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topColor, bottomColor)
                        )
                    )
                    // Under-layer soft background swell fallback (strictly behind all UI)
                    val tracker = diveOriginTracker
                    if (tracker != null && tracker.isTransitioning &&
                        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !causticsEnabled)
                    ) {
                        val p = tracker.transitionProgress.floatValue
                        val originRoot = tracker.lastTapRootOffset
                        val origin = if (originRoot != null) {
                            originRoot - tracker.backdropRootPos
                        } else {
                            Offset(size.width * 0.5f, size.height * 0.5f)
                        }
                        if (tracker.isDiveDown && p > 0.005f) {
                            val swellT = (p / 0.58f).coerceIn(0f, 1f)
                            val radius = (size.maxDimension * 1.15f * swellT).coerceAtLeast(12f)
                            val fade = (1f - swellT * 0.65f) * (if (isDark) 0.42f else 0.34f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to causticColor.copy(alpha = fade * 0.55f),
                                    0.65f to causticColor.copy(alpha = fade * 0.85f),
                                    0.85f to Color.White.copy(alpha = fade * 0.55f),
                                    1.0f to Color.Transparent,
                                    center = origin,
                                    radius = radius
                                ),
                                radius = radius,
                                center = origin
                            )
                        }
                    }
                }
        ) {
            if (shaderReady && causticsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                AnimatedCausticLayer(
                    waveTimeState = waveTimeState,
                    topColor = topColor,
                    bottomColor = bottomColor,
                    causticColor = causticColor,
                    intensity = intensity.factor,
                    diveOriginTracker = diveOriginTracker,
                    gyroTiltState = gyroTiltState
                )
            }
            Image(
                painter = painterResource(id = R.drawable.img_ocean_backdrop_1797299172014),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (isDark) 0.16f else 0.09f,
                modifier = Modifier.fillMaxSize()
            )
            content()
        }
    }
}

@Composable
private fun AnimatedCausticLayer(
    waveTimeState: State<Float>,
    topColor: Color,
    bottomColor: Color,
    causticColor: Color,
    intensity: Float,
    diveOriginTracker: DiveOriginTracker?,
    gyroTiltState: GyroTiltState?
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val causticShader = remember { RuntimeShader(CAUSTIC_BACKGROUND_AGSL) }
    val causticBrush = remember(causticShader) { ShaderBrush(causticShader) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val tracker = diveOriginTracker
                val isTransitioning = tracker?.isTransitioning == true
                val waveProgress = if (isTransitioning) tracker!!.transitionProgress.floatValue else 0f
                val waveDir = if (tracker?.isDiveDown != false) 1f else -1f
                val originRoot = tracker?.lastTapRootOffset
                val localOrigin = if (originRoot != null && tracker != null) {
                    originRoot - tracker.backdropRootPos
                } else {
                    Offset(w * 0.5f, h * 0.5f)
                }
                val gx = gyroTiltState?.tiltX?.floatValue ?: 0f
                val gy = gyroTiltState?.tiltY?.floatValue ?: 0f

                causticShader.setFloatUniform("uResolution", w, h)
                causticShader.setFloatUniform("uTime", waveTimeState.value)
                causticShader.setFloatUniform("uTopColor", topColor.red, topColor.green, topColor.blue)
                causticShader.setFloatUniform("uBottomColor", bottomColor.red, bottomColor.green, bottomColor.blue)
                causticShader.setFloatUniform("uCausticColor", causticColor.red, causticColor.green, causticColor.blue)
                causticShader.setFloatUniform("uIntensity", intensity)
                causticShader.setFloatUniform("uWaveOrigin", localOrigin.x, localOrigin.y)
                causticShader.setFloatUniform("uWaveProgress", waveProgress)
                causticShader.setFloatUniform("uWaveDir", waveDir)
                causticShader.setFloatUniform("uGyroTilt", gx, gy)
                drawRect(brush = causticBrush)
            }
    )
}

private class SheetPosHolder {
    var rootX: Float = 0f
    var rootY: Float = 0f
    var centerX: Float = 0f
    var centerY: Float = 0f
}

/**
 * Sheet-like 3D ocean-wave sway + Gyroscope Parallax + Bubble-Shockwave Scatter modifier:
 * - At rest, synchronizes each tile/icon with the ocean wave clock and optional device gyroscope tilt.
 * - Reads layout positions & sensor states purely inside graphicsLayer for zero recompositions at 120Hz.
 */
fun Modifier.oceanWaveSheet(
    amplitude: Float = 1.0f,
    elementToken: Any? = null
): Modifier = composed {
    val waveTimeState = LocalOceanWaveTime.current
    val intensity = LocalUnderwaterIntensity.current
    val diveOriginTracker = LocalDiveOriginTracker.current
    val gyroTiltState = LocalGyroTiltState.current
    val posHolder = remember { SheetPosHolder() }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val pos = coords.positionInRoot()
                posHolder.rootX = pos.x
                posHolder.rootY = pos.y
                if (diveOriginTracker?.isTransitioning != true) {
                    posHolder.centerX = pos.x + coords.size.width * 0.5f
                    posHolder.centerY = pos.y + coords.size.height * 0.5f
                }
            }
        }
        .graphicsLayer {
            val time = waveTimeState?.value ?: 0f
            var tx = 0f
            var ty = 0f
            var rx = 0f
            var ry = 0f
            var rz = 0f
            var sc = 1f
            var outAlpha = 1f

            if (time > 0.001f && amplitude > 0.001f) {
                val ramp = (time / 1.4f).coerceIn(0f, 1f)
                val posPhase = posHolder.rootX * 0.0042f + posHolder.rootY * 0.0031f
                val phase = time * 1.15f + posPhase
                val amp = amplitude * intensity.factor.coerceIn(0.60f, 1.30f) * ramp

                ty += sin(phase) * 4.5.dp.toPx() * amp
                tx += cos(phase * 0.72f) * 2.2.dp.toPx() * amp
                rx += sin(phase + 0.55f) * 4.2f * amp
                ry += cos(phase * 0.85f) * 4.6f * amp
                rz += sin(phase * 0.52f) * 1.35f * amp
            }

            // Gyroscope 3D tilt & parallax for menus, tiles, cards, dock, and HUD
            if (gyroTiltState != null && amplitude > 0.001f) {
                val gx = gyroTiltState.tiltX.floatValue
                val gy = gyroTiltState.tiltY.floatValue
                if (gx != 0f || gy != 0f) {
                    val gyroAmp = amplitude * intensity.factor.coerceIn(0.65f, 1.35f)
                    tx += gx * 12.dp.toPx() * gyroAmp
                    ty += gy * 9.dp.toPx() * gyroAmp
                    ry += gx * 6.8f * gyroAmp
                    rx += -gy * 6.0f * gyroAmp
                    rz += gx * 1.15f * gyroAmp
                }
            }

            val tracker = diveOriginTracker
            val tapOrigin = tracker?.lastTapRootOffset
            val isTappedElement = elementToken != null && tracker?.activeElementToken === elementToken
            if (tracker != null && tracker.isTransitioning && !isTappedElement && tapOrigin != null) {
                val p = tracker.transitionProgress.floatValue
                val dx = posHolder.centerX - tapOrigin.x
                val dy = posHolder.centerY - tapOrigin.y
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val dirX = dx / dist
                val dirY = dy / dist

                // Organic multi-directional deflection so cards disperse naturally in varied arcs
                val swirlAngle = sin(posHolder.centerX * 0.015f + posHolder.centerY * 0.012f) * 0.36f
                val cosA = cos(swirlAngle)
                val sinA = sin(swirlAngle)
                val spreadX = dirX * cosA - dirY * sinA
                val spreadY = dirX * sinA + dirY * cosA

                if (tracker.isDiveDown && !tracker.isCommitted) {
                    val waveFrontPx = (p / 0.50f).coerceIn(0f, 1.38f) * 1260.dp.toPx()

                    // Gentle buoying lift as the background wave swell crests beneath this glass card
                    val crestDiff = (dist - waveFrontPx * 0.72f) / 180.dp.toPx()
                    val crestLift = kotlin.math.exp(-crestDiff * crestDiff)
                    sc *= (1f + 0.06f * crestLift)

                    val waveHit = ((waveFrontPx - dist * 0.54f) / 420.dp.toPx()).coerceIn(0f, 1f)
                    val scatter = waveHit * waveHit * (3f - 2f * waveHit)
                    if (scatter > 0.001f) {
                        val pushPx = 230.dp.toPx() * scatter
                        tx += spreadX * pushPx
                        ty += spreadY * pushPx + 20.dp.toPx() * scatter
                        ry += spreadX * 26f * scatter
                        rx += -spreadY * 22f * scatter
                        rz += sin(posHolder.centerX * 0.02f + posHolder.centerY * 0.015f) * 16f * scatter
                        sc *= (1f - 0.24f * scatter).coerceIn(0.72f, 1.08f)
                        outAlpha = (1f - 0.90f * scatter).coerceIn(0.06f, 1f)
                    }
                } else if (!tracker.isDiveDown && tracker.isCommitted) {
                    val backT = ((p - 0.48f) / 0.52f).coerceIn(0f, 1f)
                    val inv = 1f - backT
                    val reverseScatter = inv * inv * (3f - 2f * inv) * 0.72f
                    if (reverseScatter > 0.001f) {
                        val pushPx = 155.dp.toPx() * reverseScatter
                        tx += spreadX * pushPx
                        ty += spreadY * pushPx
                        ry += spreadX * 18f * reverseScatter
                        rx += -spreadY * 15f * reverseScatter
                        rz += sin(posHolder.centerX * 0.02f + posHolder.centerY * 0.015f) * 10f * reverseScatter
                        sc *= (1f - 0.16f * reverseScatter).coerceIn(0.80f, 1f)
                        outAlpha = (1f - 0.60f * reverseScatter).coerceIn(0.30f, 1f)
                    }
                }
            }

            cameraDistance = 12f * density
            translationX = tx
            translationY = ty
            rotationX = rx
            rotationY = ry
            rotationZ = rz
            scaleX = sc
            scaleY = sc
            alpha = outAlpha
        }
}

/**
 * GPU-accelerated Liquid Glass overlay modifier:
 * Adds curved Fresnel glass rim highlights, chromatic sheen, and dynamic reflections
 * that shift subtly with the 3D ocean-wave & gyroscope tilt of the element.
 */
fun Modifier.liquidGlassSheen(
    cornerRadiusDp: Dp = 24.dp,
    accentColor: Color = Color.Unspecified,
    waveAmplitude: Float = 1.0f
): Modifier = composed {
    val waveTimeState = LocalOceanWaveTime.current
    val gyroTiltState = LocalGyroTiltState.current
    val isDark = LocalIsDarkTheme.current || isSystemInDarkTheme()
    val resolvedAccent = if (accentColor == Color.Unspecified) {
        MaterialTheme.colorScheme.primary
    } else {
        accentColor
    }
    val posHolder = remember { SheetPosHolder() }
    val glassHolder = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            LiquidGlassShaderHolder()
        } else {
            null
        }
    }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val pos = coords.positionInRoot()
                posHolder.rootX = pos.x
                posHolder.rootY = pos.y
            }
        }
        .drawWithContent {
            drawContent()
            if (size.width < 2f || size.height < 2f) return@drawWithContent
            val time = waveTimeState?.value ?: 0f
            val gx = gyroTiltState?.tiltX?.floatValue ?: 0f
            val gy = gyroTiltState?.tiltY?.floatValue ?: 0f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && glassHolder != null &&
                (time > 0.001f || gx != 0f || gy != 0f)
            ) {
                val posPhase = posHolder.rootX * 0.0042f + posHolder.rootY * 0.0031f
                val phase = time * 1.15f + posPhase
                val tiltX = sin(phase + 0.55f) * waveAmplitude - gy * 1.35f
                val tiltY = cos(phase * 0.85f) * waveAmplitude + gx * 1.35f
                val brush = glassHolder.updateBrush(
                    width = size.width,
                    height = size.height,
                    cornerRadiusPx = cornerRadiusDp.toPx(),
                    time = time,
                    tiltX = tiltX,
                    tiltY = tiltY,
                    accentColor = resolvedAccent,
                    isDark = isDark
                )
                drawRect(brush = brush)
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.11f else 0.24f),
                            Color.Transparent,
                            resolvedAccent.copy(alpha = if (isDark) 0.06f else 0.04f)
                        )
                    )
                )
            }
        }
}

private class InteractiveGeometryHolder {
    var width: Int = 1
    var height: Int = 1
    var touchX: Float = 0f
    var touchY: Float = 0f
    var hasTouch: Boolean = false
    var coords: LayoutCoordinates? = null
}

/**
 * Signature Underwater Interaction Modifier:
 * - On tap/press, the element slowly sinks downward in Z/Y depth, gently tilts toward the touch point,
 *   and applies GPU-accelerated AGSL refraction & caustic shimmer.
 * - On release, it emits a water ripple and smoothly buoys back up to its resting position.
 * - Uses lock-free geometry holders so pointer tracking & resizing trigger zero recompositions.
 */
fun Modifier.underwaterInteractive(
    enabled: Boolean = true,
    sinkDepthDp: Dp = 7.dp,
    drownOnClick: Boolean = false,
    elementToken: Any? = null,
    testTag: String? = null,
    role: Role? = Role.Button,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val intensity = LocalUnderwaterIntensity.current
    val soundEngine = LocalAquaSoundEngine.current
    val diveOriginTracker = LocalDiveOriginTracker.current
    val tintColor = MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val geom = remember { InteractiveGeometryHolder() }
    var isDrowning by remember { mutableStateOf(false) }
    val drownFade = remember { Animatable(0f) }
    val rippleAnim = remember { Animatable(0f) }

    val targetSink = when {
        !enabled -> 0f
        isDrowning -> 2.4f
        isPressed -> 1f
        else -> 0f
    }

    val sinkProgress by animateFloatAsState(
        targetValue = targetSink,
        animationSpec = when {
            isDrowning -> tween(durationMillis = 1280, easing = SinkEasing)
            isPressed -> tween(durationMillis = 720, easing = SinkEasing)
            else -> spring(dampingRatio = 0.78f, stiffness = 62f)
        },
        label = "underwater_sink"
    )

    var shaderHolder by remember { mutableStateOf<UnderwaterRefractionEffectHolder?>(null) }

    LaunchedEffect(isDrowning) {
        if (isDrowning && enabled) {
            if (shaderHolder == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                shaderHolder = UnderwaterRefractionEffectHolder()
            }
            drownFade.snapTo(0f)
            rippleAnim.snapTo(0.08f)
            coroutineScope {
                launch {
                    drownFade.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 1280, easing = SinkEasing)
                    )
                }
                launch {
                    rippleAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing)
                    )
                }
            }
            // Wait until the full ~3s dive transition finishes so the icon never flashes back before floor swap
            kotlinx.coroutines.delay(120L)
            while (diveOriginTracker?.isTransitioning == true) {
                kotlinx.coroutines.delay(32L)
            }
            isDrowning = false
            drownFade.snapTo(0f)
            rippleAnim.snapTo(0f)
        }
    }

    LaunchedEffect(isPressed) {
        if (isPressed && enabled) {
            if (shaderHolder == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                shaderHolder = UnderwaterRefractionEffectHolder()
            }
            rippleAnim.snapTo(0.05f)
        } else if (!isDrowning && rippleAnim.value > 0.005f && enabled) {
            rippleAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing)
            )
            rippleAnim.snapTo(0f)
        }
    }

    val baseModifier = if (testTag != null) this.testTag(testTag) else this

    val clickableModifier = if (onClick != null) {
        baseModifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = tintColor),
                enabled = enabled,
                role = role,
                onClick = {
                    soundEngine?.playDing()
                    if (drownOnClick) {
                        diveOriginTracker?.activeElementToken = elementToken
                        val recentRoot = diveOriginTracker?.livePointerRootOffset
                        val isRecentPointer = recentRoot != null &&
                            (System.currentTimeMillis() - (diveOriginTracker?.livePointerTimeMs ?: 0L)) < 2000L
                        if (isRecentPointer) {
                            diveOriginTracker?.lastTapRootOffset = recentRoot
                        } else {
                            geom.coords?.let { coords ->
                                if (coords.isAttached) {
                                    val tapLocal = if (geom.hasTouch) {
                                        Offset(geom.touchX, geom.touchY)
                                    } else {
                                        Offset(geom.width * 0.5f, geom.height * 0.5f)
                                    }
                                    diveOriginTracker?.lastTapRootOffset = coords.localToRoot(tapLocal)
                                }
                            }
                        }
                        isDrowning = true
                    }
                    onClick()
                }
            )
    } else {
        baseModifier
    }

    clickableModifier
        .onGloballyPositioned { geom.coords = it }
        .onSizeChanged { size ->
            geom.width = size.width
            geom.height = size.height
            if (!geom.hasTouch) {
                geom.touchX = size.width * 0.5f
                geom.touchY = size.height * 0.5f
            }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press || event.type == PointerEventType.Move) {
                        event.changes.firstOrNull()?.let { change ->
                            if (change.pressed) {
                                geom.touchX = change.position.x
                                geom.touchY = change.position.y
                                geom.hasTouch = true
                            }
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            val factor = intensity.factor
            val sinkPx = sinkDepthDp.toPx() * factor
            val tracker = diveOriginTracker
            val isTrackedDiveTap = tracker != null &&
                tracker.isTransitioning &&
                tracker.isDiveDown &&
                !tracker.isCommitted &&
                elementToken != null &&
                tracker.activeElementToken === elementToken

            val smoothFade: Float
            val activeSink: Float
            if (isTrackedDiveTap) {
                val p = tracker!!.transitionProgress.floatValue
                // Very gently and gradually dissolve to 0 alpha over p = 0.00 -> 0.44 before zoom starts at 0.50
                val fadeT = (p / 0.44f).coerceIn(0f, 1f)
                smoothFade = fadeT * fadeT * (3f - 2f * fadeT)
                activeSink = maxOf(sinkProgress, fadeT * 2.4f)
            } else {
                val f = drownFade.value.coerceIn(0f, 1f)
                smoothFade = f * f * (3f - 2f * f)
                activeSink = sinkProgress
            }

            translationY = sinkPx * activeSink
            val baseScale = (1f - (0.042f * factor.coerceAtMost(1.25f) * activeSink)).coerceIn(0.76f, 1f)
            val stoneShrink = 1f - (0.24f * smoothFade)
            val scale = baseScale * stoneShrink
            scaleX = scale
            scaleY = scale
            alpha = (1f - smoothFade).coerceIn(0f, 1f)

            val cx = (geom.width * 0.5f).coerceAtLeast(1f)
            val cy = (geom.height * 0.5f).coerceAtLeast(1f)
            val normX = ((geom.touchX - cx) / cx).coerceIn(-1f, 1f)
            val normY = ((geom.touchY - cy) / cy).coerceIn(-1f, 1f)
            cameraDistance = 14f * density
            rotationX = -normY * 2.2f * sinkProgress.coerceAtMost(1.4f) * factor
            rotationY = normX * 2.2f * sinkProgress.coerceAtMost(1.4f) * factor

            val rippleValue = rippleAnim.value
            val holder = shaderHolder
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                holder != null &&
                (sinkProgress > 0.005f || rippleValue > 0.005f)
            ) {
                renderEffect = holder.buildRenderEffect(
                    width = geom.width.toFloat(),
                    height = geom.height.toFloat(),
                    touchX = geom.touchX,
                    touchY = geom.touchY,
                    sink = sinkProgress.coerceAtMost(1.5f),
                    ripple = rippleValue,
                    intensity = factor,
                    tintColor = tintColor
                )
            } else {
                renderEffect = null
            }
        }
}

/**
 * Liquid Glass Material 3 card submerged in water with curved Fresnel specular border,
 * translucent backdrop visibility, subtle wave buoyancy, and sink/refraction physics.
 */
@Composable
fun UnderwaterCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    drownOnClick: Boolean = false,
    waveAmplitude: Float = 0.24f,
    testTag: String? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current || isSystemInDarkTheme()
    val iconColors = LocalIconGlassColors.current
    val glassIntensity = LocalGlassColorIntensity.current
    val globalGlassAccent = resolveGlassColor("dock_glass", MaterialTheme.colorScheme.primary, iconColors)
    val baseBg = containerColor?.copy(alpha = (containerColor.alpha * 0.78f).coerceIn(0.32f, 0.86f))
        ?: if (isDark) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.46f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
        }
    val cardBg = lerp(baseBg, globalGlassAccent.copy(alpha = baseBg.alpha), (glassIntensity * 0.28f).coerceIn(0f, 0.24f))
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.42f),
                globalGlassAccent.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.14f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.92f),
                globalGlassAccent.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.58f)
            )
        }
    )

    val elementToken = remember { Any() }

    Surface(
        modifier = modifier
            .oceanWaveSheet(amplitude = waveAmplitude, elementToken = elementToken)
            .clip(shape)
            .underwaterInteractive(
                enabled = onClick != null,
                sinkDepthDp = 8.dp,
                drownOnClick = drownOnClick,
                elementToken = elementToken,
                testTag = testTag,
                onClick = onClick
            )
            .liquidGlassSheen(
                cornerRadiusDp = 24.dp,
                accentColor = globalGlassAccent,
                waveAmplitude = waveAmplitude
            ),
        shape = shape,
        color = cardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.2.dp, borderBrush)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Rounded-square Liquid Glass OS application launcher icon tile.
 * Rocks gently like a thin floating sheet on the passing ocean waves.
 */
@Composable
fun UnderwaterAppTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    drownOnClick: Boolean = true,
    badgeText: String? = null
) {
    val isDark = LocalIsDarkTheme.current || isSystemInDarkTheme()
    val glassIntensity = LocalGlassColorIntensity.current
    val tileShape = RoundedCornerShape(26.dp)
    val baseGlassBg = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.54f)
    }
    val tileBg = lerp(
        baseGlassBg,
        accentColor.copy(alpha = baseGlassBg.alpha + 0.10f),
        (glassIntensity * 0.65f).coerceIn(0.04f, 0.48f)
    )

    val elementToken = remember { Any() }

    Surface(
        modifier = modifier
            .oceanWaveSheet(amplitude = 1.0f, elementToken = elementToken)
            .clip(tileShape)
            .underwaterInteractive(
                enabled = true,
                sinkDepthDp = 11.dp,
                drownOnClick = drownOnClick,
                elementToken = elementToken,
                testTag = testTag,
                onClick = onClick
            )
            .liquidGlassSheen(
                cornerRadiusDp = 26.dp,
                accentColor = accentColor,
                waveAmplitude = 1.0f
            ),
        shape = tileShape,
        color = tileBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.3.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (isDark) 0.48f else 0.94f),
                    accentColor.copy(alpha = 0.55f),
                    Color.White.copy(alpha = if (isDark) 0.16f else 0.65f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = if (isDark) 0.36f else 0.26f),
                                    accentColor.copy(alpha = if (isDark) 0.14f else 0.10f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                if (!badgeText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentColor.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Floating Liquid Glass pill button for primary actions and filter chips.
 */
@Composable
fun UnderwaterActionPill(
    label: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    drownOnClick: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current || isSystemInDarkTheme()
    val shape = RoundedCornerShape(18.dp)
    val bg = when {
        selected -> accentColor.copy(alpha = if (isDark) 0.30f else 0.20f)
        isDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.44f)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.60f)
    }
    val fg = if (selected) accentColor else MaterialTheme.colorScheme.onSurface

    val elementToken = remember { Any() }

    Surface(
        modifier = modifier
            .oceanWaveSheet(amplitude = 0.35f, elementToken = elementToken)
            .clip(shape)
            .underwaterInteractive(
                enabled = true,
                sinkDepthDp = 5.dp,
                drownOnClick = drownOnClick,
                elementToken = elementToken,
                testTag = testTag,
                onClick = onClick
            )
            .liquidGlassSheen(
                cornerRadiusDp = 18.dp,
                accentColor = accentColor,
                waveAmplitude = 0.35f
            ),
        shape = shape,
        color = bg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            1.dp,
            if (selected) accentColor.copy(alpha = 0.65f)
            else Color.White.copy(alpha = if (isDark) 0.26f else 0.72f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
