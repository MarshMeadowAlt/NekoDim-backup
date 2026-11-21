package dev.nekomo.nekodim

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Light sensor -> dim level, proximity sensor -> pause.
 */
class AutoDimManager(
    context: Context,
    private val onLevel: (Int) -> Unit,
    private val onProximity: (Boolean) -> Unit
) : SensorEventListener {

    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val light = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val proximity = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private var running = false

    fun start() {
        if (running) return
        running = true
        if (Prefs.autoLight) light?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        if (Prefs.proximityPause) proximity?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() {
        running = false
        sm.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_LIGHT -> onLevel(luxToLevel(event.values[0]))
            Sensor.TYPE_PROXIMITY -> {
                val max = event.sensor.maximumRange
                onProximity(event.values[0] < max * 0.9f)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        /** Log-ish mapping: dark room (~5 lux) -> 80%, daylight (1000+ lux) -> 10%. */
        fun luxToLevel(lux: Float): Int {
            val l = lux.coerceIn(1f, 4000f)
            val t = 1f - (ln(l) / ln(4000f))
            return (10 + t * 70).roundToInt().coerceIn(10, 90)
        }
    }
}
