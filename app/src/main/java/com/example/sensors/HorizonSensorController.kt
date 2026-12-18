package com.example.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class OrientationState(
    val rollDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val hasHardwareSensor: Boolean = false,
    val usingRotationVector: Boolean = false
)

enum class LevelZone { PERFECT, ALMOST, TILTED }

fun classifyLevel(absDegrees: Float): LevelZone = when {
    absDegrees <= 1.0f -> LevelZone.PERFECT
    absDegrees <= 3.0f -> LevelZone.ALMOST
    else -> LevelZone.TILTED
}

enum class CameraAngleKind(val labelResName: String) {
    EYE_LEVEL("eye"),
    LOW_ANGLE("low"),
    HIGH_ANGLE("high"),
    BIRDS_EYE("birds"),
    DUTCH_ANGLE("dutch")
}

fun detectCameraAngle(pitchDeg: Float, rollDeg: Float): CameraAngleKind = when {
    abs(rollDeg) >= 12f -> CameraAngleKind.DUTCH_ANGLE
    pitchDeg <= -55f -> CameraAngleKind.BIRDS_EYE
    pitchDeg <= -20f -> CameraAngleKind.HIGH_ANGLE
    pitchDeg >= 18f -> CameraAngleKind.LOW_ANGLE
    else -> CameraAngleKind.EYE_LEVEL
}

/**
 * Battery-conscious sensor fusion controller that prioritizes TYPE_ROTATION_VECTOR
 * (gyro + accel fusion) and falls back to TYPE_ACCELEROMETER with a low-pass filter.
 */
class HorizonSensorController(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationVectorSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _state = MutableStateFlow(
        OrientationState(
            hasHardwareSensor = rotationVectorSensor != null || accelerometerSensor != null,
            usingRotationVector = rotationVectorSensor != null
        )
    )
    val state: StateFlow<OrientationState> = _state.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var filteredRoll = 0f
    private var filteredPitch = 0f
    private var initialized = false
    private val alpha = 0.14f // Low-pass smoothing factor to cut micro-jitter

    private var isListening = false

    fun start() {
        if (isListening) return
        val targetSensor = rotationVectorSensor ?: accelerometerSensor ?: return
        isListening = sensorManager.registerListener(
            this,
            targetSensor,
            SensorManager.SENSOR_DELAY_UI
        )
    }

    fun stop() {
        if (!isListening) return
        sensorManager.unregisterListener(this)
        isListening = false
        initialized = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rawRoll: Float
        val rawPitch: Float

        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            // Remap for portrait camera held upright facing the horizon
            SensorManager.remapCoordinateSystem(
                rotationMatrix,
                SensorManager.AXIS_X,
                SensorManager.AXIS_Z,
                remappedMatrix
            )
            SensorManager.getOrientation(remappedMatrix, orientationAngles)
            rawPitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
            rawRoll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val gx = event.values[0]
            val gy = event.values[1]
            val gz = event.values[2]
            rawRoll = Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat()
            val horiz = sqrt((gx * gx + gy * gy).toDouble())
            rawPitch = -Math.toDegrees(atan2(gz.toDouble(), horiz)).toFloat()
        } else {
            return
        }

        val clampedRoll = rawRoll.coerceIn(-45f, 45f)
        val clampedPitch = rawPitch.coerceIn(-89f, 89f)

        if (!initialized) {
            filteredRoll = clampedRoll
            filteredPitch = clampedPitch
            initialized = true
        } else {
            filteredRoll += alpha * (clampedRoll - filteredRoll)
            filteredPitch += alpha * (clampedPitch - filteredPitch)
        }

        _state.value = _state.value.copy(
            rollDegrees = filteredRoll,
            pitchDegrees = filteredPitch
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
