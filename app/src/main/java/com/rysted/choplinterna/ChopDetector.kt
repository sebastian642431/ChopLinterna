package com.rysted.choplinterna

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import kotlin.math.sqrt

/**
 * Detecta el gesto "chop chop" de Motorola: dos movimientos bruscos
 * (como dar dos hachazos con el celular) en menos de ~0,8 segundos.
 *
 * Usa aceleración lineal (sin gravedad). Si el sensor de aceleración lineal
 * no existe, se le pasa el acelerómetro crudo y se filtra la gravedad acá.
 */
class ChopDetector(
    private val thresholdProvider: () -> Float,
    private val onChop: () -> Unit,
) : SensorEventListener {

    private val gravity = FloatArray(3)
    private var gravityReady = false

    private var lastPeakTime = 0L        // momento del último pico válido
    private var peakCount = 0
    private var lastTriggerTime = 0L
    private var aboveThreshold = false   // para contar cada pico una sola vez

    companion object {
        private const val MAX_GAP_MS = 800L       // máximo entre el 1er y 2do hachazo
        private const val MIN_GAP_MS = 120L       // evita contar el rebote del mismo hachazo
        private const val COOLDOWN_MS = 1500L     // pausa después de alternar la linterna
        private const val ALPHA = 0.8f            // filtro de gravedad
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x: Float
        val y: Float
        val z: Float

        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            x = event.values[0]; y = event.values[1]; z = event.values[2]
        } else {
            // Filtro pasa-bajos para estimar la gravedad y restarla
            if (!gravityReady) {
                gravity[0] = event.values[0]; gravity[1] = event.values[1]; gravity[2] = event.values[2]
                gravityReady = true
                return
            }
            for (i in 0..2) gravity[i] = ALPHA * gravity[i] + (1 - ALPHA) * event.values[i]
            x = event.values[0] - gravity[0]
            y = event.values[1] - gravity[1]
            z = event.values[2] - gravity[2]
        }

        val magnitude = sqrt(x * x + y * y + z * z)
        val now = System.currentTimeMillis()
        if (now - lastTriggerTime < COOLDOWN_MS) return

        val threshold = thresholdProvider()

        if (magnitude > threshold && !aboveThreshold) {
            aboveThreshold = true
            val gap = now - lastPeakTime
            when {
                peakCount == 0 || gap > MAX_GAP_MS -> {
                    peakCount = 1
                    lastPeakTime = now
                }
                gap >= MIN_GAP_MS -> {
                    peakCount = 0
                    lastPeakTime = 0
                    lastTriggerTime = now
                    onChop()
                }
            }
        } else if (magnitude < threshold * 0.5f) {
            // Bajó lo suficiente: el próximo pico cuenta como uno nuevo
            aboveThreshold = false
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
