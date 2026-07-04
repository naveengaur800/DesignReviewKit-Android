//
//  ShakeDetector.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.integration

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Optional shake trigger for hosts that want the classic reviewer gesture.
 *
 * Start it while a screen that supports review is visible; stop it when the
 * host pauses. The host wires [onShake] to
 * [com.naveengaur.designreviewkit.DesignInspector.beginCapture].
 *
 * ```kotlin
 * val detector = ShakeDetector(context) { inspector.beginCapture(activity) }
 * override fun onResume() { detector.start() }
 * override fun onPause() { detector.stop() }
 * ```
 */
class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit,
) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var lastShakeAtMillis = 0L

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (x, y, z) = event.values
            val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
            if (gForce < SHAKE_G_FORCE_THRESHOLD) return

            val now = System.currentTimeMillis()
            if (now - lastShakeAtMillis < SHAKE_DEBOUNCE_MILLIS) return
            lastShakeAtMillis = now
            onShake()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /** Register for accelerometer updates; no-op without an accelerometer. */
    fun start() {
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
    }

    /** Unregister; safe to call repeatedly. */
    fun stop() {
        sensorManager?.unregisterListener(listener)
    }

    private companion object {
        /** Comfortably above one-handed walking noise, below a deliberate shake. */
        const val SHAKE_G_FORCE_THRESHOLD = 2.7f
        const val SHAKE_DEBOUNCE_MILLIS = 500L
    }
}

private operator fun FloatArray.component1() = this[0]
private operator fun FloatArray.component2() = this[1]
private operator fun FloatArray.component3() = this[2]
