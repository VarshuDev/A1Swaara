package com.varshudev.a1swaara.audio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Gyroscope "3D Stage Tilt" Soundstage Engine.
 * Samples device roll/pitch only while the Now Playing stage is visible and enabled,
 * gently modulating 3D Virtualizer width and providing smoothed (-1f..1f) tilt vectors
 * for 3D album artwork stage parallax.
 */
object SwaaraStageTiltEngine : SensorEventListener {
    private const val MAX_TILT_RAD = 0.52f // ~30 deg comfortable hand tilt range
    private const val SMOOTHING_ALPHA = 0.14f
    private const val CENTER_ADAPT_RATE = 0.008f
    private const val MAX_VIRTUALIZER_BOOST = 280f
    private const val IPC_INTERVAL_MS = 65L
    private const val MIN_BOOST_DELTA = 14f

    private var sensorManager: SensorManager? = null
    private var activeClients = 0
    private var hasCalibrated = false
    private var baseRollRad = 0f
    private var basePitchRad = 0f
    private var lastBoostApplied = -1f
    private var lastIpcMs = 0L

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val _tiltX = MutableStateFlow(0f)
    val tiltX: StateFlow<Float> = _tiltX.asStateFlow()

    private val _tiltY = MutableStateFlow(0f)
    val tiltY: StateFlow<Float> = _tiltY.asStateFlow()

    private val _stageWidthBoost = MutableStateFlow(0)
    val stageWidthBoost: StateFlow<Int> = _stageWidthBoost.asStateFlow()

    fun start(context: Context) {
        activeClients++
        if (activeClients > 1) return

        val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return
        sensorManager = manager
        hasCalibrated = false
        lastBoostApplied = -1f

        val rotationSensor = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationSensor != null) {
            manager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
            return
        }

        val accelSensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelSensor != null) {
            manager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        activeClients = (activeClients - 1).coerceAtLeast(0)
        if (activeClients == 0) {
            runCatching { sensorManager?.unregisterListener(this) }
            hasCalibrated = false
            _tiltX.value = 0f
            _tiltY.value = 0f
            _stageWidthBoost.value = 0
            SwaaraAudioEngine.setDynamicVirtualizerBoost(0f)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val rawXRad: Float
        val rawYRad: Float

        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                rawXRad = orientationAngles[2] // roll left/right
                rawYRad = orientationAngles[1] // pitch forward/back
            }
            Sensor.TYPE_ACCELEROMETER -> {
                rawXRad = (-event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f) * MAX_TILT_RAD
                rawYRad = (event.values[1] / SensorManager.GRAVITY_EARTH - 0.65f).coerceIn(-1f, 1f) * MAX_TILT_RAD
            }
            else -> return
        }

        if (!hasCalibrated) {
            baseRollRad = rawXRad
            basePitchRad = rawYRad
            hasCalibrated = true
        } else {
            // Slowly adapt resting posture so watching in bed or upright both stay centered
            baseRollRad += (rawXRad - baseRollRad) * CENTER_ADAPT_RATE
            basePitchRad += (rawYRad - basePitchRad) * CENTER_ADAPT_RATE
        }

        val (targetX, targetY) = computeNormalizedTilt(rawXRad, rawYRad, baseRollRad, basePitchRad, MAX_TILT_RAD)
        val smoothX = smoothAxis(_tiltX.value, targetX, SMOOTHING_ALPHA)
        val smoothY = smoothAxis(_tiltY.value, targetY, SMOOTHING_ALPHA)
        _tiltX.value = smoothX
        _tiltY.value = smoothY

        val targetBoost = computeStageBoost(smoothX, smoothY, MAX_VIRTUALIZER_BOOST)
        _stageWidthBoost.value = targetBoost.toInt()

        val now = SystemClock.elapsedRealtime()
        if (now - lastIpcMs >= IPC_INTERVAL_MS && abs(targetBoost - lastBoostApplied) >= MIN_BOOST_DELTA) {
            lastIpcMs = now
            lastBoostApplied = targetBoost
            SwaaraAudioEngine.setDynamicVirtualizerBoost(targetBoost)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    internal fun computeNormalizedTilt(
        rawRollRad: Float,
        rawPitchRad: Float,
        baseRoll: Float,
        basePitch: Float,
        maxTiltRad: Float = MAX_TILT_RAD
    ): Pair<Float, Float> {
        val safeMax = maxTiltRad.coerceAtLeast(0.05f)
        val normX = ((rawRollRad - baseRoll) / safeMax).coerceIn(-1f, 1f)
        val normY = ((rawPitchRad - basePitch) / safeMax).coerceIn(-1f, 1f)
        return normX to normY
    }

    internal fun smoothAxis(previous: Float, target: Float, alpha: Float = SMOOTHING_ALPHA): Float {
        val clampedAlpha = alpha.coerceIn(0f, 1f)
        val blended = previous + clampedAlpha * (target - previous)
        return if (abs(blended) < 0.004f) 0f else blended.coerceIn(-1f, 1f)
    }

    internal fun computeStageBoost(tiltX: Float, tiltY: Float, maxBoost: Float = MAX_VIRTUALIZER_BOOST): Float {
        val magnitude = (abs(tiltX) * 0.85f + abs(tiltY) * 0.25f).coerceIn(0f, 1f)
        return magnitude * maxBoost
    }
}
