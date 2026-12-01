package com.hoisly.launcher.lockscreen

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlin.math.sqrt

/** Phone tilt on each axis, -1..1, relative to how the phone is held right now. */
@Stable
class LockTilt {
    var x: Float by mutableFloatStateOf(0f)
    var y: Float by mutableFloatStateOf(0f)
}

/** Max wallpaper shift in dp at full tilt. The wallpaper is scaled up so its edges stay hidden. */
const val LOCK_MOTION_MAX_DP = 10f

private class LockTiltSensor(private val manager: SensorManager, private val state: LockTilt) : SensorEventListener {
    private val sensor: Sensor? =
        manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var smoothX = 0f
    private var smoothZ = 0f
    private var baseX = 0f
    private var baseZ = 0f
    private var primed = false

    fun start(): Boolean {
        val s = sensor ?: return false
        return manager.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        manager.unregisterListener(this)
        primed = false
        state.x = 0f
        state.y = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        val length = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        if (length < 1e-3f) return
        val nx = v[0] / length
        val nz = v[2] / length
        if (!primed) {
            smoothX = nx; smoothZ = nz; baseX = nx; baseZ = nz
            primed = true
        }
        smoothX += (nx - smoothX) * 0.12f
        smoothZ += (nz - smoothZ) * 0.12f
        // The reference slowly follows the phone, so a phone held at an angle drifts back to centre.
        baseX += (smoothX - baseX) * 0.01f
        baseZ += (smoothZ - baseZ) * 0.01f
        state.x = ((smoothX - baseX) * 3f).coerceIn(-1f, 1f)
        state.y = ((smoothZ - baseZ) * 3f).coerceIn(-1f, 1f)
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
}

/** Reads the tilt of the phone while [enabled]; no permission needed. Stays at 0 when disabled. */
@Composable
fun rememberLockTilt(enabled: Boolean): LockTilt {
    val context = LocalContext.current
    val tilt = remember { LockTilt() }
    DisposableEffect(enabled) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = if (enabled && manager != null) LockTiltSensor(manager, tilt) else null
        if (sensor?.start() != true) {
            tilt.x = 0f
            tilt.y = 0f
        }
        onDispose { sensor?.stop() }
    }
    return tilt
}
