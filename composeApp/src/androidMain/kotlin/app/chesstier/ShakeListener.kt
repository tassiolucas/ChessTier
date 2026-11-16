package app.chesstier

import android.content.Context
import android.content.pm.ApplicationInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import app.chesstier.dev.ShakeDetector

/** Accelerometer feed for the dev-mode shake gesture. Does nothing outside debuggable builds. */
class ShakeListener(context: Context, private val onShake: () -> Unit) : SensorEventListener {
    private val enabled = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val detector = ShakeDetector()

    fun start() {
        if (!enabled) return
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        manager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        if (detector.onSample(event.timestamp / 1_000_000, x, y, z)) onShake()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
