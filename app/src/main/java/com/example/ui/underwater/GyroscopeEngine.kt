package com.example.ui.underwater

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Lock-free, VSYNC-paced gyroscope tilt state read strictly inside
 * graphicsLayer / draw phases so 60Hz–120Hz updates trigger ZERO Compose recompositions.
 */
@Stable
class GyroTiltState {
    /** Normalized horizontal tilt in [-1f, +1f] (positive = tilted right). */
    val tiltX = mutableFloatStateOf(0f)

    /** Normalized vertical tilt in [-1f, +1f] (positive = tilted forward/down). */
    val tiltY = mutableFloatStateOf(0f)

    var targetX: Float = 0f
    var targetY: Float = 0f
    var sensorAvailable by mutableStateOf(false)
}

val LocalGyroTiltState = staticCompositionLocalOf<GyroTiltState?> { null }

private fun wrapRadians(angle: Float): Float {
    var a = angle
    val twoPi = (2.0 * PI).toFloat()
    val pi = PI.toFloat()
    while (a > pi) a -= twoPi
    while (a < -pi) a += twoPi
    return a
}

@Suppress("DEPRECATION")
private fun currentDisplayRotation(context: Context): Int {
    val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    return display?.rotation ?: Surface.ROTATION_0
}

@Composable
fun rememberGyroTiltState(enabled: Boolean): GyroTiltState {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { GyroTiltState() }
    var isForeground by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isForeground = true
                Lifecycle.Event.ON_PAUSE -> isForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, enabled, isForeground) {
        if (!enabled || !isForeground) {
            state.targetX = 0f
            state.targetY = 0f
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            val chosenSensor = rotationSensor ?: gyroSensor ?: accelSensor
            state.sensorAvailable = chosenSensor != null

            if (sensorManager == null || chosenSensor == null) {
                state.targetX = 0f
                state.targetY = 0f
                onDispose {}
            } else {
                val rotMatrix = FloatArray(9)
                val remappedMatrix = FloatArray(9)
                val orientation = FloatArray(3)
                var initializedBaseline = false
                var restPitch = 0f
                var restRoll = 0f
                var lastSensorNs = 0L

                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        when (event.sensor.type) {
                            Sensor.TYPE_GAME_ROTATION_VECTOR,
                            Sensor.TYPE_ROTATION_VECTOR -> {
                                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                                val displayRot = currentDisplayRotation(context)
                                when (displayRot) {
                                    Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
                                        rotMatrix,
                                        SensorManager.AXIS_Y,
                                        SensorManager.AXIS_MINUS_X,
                                        remappedMatrix
                                    )
                                    Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
                                        rotMatrix,
                                        SensorManager.AXIS_MINUS_X,
                                        SensorManager.AXIS_MINUS_Y,
                                        remappedMatrix
                                    )
                                    Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
                                        rotMatrix,
                                        SensorManager.AXIS_MINUS_Y,
                                        SensorManager.AXIS_X,
                                        remappedMatrix
                                    )
                                    else -> System.arraycopy(rotMatrix, 0, remappedMatrix, 0, 9)
                                }
                                SensorManager.getOrientation(remappedMatrix, orientation)
                                val pitch = orientation[1]
                                val roll = orientation[2]

                                if (!initializedBaseline) {
                                    restPitch = pitch
                                    restRoll = roll
                                    initializedBaseline = true
                                }

                                val dt = if (lastSensorNs == 0L) 0.016f
                                else ((event.timestamp - lastSensorNs) / 1_000_000_000f).coerceIn(0.002f, 0.08f)
                                lastSensorNs = event.timestamp

                                val dPitch = wrapRadians(pitch - restPitch)
                                val dRoll = wrapRadians(roll - restRoll)

                                // Gently adapt resting posture baseline so any holding angle centers naturally
                                val baseFollow = (1f - exp(-dt * 0.85f))
                                restPitch = wrapRadians(restPitch + dPitch * baseFollow)
                                restRoll = wrapRadians(restRoll + dRoll * baseFollow)

                                val maxAngleRad = 0.36f // ~21 deg tilt reaches full range
                                state.targetX = (dRoll / maxAngleRad).coerceIn(-1f, 1f)
                                state.targetY = (-dPitch / maxAngleRad).coerceIn(-1f, 1f)
                            }

                            Sensor.TYPE_GYROSCOPE -> {
                                val dt = if (lastSensorNs == 0L) 0.016f
                                else ((event.timestamp - lastSensorNs) / 1_000_000_000f).coerceIn(0.002f, 0.08f)
                                lastSensorNs = event.timestamp

                                val wx = event.values[0]
                                val wy = event.values[1]
                                val (dx, dy) = when (currentDisplayRotation(context)) {
                                    Surface.ROTATION_90 -> -wx to wy
                                    Surface.ROTATION_180 -> -wy to -wx
                                    Surface.ROTATION_270 -> wx to -wy
                                    else -> wy to wx
                                }
                                val decay = exp(-dt * 2.2f)
                                state.targetX = (state.targetX * decay + dx * dt * 1.85f).coerceIn(-1f, 1f)
                                state.targetY = (state.targetY * decay + dy * dt * 1.85f).coerceIn(-1f, 1f)
                            }

                            Sensor.TYPE_ACCELEROMETER -> {
                                val ax = event.values[0]
                                val ay = event.values[1]
                                val az = event.values[2]
                                val norm = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(1f)
                                val pitch = atan2(-ay, az)
                                val roll = atan2(ax, norm)
                                if (!initializedBaseline) {
                                    restPitch = pitch
                                    restRoll = roll
                                    initializedBaseline = true
                                }
                                val dt = if (lastSensorNs == 0L) 0.016f
                                else ((event.timestamp - lastSensorNs) / 1_000_000_000f).coerceIn(0.002f, 0.08f)
                                lastSensorNs = event.timestamp

                                val dPitch = wrapRadians(pitch - restPitch)
                                val dRoll = wrapRadians(roll - restRoll)
                                val baseFollow = (1f - exp(-dt * 0.90f))
                                restPitch = wrapRadians(restPitch + dPitch * baseFollow)
                                restRoll = wrapRadians(restRoll + dRoll * baseFollow)

                                val maxAngleRad = 0.40f
                                state.targetX = (dRoll / maxAngleRad).coerceIn(-1f, 1f)
                                state.targetY = (dPitch / maxAngleRad).coerceIn(-1f, 1f)
                            }
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                sensorManager.registerListener(listener, chosenSensor, SensorManager.SENSOR_DELAY_GAME)
                onDispose {
                    sensorManager.unregisterListener(listener)
                }
            }
        }
    }

    // Display-VSYNC frame interpolator: paces identically at 60Hz, 90Hz, or 120Hz
    LaunchedEffect(enabled, isForeground) {
        var lastFrameNs = 0L
        while (isActive) {
            withFrameNanos { nowNs ->
                val dt = if (lastFrameNs == 0L) 0.0083f
                else ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastFrameNs = nowNs

                val smoothRate = if (enabled && isForeground) 15f else 10f
                val alpha = 1f - exp(-dt * smoothRate)
                val nextX = state.tiltX.floatValue + (state.targetX - state.tiltX.floatValue) * alpha
                val nextY = state.tiltY.floatValue + (state.targetY - state.tiltY.floatValue) * alpha

                state.tiltX.floatValue = if (abs(nextX) < 0.0005f && abs(state.targetX) < 0.0005f) 0f else nextX
                state.tiltY.floatValue = if (abs(nextY) < 0.0005f && abs(state.targetY) < 0.0005f) 0f else nextY
            }
            if ((!enabled || !isForeground) &&
                state.tiltX.floatValue == 0f &&
                state.tiltY.floatValue == 0f
            ) {
                break
            }
        }
    }

    return state
}
