package com.remote.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import kotlin.math.sqrt

/**
 * SENSOR SERVICE - Optimiert für ML-Datensammlung
 * 
 * Sammelt Accelerometer bei 10Hz, berechnet Statistiken,
 * sendet alle 2 Sekunden ans Phone.
 */
class SensorService : Service(), SensorEventListener {

    companion object {
        private const val TAG = "SensorService"
        private const val CHANNEL_ID = "remote_sensor"
        private const val NOTIFICATION_ID = 1
        private const val SEND_INTERVAL_MS = 2000L  // Alle 2 Sekunden
        private const val MESSAGE_PATH = "/sensor_data"
        
        var onDataUpdate: ((hr: Int, accel: Float) -> Unit)? = null
    }

    // Aktuelle HR
    private var currentHr: Int = 0
    
    // Accelerometer Buffer für Statistiken
    private val accelBuffer = mutableListOf<Float>()  // Magnitude-Werte
    private var lastAccelX: Float = 0f
    private var lastAccelY: Float = 0f
    private var lastAccelZ: Float = 0f

    private lateinit var sensorManager: SensorManager
    private lateinit var wakeLock: PowerManager.WakeLock
    private var accelerometer: Sensor? = null
    private var heartRateSensor: Sensor? = null

    private val scope = CoroutineScope(Dispatchers.Default + Job())

    override fun onCreate() {
        super.onCreate()
        
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "REMote::SensorWakeLock"
        )
        
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        heartRateSensor = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)
        
        createNotificationChannel()
        Log.d(TAG, "Service erstellt")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        if (!wakeLock.isHeld) wakeLock.acquire(10 * 60 * 60 * 1000L)
        startSensors()
        Log.d(TAG, "Service gestartet - 2s Intervall")
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(this)
        scope.cancel()
        if (wakeLock.isHeld) wakeLock.release()
        Log.d(TAG, "Service beendet")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startSensors() {
        // Accelerometer: ~10Hz (100ms = 100000 microseconds)
        accelerometer?.let {
            sensorManager.registerListener(this, it, 100_000)
        }

        // Heart Rate: So schnell wie möglich
        heartRateSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
        }

        // Sende-Loop
        scope.launch {
            while (isActive) {
                delay(SEND_INTERVAL_MS)
                sendDataToPhone()
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                lastAccelX = event.values[0]
                lastAccelY = event.values[1]
                lastAccelZ = event.values[2]
                
                // Magnitude berechnen und buffern
                val mag = sqrt(
                    lastAccelX * lastAccelX +
                    lastAccelY * lastAccelY +
                    lastAccelZ * lastAccelZ
                )
                synchronized(accelBuffer) {
                    accelBuffer.add(mag)
                }
            }
            Sensor.TYPE_HEART_RATE -> {
                val hr = event.values[0].toInt()
                if (hr > 0) {
                    currentHr = hr
                    Log.d(TAG, "HR: $currentHr")
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun sendDataToPhone() {
        // Statistiken aus Buffer berechnen
        val stats = synchronized(accelBuffer) {
            if (accelBuffer.isEmpty()) {
                AccelStats(0, 0f, 0f, 0f, 0f)
            } else {
                val samples = accelBuffer.size
                val mean = accelBuffer.average().toFloat()
                val min = accelBuffer.minOrNull() ?: 0f
                val max = accelBuffer.maxOrNull() ?: 0f
                
                // Standardabweichung
                val variance = accelBuffer.map { (it - mean) * (it - mean) }.average()
                val std = sqrt(variance).toFloat()
                
                accelBuffer.clear()  // Buffer leeren
                AccelStats(samples, mean, std, min, max)
            }
        }

        scope.launch {
            try {
                val nodeClient = Wearable.getNodeClient(this@SensorService)
                val messageClient = Wearable.getMessageClient(this@SensorService)
                val nodes = nodeClient.connectedNodes.await()

                if (nodes.isEmpty()) {
                    Log.w(TAG, "Kein Phone!")
                    return@launch
                }

                val ts = System.currentTimeMillis()
                
                // JSON mit mehr Daten
                val json = """{
                    "ts":$ts,
                    "hr":$currentHr,
                    "accel_samples":${stats.samples},
                    "accel_mean":${stats.mean},
                    "accel_std":${stats.std},
                    "accel_min":${stats.min},
                    "accel_max":${stats.max},
                    "accel_x":$lastAccelX,
                    "accel_y":$lastAccelY,
                    "accel_z":$lastAccelZ
                }""".replace("\\s".toRegex(), "")

                for (node in nodes) {
                    messageClient.sendMessage(node.id, MESSAGE_PATH, json.toByteArray()).await()
                }
                
                Log.d(TAG, "→ HR=$currentHr, Accel: μ=${"%.2f".format(stats.mean)} σ=${"%.2f".format(stats.std)} (${stats.samples} samples)")
                onDataUpdate?.invoke(currentHr, stats.mean)

            } catch (e: Exception) {
                Log.e(TAG, "Fehler: ${e.message}")
            }
        }
    }

    private data class AccelStats(
        val samples: Int,
        val mean: Float,
        val std: Float,
        val min: Float,
        val max: Float
    )

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Sensor", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("REMote")
            .setContentText("Sammle Daten (2s)")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build()
    }
}
