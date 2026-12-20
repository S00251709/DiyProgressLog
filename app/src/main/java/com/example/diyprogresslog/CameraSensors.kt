package com.example.diyprogresslog

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect

private const val MINIMUM_LIGHT_LUX = 50f
private const val MOTION_THRESHOLD = 0.45f
private const val STEADY_DURATION_NANOS = 1_000_000_000L

@Composable
fun CameraSensorFeedback() {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val lightSensor = remember(manager) { manager?.getDefaultSensor(Sensor.TYPE_LIGHT) }
    val accelerometer = remember(manager) { manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    var lightMessage by remember(manager) { mutableStateOf("Checking light…") }
    var motionMessage by remember(manager) { mutableStateOf("Checking motion…") }

    LifecycleStartEffect(manager) {
        var previousX = 0f
        var previousY = 0f
        var previousZ = 0f
        var steadySince = -1L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_LIGHT -> {
                        lightMessage = if (event.values[0] < MINIMUM_LIGHT_LUX) {
                            "More light"
                        } else {
                            "Light OK"
                        }
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val dx = x - previousX
                        val dy = y - previousY
                        val dz = z - previousZ
                        val changeSquared = dx * dx + dy * dy + dz * dz

                        if (steadySince < 0L || changeSquared >= MOTION_THRESHOLD * MOTION_THRESHOLD) {
                            steadySince = event.timestamp
                        }
                        motionMessage = if (event.timestamp - steadySince >= STEADY_DURATION_NANOS) {
                            "Steady"
                        } else {
                            "Hold steady"
                        }

                        previousX = x
                        previousY = y
                        previousZ = z
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val lightRegistered = lightSensor != null && manager?.registerListener(
            listener,
            lightSensor,
            SensorManager.SENSOR_DELAY_NORMAL
        ) == true
        val motionRegistered = accelerometer != null && manager?.registerListener(
            listener,
            accelerometer,
            SensorManager.SENSOR_DELAY_UI
        ) == true

        lightMessage = if (lightRegistered) "Checking light…" else "Light sensor unavailable"
        motionMessage = if (motionRegistered) "Checking motion…" else "Motion sensor unavailable"

        onStopOrDispose { manager?.unregisterListener(listener) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(lightMessage)
        Text(motionMessage)
    }
}
