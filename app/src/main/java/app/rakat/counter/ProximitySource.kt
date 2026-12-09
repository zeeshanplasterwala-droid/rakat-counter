package app.rakat.counter

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Proximity sensor (sits next to the front camera). Works in the dark and with a dim screen. */
class ProximitySource(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    val isAvailable: Boolean get() = sensor != null

    @Volatile
    var isNear: Boolean = false
        private set

    fun start() {
        sensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        isNear = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val s = sensor ?: return
        // Most phones report 0 for "near" and maximumRange (often 5 cm) for "far".
        isNear = event.values[0] < minOf(s.maximumRange, 5f)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
