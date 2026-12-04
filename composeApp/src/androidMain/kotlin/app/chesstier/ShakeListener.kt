package app.chesstier

import android.content.Context
import android.content.pm.ApplicationInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import app.chesstier.dev.DevShakeGesture

/** Accelerometer feed for the dev-mode shake gesture. Only debuggable builds or builds made with `chesstier.devMode` (AC-DEV-04). */
class ShakeListener(context: Context, private val onShake: () -> Unit) : SensorEventListener {
    private val gesture = DevShakeGesture(
        debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        devModeBuild = BuildConfig.DEV_MODE,
        onShake = onShake,
    )
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    fun start() {
        if (!gesture.enabled) return
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        manager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        gesture.onSample(event.timestamp / 1_000_000, x, y, z)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
