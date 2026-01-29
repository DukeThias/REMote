package com.remote.phone

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.wearable.*
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * PHONE APP - Empfängt erweiterte Sensordaten
 */
class MainActivity : AppCompatActivity(), MessageClient.OnMessageReceivedListener {

    companion object {
        private const val TAG = "REMote-Phone"
        private const val MESSAGE_PATH = "/sensor_data"
    }

    private lateinit var statusText: TextView
    private lateinit var hrText: TextView
    private lateinit var accelText: TextView
    private lateinit var timestampText: TextView
    private lateinit var dataCountText: TextView

    private lateinit var messageClient: MessageClient
    private var csvFile: File? = null
    private var dataPointCount = 0
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        hrText = findViewById(R.id.hrText)
        accelText = findViewById(R.id.accelText)
        timestampText = findViewById(R.id.timestampText)
        dataCountText = findViewById(R.id.dataCountText)

        messageClient = Wearable.getMessageClient(this)
        
        initCsvFile()
        checkConnectedNodes()
        Log.d(TAG, "App gestartet")
    }

    override fun onResume() {
        super.onResume()
        messageClient.addListener(this)
        statusText.text = "Warte auf Watch..."
    }

    override fun onPause() {
        super.onPause()
        messageClient.removeListener(this)
    }

    private fun checkConnectedNodes() {
        Wearable.getNodeClient(this).connectedNodes.addOnSuccessListener { nodes ->
            runOnUiThread {
                if (nodes.isEmpty()) {
                    statusText.text = "Keine Watch!"
                    statusText.setTextColor(0xFFFF5555.toInt())
                } else {
                    statusText.text = "Watch: ${nodes.first().displayName}"
                    statusText.setTextColor(0xFFFFFF00.toInt())
                }
            }
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == MESSAGE_PATH) {
            try {
                val json = JSONObject(String(event.data))
                
                val ts = json.getLong("ts")
                val hr = json.getInt("hr")
                val accelSamples = json.getInt("accel_samples")
                val accelMean = json.getDouble("accel_mean").toFloat()
                val accelStd = json.getDouble("accel_std").toFloat()
                val accelMin = json.getDouble("accel_min").toFloat()
                val accelMax = json.getDouble("accel_max").toFloat()
                val accelX = json.getDouble("accel_x").toFloat()
                val accelY = json.getDouble("accel_y").toFloat()
                val accelZ = json.getDouble("accel_z").toFloat()

                runOnUiThread {
                    updateUI(hr, accelMean, accelStd, ts)
                }

                // Erweiterte CSV mit allen Statistiken
                saveToCsv(ts, hr, accelSamples, accelMean, accelStd, accelMin, accelMax, accelX, accelY, accelZ)
                
                Log.d(TAG, "← HR=$hr Accel: μ=${"%.2f".format(accelMean)} σ=${"%.2f".format(accelStd)}")

            } catch (e: Exception) {
                Log.e(TAG, "Parse-Fehler: ${e.message}")
            }
        }
    }

    private fun updateUI(hr: Int, accelMean: Float, accelStd: Float, timestamp: Long) {
        statusText.text = "Verbunden ✓"
        statusText.setTextColor(0xFF00FF00.toInt())

        hrText.text = if (hr > 0) "$hr BPM" else "-- BPM"
        accelText.text = "μ=${"%.2f".format(accelMean)} σ=${"%.2f".format(accelStd)}"
        timestampText.text = "Update: ${timeFormat.format(Date(timestamp))}"
        
        dataPointCount++
        dataCountText.text = "$dataPointCount Datenpunkte (2s Intervall)"
    }

    private fun initCsvFile() {
        val ts = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault()).format(Date())
        csvFile = File(filesDir, "sensor_data_$ts.csv")
        
        // Erweiterter Header
        csvFile?.writeText("timestamp,hr,accel_samples,accel_mean,accel_std,accel_min,accel_max,accel_x,accel_y,accel_z\n")
        Log.d(TAG, "CSV: ${csvFile?.absolutePath}")
    }

    private fun saveToCsv(
        ts: Long, hr: Int,
        samples: Int, mean: Float, std: Float, min: Float, max: Float,
        x: Float, y: Float, z: Float
    ) {
        csvFile?.appendText("$ts,$hr,$samples,$mean,$std,$min,$max,$x,$y,$z\n")
    }
}
