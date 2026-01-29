package com.remote.wear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * WATCH UI - Start/Stop Button und Anzeige
 */
class MainActivity : ComponentActivity() {

    private lateinit var statusText: TextView
    private lateinit var hrText: TextView
    private lateinit var accelText: TextView
    private lateinit var toggleButton: Button

    private var isRunning = false

    private val requiredPermissions = arrayOf(
        Manifest.permission.BODY_SENSORS,
        Manifest.permission.ACTIVITY_RECOGNITION
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            startService()
        } else {
            statusText.text = "Berechtigung fehlt!"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        hrText = findViewById(R.id.hrText)
        accelText = findViewById(R.id.accelText)
        toggleButton = findViewById(R.id.toggleButton)

        toggleButton.setOnClickListener {
            if (isRunning) {
                stopService()
            } else {
                checkPermissionsAndStart()
            }
        }

        // UI Updates vom Service empfangen
        SensorService.onDataUpdate = { hr, accel ->
            runOnUiThread {
                hrText.text = if (hr > 0) "$hr BPM" else "-- BPM"
                accelText.text = "%.1f m/s²".format(accel)
            }
        }
    }

    private fun checkPermissionsAndStart() {
        val missing = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            startService()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startService() {
        val intent = Intent(this, SensorService::class.java)
        ContextCompat.startForegroundService(this, intent)
        
        isRunning = true
        statusText.text = "Läuft..."
        statusText.setTextColor(0xFF00FF00.toInt())
        toggleButton.text = "STOP"
    }

    private fun stopService() {
        val intent = Intent(this, SensorService::class.java)
        stopService(intent)
        
        isRunning = false
        statusText.text = "Gestoppt"
        statusText.setTextColor(0xFFAAAAAA.toInt())
        toggleButton.text = "START"
    }

    override fun onDestroy() {
        super.onDestroy()
        SensorService.onDataUpdate = null
    }
}
