package com.example.ioslauncher.ui.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI

/**
 * Low-overhead tilt provider for Liquid Glass 2.0 specular rims.
 * Uses TYPE_GAME_ROTATION_VECTOR (no magnetometer jitter), falling back to TYPE_ACCELEROMETER.
 * Registers only while the host Lifecycle is RESUMED to avoid idle battery drain.
 */
@Composable
fun rememberGyroTiltOffset(
    enabled: Boolean,
    smoothingAlpha: Float = 0.14f
): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tiltState = remember { mutableStateOf(Offset(-0.35f, -0.55f)) }

    DisposableEffect(enabled, context, lifecycleOwner) {
        if (!enabled) {
            tiltState.value = Offset(-0.35f, -0.55f)
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        val accelSensor = if (rotationSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else null
        val activeSensor = rotationSensor ?: accelSensor

        if (sensorManager == null || activeSensor == null) {
            return@DisposableEffect onDispose {}
        }

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        var smoothX = tiltState.value.x
        var smoothY = tiltState.value.y

        // Capture neutral baseline pitch on first sample so holding phone naturally centers the glint
        var baselineCaptured = false
        var basePitch = 0f
        var baseRoll = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (rawX, rawY) = when (event.sensor.type) {
                    Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val pitch = orientationAngles[1] // [-pi/2, pi/2]
                        val roll = orientationAngles[2]  // [-pi, pi]
                        if (!baselineCaptured) {
                            basePitch = pitch
                            baseRoll = roll
                            baselineCaptured = true
                        }
                        val nx = ((roll - baseRoll) / (PI.toFloat() * 0.25f)).coerceIn(-1f, 1f)
                        val ny = ((pitch - basePitch) / (PI.toFloat() * 0.25f)).coerceIn(-1f, 1f)
                        nx to ny
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val nx = (-event.values[0] / 5.5f).coerceIn(-1f, 1f)
                        val ny = ((event.values[1] - 5.5f) / 5.5f).coerceIn(-1f, 1f)
                        nx to ny
                    }
                    else -> return
                }

                smoothX += smoothingAlpha * (rawX - smoothX)
                smoothY += smoothingAlpha * (rawY - smoothY)
                tiltState.value = Offset(smoothX, smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        var registered = false
        fun register() {
            if (!registered) {
                sensorManager.registerListener(
                    listener,
                    activeSensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
                registered = true
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    baselineCaptured = false
                    register()
                }
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    return tiltState
}
