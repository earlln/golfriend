package com.earlln.golfriend.aim

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.earlln.golfriend.util.GeoMath
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Where the back camera is pointing, from the fused rotation vector.
 *
 * [azimuthDegrees] is magnetic — add the local declination for true north.
 * [elevationDegrees] is the camera axis relative to the horizon: 0 aimed at
 * the horizon, negative aimed down at the ground. Both are derived from the
 * device's -Z axis (the direction the back camera looks), so they hold however
 * the tablet is rotated in the hand.
 */
data class DeviceOrientation(
    val azimuthDegrees: Double,
    val elevationDegrees: Double,
    val compassAccuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE
) {
    val needsCompassCalibration: Boolean
        get() = compassAccuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
            compassAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
}

class DeviceOrientationTracker(context: Context) {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val rotationVector: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    val isAvailable: Boolean get() = rotationVector != null

    fun observeOrientation(): Flow<DeviceOrientation> = callbackFlow {
        val sensor = rotationVector
        if (sensor == null) {
            close()
            return@callbackFlow
        }

        val matrix = FloatArray(9)
        var accuracy = SensorManager.SENSOR_STATUS_UNRELIABLE
        // Smoothed camera-axis direction, so hand shake does not make the
        // distance readout jump around while aiming.
        var smoothed: Direction? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                val next = smoothed.smoothTowards(cameraDirection(matrix))
                smoothed = next
                trySend(next.toOrientation(accuracy))
            }

            override fun onAccuracyChanged(sensor: Sensor?, newAccuracy: Int) {
                accuracy = newAccuracy
            }
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sensorManager.unregisterListener(listener) }
    }

    /**
     * The rotation matrix maps device axes to world axes (X east, Y north, Z
     * up). The back camera looks along the device's -Z axis, so its world
     * direction is the negated third column of the matrix.
     */
    private fun cameraDirection(matrix: FloatArray) = Direction(
        east = -matrix[2].toDouble(),
        north = -matrix[5].toDouble(),
        up = -matrix[8].toDouble()
    )

    private data class Direction(val east: Double, val north: Double, val up: Double) {
        fun toOrientation(accuracy: Int) = DeviceOrientation(
            azimuthDegrees = GeoMath.normalizeDegrees(Math.toDegrees(atan2(east, north))),
            elevationDegrees = Math.toDegrees(asin((up / length()).coerceIn(-1.0, 1.0))),
            compassAccuracy = accuracy
        )

        fun length() = sqrt(east * east + north * north + up * up).takeIf { it > 1e-9 } ?: 1.0
    }

    /**
     * Exponential smoothing on the direction vector itself — averaging the
     * vector rather than the angles keeps it well behaved when the azimuth
     * wraps past north.
     */
    private fun Direction?.smoothTowards(next: Direction): Direction {
        val previous = this ?: return next
        return Direction(
            east = previous.east + SMOOTHING * (next.east - previous.east),
            north = previous.north + SMOOTHING * (next.north - previous.north),
            up = previous.up + SMOOTHING * (next.up - previous.up)
        )
    }

    private companion object {
        const val SMOOTHING = 0.2
    }
}
