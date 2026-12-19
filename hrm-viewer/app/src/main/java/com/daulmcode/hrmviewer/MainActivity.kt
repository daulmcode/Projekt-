package com.daulmcode.hrmviewer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var ble: BleHrManager
    private var csvLogger: CsvLogger? = null
    private val rrWindow = ArrayDeque<Int>()
    private val devices = ArrayList<BluetoothDevice>()
    private lateinit var deviceAdapter: ArrayAdapter<String>

    private lateinit var statusView: TextView
    private lateinit var bpmView: TextView
    private lateinit var hrvView: TextView
    private lateinit var recordButton: Button

    private val listener = object : BleHrManager.Listener {
        override fun onScanResult(device: BluetoothDevice) {
            runOnUiThread {
                if (devices.none { it.address == device.address }) {
                    devices.add(device)
                    deviceAdapter.add(label(device))
                }
            }
        }

        override fun onScanFinished() {
            runOnUiThread {
                if (devices.isEmpty()) {
                    statusView.text = getString(R.string.no_device_found)
                }
            }
        }

        override fun onConnected(deviceName: String) {
            runOnUiThread { statusView.text = getString(R.string.connected_to, deviceName) }
        }

        override fun onDisconnected() {
            runOnUiThread { statusView.text = getString(R.string.disconnected) }
        }

        override fun onHrSample(bpm: Int, rrIntervals: List<Int>) {
            runOnUiThread {
                bpmView.text = bpm.toString()
                for (rr in rrIntervals) {
                    if (rr in 300..2000) {
                        rrWindow.addLast(rr)
                        if (rrWindow.size > RR_WINDOW_SIZE) rrWindow.removeFirst()
                    }
                }
                val rmssd = HrvCalculator.rmssd(rrWindow.toList())
                hrvView.text = if (rmssd != null) {
                    getString(R.string.hrv_value, rmssd)
                } else {
                    getString(R.string.hrv_pending)
                }
                csvLogger?.log(bpm, rrIntervals, rmssd)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusView = findViewById(R.id.status)
        bpmView = findViewById(R.id.bpm)
        hrvView = findViewById(R.id.hrv)
        recordButton = findViewById(R.id.recordButton)

        deviceAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        val listView = findViewById<ListView>(R.id.deviceList)
        listView.adapter = deviceAdapter
        listView.setOnItemClickListener { _, _, position, _ ->
            devices.getOrNull(position)?.let { ble.connect(it) }
        }

        ble = BleHrManager(this, listener)

        findViewById<Button>(R.id.scanButton).setOnClickListener {
            when {
                !hasPermissions() -> requestPermissions()
                bluetoothReady() -> {
                    devices.clear()
                    deviceAdapter.clear()
                    ble.startScan()
                    statusView.text = getString(R.string.scanning)
                }
            }
        }

        recordButton.setOnClickListener { toggleRecording() }

        if (!hasPermissions()) requestPermissions()
    }

    override fun onDestroy() {
        super.onDestroy()
        ble.close()
        csvLogger?.stop()
    }

    private fun toggleRecording() {
        val logger = csvLogger
        if (logger == null) {
            val newLogger = CsvLogger(this)
            val path = try {
                newLogger.start()
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    getString(R.string.recording_failed, e.message ?: ""),
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            csvLogger = newLogger
            recordButton.text = getString(R.string.stop_recording)
            Toast.makeText(this, getString(R.string.recording_to, path), Toast.LENGTH_LONG).show()
        } else {
            logger.stop()
            csvLogger = null
            recordButton.text = getString(R.string.start_recording)
            Toast.makeText(this, R.string.recording_stopped, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requiredPermissions(): Array<String> {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.BLUETOOTH_SCAN
            permissions += Manifest.permission.BLUETOOTH_CONNECT
        } else {
            permissions += Manifest.permission.ACCESS_FINE_LOCATION
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                permissions += Manifest.permission.WRITE_EXTERNAL_STORAGE
            }
        }
        return permissions.toTypedArray()
    }

    private fun hasPermissions(): Boolean =
        requiredPermissions().all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    private fun requestPermissions() {
        ActivityCompat.requestPermissions(this, requiredPermissions(), PERMISSION_REQUEST)
    }

    private fun bluetoothReady(): Boolean {
        val adapter = (getSystemService(BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null) {
            Toast.makeText(this, R.string.no_bluetooth, Toast.LENGTH_LONG).show()
            return false
        }
        if (!adapter.isEnabled) {
            startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return false
        }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun label(device: BluetoothDevice): String =
        try {
            device.name?.takeIf { it.isNotBlank() } ?: device.address
        } catch (_: SecurityException) {
            device.address
        }

    companion object {
        private const val PERMISSION_REQUEST = 1
        private const val RR_WINDOW_SIZE = 120
    }
}
