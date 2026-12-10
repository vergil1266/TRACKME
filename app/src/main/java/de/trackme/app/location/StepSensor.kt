package de.trackme.app.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build

/**
 * Hardware step counter (TYPE_STEP_COUNTER). It is powered by a dedicated
 * low-power sensor hub on the Galaxy A35, so it costs almost no battery.
 */
class StepSensor(
    private val context: Context,
    private val onCounter: (Float) -> Unit,
    private val onAvailability: (Boolean) -> Unit,
) : SensorEventListener {

    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var sensor: Sensor? = null
    private var registered = false

    fun start(): Boolean {
        if (!Permissions.hasActivityRecognition(context)) {
            onAvailability(false)
            return false
        }
        val sm = manager ?: run {
            onAvailability(false)
            return false
        }
        sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) {
            onAvailability(false)
            return false
        }
        registered = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onAvailability(registered)
        return registered
    }

    fun stop() {
        if (registered) {
            manager?.unregisterListener(this)
            registered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_STEP_COUNTER && event.values.isNotEmpty()) {
            onCounter(event.values[0])
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun describeAvailability(context: Context): String {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            return when {
                sensor == null -> "Kein Schrittzähler gefunden"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Permissions.hasActivityRecognition(context) ->
                    "Berechtigung für Aktivitätserkennung fehlt"
                else -> "Schrittzähler bereit"
            }
        }
    }
}
